package yumi.music;

import android.app.Activity;
import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * v289 免 Key 的“AI 诊断包”桥：
 *
 * App 把当前版本、主题色审计、UI 显示自检、问题记录、崩溃日志、运行日志和页面控件树
 * 打包成 JSON，PUT 到固定云端 bin；用户回到豆包对话说“查看 YUMI 诊断包”，
 * 主 Agent 读取同一个 bin 做分析，再把结论写回 bin 的 reply 字段；
 * App 的“查看 AI 回复”再 GET 回来显示。
 *
 * 这不是应用内实时聊天，不需要把模型 Key 放进 APK；实时聊天需要单独的模型接口。
 * 纯原生、API 17 可用。
 */
public class AiDiag {

    public static final String BIN_ID = "bfdbeff";
    private static final String BIN =
            "https://extendsclass.com/api/json-storage/bin/" + BIN_ID;
    private static final int MAX_ISSUES = 12000;
    private static final int MAX_CRASH = 6000;
    private static final int MAX_LOG = 6000;

    public interface Callback {
        void onDone(boolean ok, String message);
    }

    /** 上传当前诊断包；网络线程执行，回调切回主线程 */
    public static void upload(final Activity activity, final String scene,
                              final String themeSummary, final String uiSummary,
                              final Callback cb) {
        upload(activity, scene, themeSummary, uiSummary, "", cb);
    }

    /** v292：一键全检额外上传本地判定报告；旧入口保留，传空字符串 */
    public static void upload(final Activity activity, final String scene,
                              final String themeSummary, final String uiSummary,
                              final String auditSummary, final Callback cb) {
        if (activity == null) return;
        final Context c = activity.getApplicationContext();
        // v290：不截图，上传页面控件树摘要，主 Agent 直接读结构
        String tree = "";
        try {
            tree = ViewTreeDump.dump(activity,
                    activity.getWindow() == null ? null : activity.getWindow().getDecorView(),
                    400, 22000);
        } catch (Throwable ignored) { }
        final String pageTree = tree;
        new Thread(new Runnable() {
            public void run() {
                boolean ok = false;
                String msg;
                try {
                    String body = build(c, scene, themeSummary, uiSummary,
                            auditSummary, pageTree).toString();
                    int code = put(body);
                    ok = code == 200;
                    msg = ok
                            ? "诊断包已上传\n编号：" + BIN_ID
                            + "\n回到豆包对话说：查看 YUMI 诊断包"
                            : "上传失败：HTTP " + code;
                } catch (Throwable t) {
                    msg = "上传失败：" + t.getClass().getSimpleName();
                }
                final boolean fok = ok;
                final String fmsg = msg;
                new Handler(Looper.getMainLooper()).post(new Runnable() {
                    public void run() {
                        if (cb != null) cb.onDone(fok, fmsg);
                    }
                });
            }
        }, "YUMI-AiDiag-Upload").start();
    }

    /** 读取主 Agent 写回的 reply；网络线程执行，回调切回主线程 */
    public static void fetchReply(final Callback cb) {
        new Thread(new Runnable() {
            public void run() {
                boolean ok = false;
                String msg;
                try {
                    String raw = Http.getString(BIN + "?t=" + System.currentTimeMillis());
                    String json = extractJson(raw);
                    if (json.length() == 0) {
                        msg = "云端没有可读的诊断包";
                    } else {
                        JSONObject o = new JSONObject(json);
                        String reply = o.optString("reply", "").trim();
                        String status = o.optString("status", "");
                        String time = o.optString("time", "");
                        if (reply.length() == 0) {
                            msg = "还没有 AI 回复\n诊断包编号：" + BIN_ID
                                    + (time.length() > 0 ? "\n上传时间：" + time : "")
                                    + "\n先回豆包对话说：查看 YUMI 诊断包";
                            ok = true;
                        } else {
                            msg = "AI 回复"
                                    + (time.length() > 0 ? "（" + time + "）" : "") + "：\n\n" + reply;
                            ok = true;
                        }
                        if (status.length() > 0 && reply.length() == 0) {
                            msg += "\n状态：" + status;
                        }
                    }
                } catch (Throwable t) {
                    msg = "读取失败：" + t.getClass().getSimpleName();
                }
                final boolean fok = ok;
                final String fmsg = msg;
                new Handler(Looper.getMainLooper()).post(new Runnable() {
                    public void run() {
                        if (cb != null) cb.onDone(fok, fmsg);
                    }
                });
            }
        }, "YUMI-AiDiag-Fetch").start();
    }

    private static JSONObject build(Context c, String scene, String themeSummary,
                                    String uiSummary, String auditSummary,
                                    String pageTree) throws Exception {
        JSONObject o = new JSONObject();
        o.put("kind", "yumi_diag");
        o.put("status", "waiting");
        o.put("reply", "");
        o.put("ver", BuildConfig.VERSION_NAME);
        o.put("code", BuildConfig.VERSION_CODE);
        o.put("sdk", Build.VERSION.SDK_INT);
        o.put("model", Build.MODEL == null ? "" : Build.MODEL);
        o.put("time", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
                .format(new Date()));
        o.put("scene", scene == null ? "" : scene);
        o.put("theme", themeSummary == null ? "" : themeSummary);
        o.put("ui", uiSummary == null ? "" : uiSummary);
        // v292：一键全检的本地判定摘要；普通 AI 诊断包为空
        o.put("oneclick", auditSummary == null ? "" : auditSummary);
        o.put("tree", pageTree == null ? "" : pageTree);
        o.put("issues", tail(IssueMonitor.read(c), MAX_ISSUES));
        String crash = "";
        try { crash = CrashLog.read(c); } catch (Throwable ignored) { }
        o.put("crash", tail(crash, MAX_CRASH));
        String log = "";
        try { log = YLog.read(); } catch (Throwable ignored) { }
        o.put("log", tail(log, MAX_LOG));
        return o;
    }

    private static int put(String body) throws Exception {
        URL url = new URL(BIN + "?t=" + System.currentTimeMillis());
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        Http.applyTls(conn);
        conn.setRequestMethod("PUT");
        conn.setConnectTimeout(8000);
        conn.setReadTimeout(8000);
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
        OutputStream os = conn.getOutputStream();
        os.write(body.getBytes("UTF-8"));
        os.close();
        int code = conn.getResponseCode();
        conn.disconnect();
        return code;
    }

    /** 云端返回的 JSON 后面可能跟广告 HTML，只截第一个完整 JSON 对象 */
    private static String extractJson(String s) {
        if (s == null) return "";
        int start = s.indexOf('{');
        if (start < 0) return "";
        boolean inString = false, escape = false;
        int depth = 0;
        for (int i = start; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (inString) {
                if (escape) escape = false;
                else if (ch == '\\') escape = true;
                else if (ch == '"') inString = false;
                continue;
            }
            if (ch == '"') inString = true;
            else if (ch == '{') depth++;
            else if (ch == '}') {
                depth--;
                if (depth == 0) return s.substring(start, i + 1);
            }
        }
        return "";
    }

    private static String tail(String s, int max) {
        if (s == null) return "";
        if (s.length() <= max) return s;
        return "……（前略）\n" + s.substring(s.length() - max);
    }
}
