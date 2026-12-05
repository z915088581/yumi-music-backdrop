package yumi.music;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.StatFs;
import android.os.SystemClock;
import android.provider.Settings;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * v287 运行时问题监控：
 * 1) 崩溃现场由 MainActivity 的全局 handler 写入 CrashLog，并在这里留下最近崩溃时间；
 * 2) 主线程看门狗：超过 6 秒没有心跳就记录主线程堆栈（卡死/ANR 前兆）；
 * 3) 定时体检：网络、悬浮窗权限、存储、堆内存、音源接口；
 * 4) 问题自动进 Feedback 队列，网络恢复后随反馈一起补传，远程也能看到。
 *
 * 设计成纯原生、无第三方依赖，API 17 可用。
 */
public class IssueMonitor {

    public static final int SEV_INFO = 0;
    public static final int SEV_WARN = 1;
    public static final int SEV_ERROR = 2;

    public interface CheckCallback {
        void onDone(String summary, int issueCount);
    }

    private static final String PREF = "yumi_monitor";
    private static final String KEY_COUNT = "issue_count";
    private static final String KEY_LAST_CRASH = "last_crash";
    private static final String KEY_LAST_CRASH_NOTICE = "last_crash_notice";
    private static final String FILE = "issues_log.txt";
    private static final String ISSUE_BIN =
            "https://extendsclass.com/api/json-storage/bin/fcafbbb";
    private static final String KEY_ISSUE_CLOUD = "issue_cloud_stamp";
    private static final long WATCHDOG_MS = 6000;
    private static final long BLOCK_DEDUP_MS = 60000;
    private static final long REPORT_DEDUP_MS = 10 * 60 * 1000;

    private static Context app;
    private static SharedPreferences sp;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Object LOCK = new Object();
    private static final Map<String, Long> lastReport = new HashMap<String, Long>();
    private static final List<String> sessionLines = new ArrayList<String>();
    private static volatile long lastTick = 0;
    private static volatile long lastBlockReport = 0;
    private static volatile long startedAt = 0;
    private static volatile boolean started = false;
    private static volatile int sessionCount = 0;
    private static int baseCount = 0;
    private static volatile String lastSummary = "尚未体检";
    private static volatile int lastIssueCount = 0;

    public static synchronized void init(Context ctx) {
        if (ctx == null) return;
        app = ctx.getApplicationContext();
        try { sp = app.getSharedPreferences(PREF, Context.MODE_PRIVATE); } catch (Throwable t) { }
        if (started) return;
        started = true;
        try { baseCount = sp == null ? 0 : sp.getInt(KEY_COUNT, 0); } catch (Throwable t) { baseCount = 0; }
        sessionCount = 0;
        startedAt = SystemClock.uptimeMillis();
        startWatchdog();
        MAIN.postDelayed(new Runnable() {
            public void run() {
                runChecks(app, false, null);
                MAIN.postDelayed(this, 60 * 1000);
            }
        }, 2500);
    }

    /** 记录一次问题；返回 true 表示这次是新记录（未被去重） */
    public static boolean report(String area, String msg, int severity) {
        return report(area, msg, null, severity);
    }

    public static boolean report(String area, String msg, Throwable t, int severity) {
        if (app == null || area == null) return false;
        String text = msg == null ? "" : msg;
        long now = System.currentTimeMillis();
        String key = area + "|" + text;
        synchronized (LOCK) {
            Long last = lastReport.get(key);
            if (last != null && now - last < REPORT_DEDUP_MS) return false;
            lastReport.put(key, now);
            if (lastReport.size() > 80) lastReport.clear();
        }
        appendLine(area, text, t, severity, now);
        synchronized (LOCK) {
            sessionCount++;
            try {
                sp.edit().putInt(KEY_COUNT, baseCount + sessionCount).apply();
            } catch (Throwable e) { }
        }
        // 崩溃现场不在 report 里上传；普通问题进反馈队列，并同步到可远程读取的云端 bin
        if (severity >= SEV_WARN && t == null && text.indexOf("上次运行") < 0) {
            try {
                final String body = "自动监控[" + area + "] " + text;
                new Thread(new Runnable() {
                    public void run() {
                        try {
                            Feedback.submit(app, Feedback.build(body, true));
                        } catch (Throwable e) { }
                        pushCloud();
                    }
                }).start();
            } catch (Throwable e) { }
        }
        return true;
    }

    public static void markCrash(Context ctx, Throwable t) {
        if (ctx == null) return;
        try {
            SharedPreferences p = ctx.getApplicationContext()
                    .getSharedPreferences(PREF, Context.MODE_PRIVATE);
            p.edit().putLong(KEY_LAST_CRASH, System.currentTimeMillis()).apply();
        } catch (Throwable e) { }
        report("崩溃", t == null ? "未捕获异常" : t.getClass().getName(), t, SEV_ERROR);
    }

    public static int getCount() {
        return baseCount + sessionCount;
    }

    public static String getLastSummary() { return lastSummary; }

    public static int getSessionCount() { return sessionCount; }

    public static int getLastIssueCount() { return lastIssueCount; }

    /** 启动体检：本地检查不联网；手动体检额外 ping 音源接口 */
    public static void runChecks(final Context ctx, final boolean manual,
                                 final CheckCallback cb) {
        if (ctx == null) return;
        final Context c = ctx.getApplicationContext();
        new Thread(new Runnable() {
            public void run() {
                int found = 0;
                try {
                    if (!networkAvailable(c)) {
                        report("网络", "当前没有可用的网络连接", SEV_WARN);
                        found++;
                    }
                    if (Build.VERSION.SDK_INT >= 23) {
                        try {
                            yumi.music.store.SkinStore sk = new yumi.music.store.SkinStore(c);
                            if (sk.isFloatWindow() && !Settings.canDrawOverlays(c)) {
                                report("权限", "已开启悬浮窗，但系统未授予「显示在其他应用上层」权限", SEV_WARN);
                                found++;
                            }
                        } catch (Throwable e) { }
                    }
                    try {
                        File dir = c.getFilesDir();
                        StatFs fs = new StatFs(dir.getAbsolutePath());
                        long avail = (long) fs.getAvailableBlocks() * fs.getBlockSize();
                        if (avail < 80L * 1024 * 1024) {
                            report("存储", "可用空间不足 80MB（" + (avail / 1024 / 1024) + "MB）", SEV_WARN);
                            found++;
                        }
                    } catch (Throwable e) { }
                    try {
                        Runtime rt = Runtime.getRuntime();
                        long used = rt.totalMemory() - rt.freeMemory();
                        long max = rt.maxMemory();
                        if (max > 0 && used > max * 0.85f) {
                            report("内存", "Java 堆已用 " + (used / 1024 / 1024)
                                    + "MB / " + (max / 1024 / 1024) + "MB，接近上限", SEV_WARN);
                            found++;
                        }
                    } catch (Throwable e) { }
                    if (recentCrash(c)) {
                        report("崩溃", "上次运行发生异常退出，请查看崩溃日志", SEV_ERROR);
                        found++;
                    }
                    if (manual && networkAvailable(c)) {
                        try {
                            long ms = Http.pingMs(Api.BASE + "/api/netease/top/playlist?order=hot&limit=1", 3500);
                            if (ms < 0) {
                                report("音源", "主音源接口检测不通", SEV_WARN);
                                found++;
                            } else {
                                appendLine("音源", "接口延迟 " + ms + "ms（正常）", null, SEV_INFO, System.currentTimeMillis());
                            }
                        } catch (Throwable e) { }
                    }
                } catch (Throwable e) {
                    report("监控", "体检异常: " + e.getClass().getSimpleName(), e, SEV_WARN);
                }
                lastSummary = found == 0 ? "未发现异常" : ("发现 " + found + " 项问题");
                lastIssueCount = found;
                final String summary = lastSummary;
                final int count = found;
                MAIN.post(new Runnable() {
                    public void run() {
                        if (cb != null) cb.onDone(summary, count);
                    }
                });
            }
        }).start();
    }

    private static boolean networkAvailable(Context c) {
        try {
            ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return false;
            NetworkInfo n = cm.getActiveNetworkInfo();
            return n != null && n.isConnected();
        } catch (Throwable t) {
            return false;
        }
    }

    private static boolean recentCrash(Context c) {
        try {
            if (sp == null) return false;
            long crash = sp.getLong(KEY_LAST_CRASH, 0);
            long notice = sp.getLong(KEY_LAST_CRASH_NOTICE, 0);
            if (crash <= 0 || notice >= crash) return false;
            sp.edit().putLong(KEY_LAST_CRASH_NOTICE, crash).apply();
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** 把问题记录同步到固定云端 bin，开发侧 GET 即可看到最近问题 */
    private static void pushCloud() {
        try {
            if (app == null || sp == null) return;
            String log = read(app);
            if (log == null || log.length() == 0 || log.startsWith("（暂无")) return;
            String stamp = Integer.toHexString(log.hashCode()) + "_" + log.length();
            if (stamp.equals(sp.getString(KEY_ISSUE_CLOUD, ""))) return;
            org.json.JSONObject o = new org.json.JSONObject();
            o.put("ver", BuildConfig.VERSION_NAME);
            o.put("code", BuildConfig.VERSION_CODE);
            o.put("sdk", Build.VERSION.SDK_INT);
            o.put("model", Build.MODEL == null ? "" : Build.MODEL);
            o.put("time", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
                    .format(new Date()));
            o.put("count", getCount());
            String tail = log.length() > 8000 ? log.substring(log.length() - 8000) : log;
            o.put("issues", tail);
            byte[] body = o.toString().getBytes("UTF-8");
            java.net.URL url = new java.net.URL(ISSUE_BIN + "?t=" + System.currentTimeMillis());
            java.net.HttpURLConnection conn = (java.net.HttpURLConnection) url.openConnection();
            conn.setRequestMethod("PUT");
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(6000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            java.io.OutputStream os = conn.getOutputStream();
            os.write(body);
            os.close();
            int code = conn.getResponseCode();
            conn.disconnect();
            if (code == 200) sp.edit().putString(KEY_ISSUE_CLOUD, stamp).apply();
        } catch (Throwable t) { }
    }

    private static void appendLine(String area, String msg, Throwable t, int sev, long now) {
        try {
            String time = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
                    .format(new Date(now));
            StringBuilder sb = new StringBuilder();
            sb.append("[").append(time).append("] [").append(sev).append("] [")
                    .append(area).append("] ").append(msg).append("\n");
            if (t != null) {
                java.io.StringWriter sw = new java.io.StringWriter();
                java.io.PrintWriter pw = new java.io.PrintWriter(sw);
                t.printStackTrace(pw);
                pw.close();
                String stack = sw.toString();
                if (stack.length() > 2500) stack = stack.substring(0, 2500) + "\n…";
                sb.append(stack).append("\n");
            }
            File f = new File(app.getFilesDir(), FILE);
            FileOutputStream fos = new FileOutputStream(f, true);
            fos.write(sb.toString().getBytes("UTF-8"));
            fos.close();
            synchronized (LOCK) {
                sessionLines.add(sb.toString());
                while (sessionLines.size() > 60) sessionLines.remove(0);
            }
        } catch (Throwable e) { }
    }

    public static String read(Context c) {
        try {
            if (c == null) return "（暂无问题记录）";
            File f = new File(c.getFilesDir(), FILE);
            if (!f.exists()) return "（暂无问题记录）";
            BufferedReader br = new BufferedReader(new InputStreamReader(
                    new FileInputStream(f), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append("\n");
                if (sb.length() > 20000) {
                    sb.append("……（记录过长已截断）\n");
                    break;
                }
            }
            br.close();
            return sb.length() == 0 ? "（暂无问题记录）" : sb.toString();
        } catch (Throwable e) {
            return "读取失败: " + e.getMessage();
        }
    }

    public static void clear(Context c) {
        try {
            if (c != null) {
                File f = new File(c.getFilesDir(), FILE);
                if (f.exists()) f.delete();
            }
            if (sp != null) sp.edit().putInt(KEY_COUNT, 0).apply();
            synchronized (LOCK) {
                lastReport.clear();
                sessionLines.clear();
                sessionCount = 0;
                baseCount = 0;
            }
            lastSummary = "尚未体检";
            lastIssueCount = 0;
        } catch (Throwable e) { }
    }

    // ---------------------------------------------------------------- 看门狗

    private static void startWatchdog() {
        MAIN.post(new Runnable() {
            public void run() {
                lastTick = SystemClock.uptimeMillis();
                MAIN.postDelayed(this, 1000);
            }
        });
        Thread t = new Thread(new Runnable() {
            public void run() {
                while (true) {
                    try {
                        Thread.sleep(1000);
                        long now = SystemClock.uptimeMillis();
                        long gap = now - lastTick;
                        if (gap >= WATCHDOG_MS
                                && now - startedAt > 12 * 1000
                                && now - lastBlockReport > BLOCK_DEDUP_MS) {
                            lastBlockReport = now;
                            report("卡顿", "主线程 " + gap + "ms 未响应\n" + mainStack(), SEV_ERROR);
                        }
                    } catch (InterruptedException e) {
                        return;
                    } catch (Throwable e) {
                        // 看门狗自身失败不能影响播放
                    }
                }
            }
        }, "YUMI-Watchdog");
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }

    private static String mainStack() {
        try {
            Map<Thread, StackTraceElement[]> all = Thread.getAllStackTraces();
            for (Map.Entry<Thread, StackTraceElement[]> e : all.entrySet()) {
                if ("main".equals(e.getKey().getName())) {
                    StackTraceElement[] st = e.getValue();
                    StringBuilder sb = new StringBuilder();
                    int n = Math.min(st == null ? 0 : st.length, 16);
                    for (int i = 0; i < n; i++) {
                        sb.append("  at ").append(st[i].toString()).append("\n");
                    }
                    return sb.toString();
                }
            }
        } catch (Throwable t) { }
        return "  at <main stack unavailable>\n";
    }
}
