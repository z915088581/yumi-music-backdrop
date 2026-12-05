package yumi.music;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.io.Writer;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** 崩溃日志：本地保存 + 云同步（POST 到主站 /api/yumi/crash，方便远程读取） */
public class CrashLog {

    private static final String PREF = "yumi_crash";
    private static final String KEY_SYNCED = "last_synced";

    /** 保存崩溃堆栈到本地文件（追加） */
    public static void save(Context ctx, Throwable t, String tag) {
        try {
            File dir = ctx.getFilesDir();
            if (dir == null) return;
            File f = new File(dir, "crash_log.txt");
            Writer sw = new StringWriter();
            PrintWriter pw = new PrintWriter(sw);
            pw.println("[" + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
                    .format(new Date()) + "] " + tag);
            if (t != null) t.printStackTrace(pw);
            pw.println("------------------------");
            pw.close();
            FileOutputStream fos = new FileOutputStream(f, true);
            fos.write(sw.toString().getBytes("UTF-8"));
            fos.close();
        } catch (Exception e) {
        }
    }

    /** 读本地日志全文（空则返回占位） */
    public static String read(Context ctx) {
        try {
            File f = new File(ctx.getFilesDir(), "crash_log.txt");
            if (!f.exists()) return "（暂无崩溃日志）";
            StringBuilder sb = new StringBuilder();
            BufferedReader br = new BufferedReader(
                    new InputStreamReader(new FileInputStream(f), "UTF-8"));
            String line;
            while ((line = br.readLine()) != null) sb.append(line).append("\n");
            br.close();
            return sb.length() == 0 ? "（暂无崩溃日志）" : sb.toString();
        } catch (Exception e) {
            return "读取失败：" + e.getMessage();
        }
    }

    /** 清空本地日志 */
    public static void clear(Context ctx) {
        try {
            File f = new File(ctx.getFilesDir(), "crash_log.txt");
            if (f.exists()) f.delete();
        } catch (Exception e) {
        }
    }

    /** 云同步：POST 到主站接口，同时把最新崩溃写到可远程读取的 JSON 存储（v264 新增） */
    public static boolean sync(Context ctx) {
        final String log = read(ctx);
        if (log == null || log.startsWith("（暂无")) return false;
        pushCloud(ctx, log);
        pushPages(ctx, log);
        final SharedPreferences sp = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        final String last = sp.getString(KEY_SYNCED, "");
        if (log.equals(last)) return false; // 已同步过
        try {
            java.net.URL url = new java.net.URL(Api.BASE + "/api/yumi/crash");
            java.net.HttpURLConnection conn = (java.net.HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(8000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "text/plain; charset=UTF-8");
            java.io.OutputStream os = conn.getOutputStream();
            os.write(log.getBytes("UTF-8"));
            os.close();
            int code = conn.getResponseCode();
            conn.disconnect();
            if (code == 200 || code == 201) {
                sp.edit().putString(KEY_SYNCED, log).apply();
                return true;
            }
        } catch (Exception e) {
        }
        return false;
    }

    // ---------------------------------------------------------- v264 崩溃远程可读
    private static final String CRASH_BIN =
            "https://extendsclass.com/api/json-storage/bin/eaeeedf";
    private static final String KEY_CLOUD_SYNCED = "cloud_synced";

    /**
     * 把最近一次崩溃写到固定 bin（PUT 覆盖），开发侧用 GET 就能直接读到堆栈，
     * 不需要用户手动导出。日志没变化就不重复写，避免每次启动都打一次网络。
     */
    public static boolean pushCloud(Context ctx, String log) {
        try {
            if (log == null || log.length() == 0) return false;
            SharedPreferences sp = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE);
            String stamp = Integer.toHexString(log.hashCode()) + "_" + log.length();
            if (stamp.equals(sp.getString(KEY_CLOUD_SYNCED, ""))) return false;

            org.json.JSONObject o = new org.json.JSONObject();
            o.put("ver", BuildConfig.VERSION_NAME);
            o.put("code", BuildConfig.VERSION_CODE);
            o.put("sdk", android.os.Build.VERSION.SDK_INT);
            o.put("model", android.os.Build.MODEL == null ? "" : android.os.Build.MODEL);
            o.put("phone", new yumi.music.store.PhoneModeStore(ctx).isOn());
            o.put("time", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
                    .format(new Date()));
            // 只留最后 6000 字，够看清异常类型与调用栈
            String tail = log.length() > 6000 ? log.substring(log.length() - 6000) : log;
            o.put("stack", tail);

            byte[] body = o.toString().getBytes("UTF-8");
            java.net.URL url = new java.net.URL(CRASH_BIN + "?t=" + System.currentTimeMillis());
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
            if (code == 200) {
                sp.edit().putString(KEY_CLOUD_SYNCED, stamp).apply();
                return true;
            }
        } catch (Throwable t) {
        }
        return false;
    }

    /** 备用上报：Pages 的 KV 接口。extendsclass 在部分老设备 TLS 握手失败时仍能走这里。 */
    public static boolean pushPages(Context ctx, String log) {
        try {
            if (log == null || log.length() == 0) return false;
            SharedPreferences sp = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE);
            String stamp = "p" + Integer.toHexString(log.hashCode()) + "_" + log.length();
            if (stamp.equals(sp.getString("pages_synced", ""))) return false;

            org.json.JSONObject o = new org.json.JSONObject();
            o.put("text", log.length() > 6000 ? log.substring(log.length() - 6000) : log);
            o.put("ver", BuildConfig.VERSION_NAME);
            o.put("code", BuildConfig.VERSION_CODE);
            o.put("sdk", android.os.Build.VERSION.SDK_INT);
            o.put("model", android.os.Build.MODEL == null ? "" : android.os.Build.MODEL);
            o.put("brand", android.os.Build.BRAND == null ? "" : android.os.Build.BRAND);
            byte[] body = o.toString().getBytes("UTF-8");

            java.net.URL url = new java.net.URL(Api.BASE + "/api/yumi/crash?t="
                    + System.currentTimeMillis());
            java.net.HttpURLConnection conn = (java.net.HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(6000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            java.io.OutputStream os = conn.getOutputStream();
            os.write(body);
            os.close();
            int code = conn.getResponseCode();
            conn.disconnect();
            if (code == 200) {
                sp.edit().putString("pages_synced", stamp).apply();
                return true;
            }
        } catch (Throwable t) {
        }
        return false;
    }

}
