package yumi.music;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.provider.Settings;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.ProtocolException;
import java.net.URL;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.UUID;

/**
 * v423：YUMI 每日使用统计（新增登录账号）。
 *
 * 只在主进程启动时调用一次，每天最多写一条；所有网络请求都在低优先级线程，
 * 失败完全静默，不影响播放、登录和崩溃恢复。
 *
 * 数据不经过自建服务器：按月写入公开 JSON 仓，统计页直接读同一批仓。
 * 每条记录按「日期 + 设备哈希」作为唯一键，服务端 PATCH 合并，天然幂等。
 */
public final class StatsReporter {

    private static final String PREFS = "yumi_stats";
    private static final String READ_BASE = "https://json.extendsclass.com/bin/";
    private static final String WRITE_BASE = "https://extendsclass.com/api/json-storage/bin/";

    /** 2026-11 ~ 2027-04 已预建的月份仓；以后月份落到最后一个仓，统计页仍可读。 */
    private static final String[][] BINS = {
            {"2026-11", "dfdbafa"},
            {"2026-12", "afafffc"},
            {"2027-01", "cedeffd"},
            {"2027-02", "eecdefc"},
            {"2027-03", "aabddfe"},
            {"2027-04", "cfdbcee"}
    };

    private static volatile boolean running = false;

    private StatsReporter() { }

    /** 入口：只做一次极轻量的判断，然后丢到后台线程。 */
    public static void report(final Context context) {
        if (context == null) return;
        try {
            final Context app = context.getApplicationContext();
            final SharedPreferences sp = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            final String day = today();
            final String accountTag = accountTag(app);
            String last = sp.getString("last_day", "");
            String lastAccount = sp.getString("last_account", "");
            boolean pending = sp.getBoolean("pending", false);
            if (day.equals(last) && accountTag.equals(lastAccount) && !pending) return;
            if (running) return;
            running = true;
            Thread t = new Thread(new Runnable() {
                public void run() {
                    try {
                        doReport(app, sp, day, accountTag);
                    } catch (Throwable ignored) {
                    } finally {
                        running = false;
                    }
                }
            }, "yumi-stats");
            t.setPriority(Thread.MIN_PRIORITY);
            t.start();
        } catch (Throwable ignored) { }
    }

    private static void doReport(Context app, SharedPreferences sp, String day, String accountTag) {
        String device = deviceHash(app);
        String uid = accountId(app);
        String nick = accountNick(app, uid);
        JSONObject event = new JSONObject();
        try {
            event.put("d", day);
            event.put("t", System.currentTimeMillis());
            event.put("u", device);
            event.put("v", BuildConfig.VERSION_NAME);
            event.put("m", safe(Build.MODEL));
            event.put("b", safe(Build.BRAND));
            event.put("s", Build.VERSION.SDK_INT);
            event.put("uid", uid);
            event.put("acct", uid.length() > 0 ? nick : "未登录");
        } catch (Throwable ignored) { }

        // IP 与归属地来自 ipwho.is，失败也照常上报，只是字段留空。
        JSONObject geo = null;
        try {
            geo = getJson("https://ipwho.is/?lang=zh-CN");
        } catch (Throwable ignored) { }
        if (geo != null) {
            try {
                if (geo.optBoolean("success", true)) {
                    put(event, "ip", geo.optString("ip", ""));
                    put(event, "c", geo.optString("country", ""));
                    put(event, "r", geo.optString("region", ""));
                    put(event, "y", geo.optString("city", ""));
                    JSONObject conn = geo.optJSONObject("connection");
                    if (conn != null) put(event, "o", conn.optString("isp", ""));
                }
            } catch (Throwable ignored) { }
        }

        String month = day.substring(0, 7);
        String bin = binFor(month);
        boolean ok = false;
        if (bin.length() > 0) {
            ok = patch(bin, "e_" + day + "_" + device, event);
            if (!ok) ok = putMerge(bin, "e_" + day + "_" + device, event);
        }

        try {
            SharedPreferences.Editor ed = sp.edit();
            if (ok) {
                ed.putString("last_day", day);
                ed.putString("last_account", accountTag);
                ed.putBoolean("pending", false);
                ed.remove("pending_event");
            } else {
                ed.putBoolean("pending", true);
                ed.putString("pending_event", event.toString());
            }
            ed.commit();
        } catch (Throwable ignored) { }
    }

    private static String accountId(Context app) {
        try {
            SharedPreferences sp = app.getSharedPreferences("yumi_account", Context.MODE_PRIVATE);
            if (!sp.getBoolean("logged_in", false)) return "";
            String id = sp.getString("user", "");
            return id != null && id.matches("\\d{8}") ? id : "";
        } catch (Throwable ignored) {
            return "";
        }
    }

    private static String accountNick(Context app, String id) {
        if (id == null || id.length() == 0) return "未登录";
        try {
            SharedPreferences acc = app.getSharedPreferences("yumi_account", Context.MODE_PRIVATE);
            String nick = acc.getString("nick_" + id, "");
            if (nick == null || nick.length() == 0) {
                nick = app.getSharedPreferences("yumi_acct_" + id, Context.MODE_PRIVATE)
                        .getString("nick", "");
            }
            return nick == null || nick.length() == 0 ? id : nick;
        } catch (Throwable ignored) {
            return id;
        }
    }

    private static String accountTag(Context app) {
        String uid = accountId(app);
        if (uid.length() == 0) return "guest";
        return uid + "|" + accountNick(app, uid);
    }

    private static String binFor(String month) {
        for (int i = 0; i < BINS.length; i++) {
            if (BINS[i][0].equals(month)) return BINS[i][1];
        }
        // 预建范围之外：未来用最后一个仓，过去用第一个仓；统计页会合并读取。
        if (BINS.length > 0) {
            String first = BINS[0][0];
            String last = BINS[BINS.length - 1][0];
            if (month.compareTo(last) > 0) return BINS[BINS.length - 1][1];
            if (month.compareTo(first) < 0) return BINS[0][1];
        }
        return "";
    }

    /** PATCH 单键合并；Android 4.4+ 的 HttpURLConnection 支持 PATCH。 */
    private static boolean patch(String bin, String key, JSONObject event) {
        HttpURLConnection conn = null;
        try {
            JSONObject patch = new JSONObject();
            patch.put(key, event);
            conn = open(WRITE_BASE + bin, "PATCH", 6000, 8000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            byte[] body = patch.toString().getBytes("UTF-8");
            conn.setFixedLengthStreamingMode(body.length);
            OutputStream os = conn.getOutputStream();
            os.write(body);
            os.flush();
            os.close();
            int code = conn.getResponseCode();
            String text = readAll(code >= 400 ? conn.getErrorStream() : conn.getInputStream());
            return code >= 200 && code < 300 && text.indexOf("\"status\": 0") >= 0;
        } catch (ProtocolException pe) {
            return false;
        } catch (Throwable ignored) {
            return false;
        } finally {
            try { if (conn != null) conn.disconnect(); } catch (Throwable ignored) { }
        }
    }

    /** 老系统没有 PATCH 时的兜底：读整仓、合并、PUT。只在少数低版本设备上走。 */
    private static boolean putMerge(String bin, String key, JSONObject event) {
        HttpURLConnection conn = null;
        try {
            JSONObject root = getJson(READ_BASE + bin + "?t=" + System.currentTimeMillis());
            if (root == null) root = new JSONObject();
            root.put(key, event);
            conn = open(WRITE_BASE + bin, "PUT", 7000, 9000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            byte[] body = root.toString().getBytes("UTF-8");
            conn.setFixedLengthStreamingMode(body.length);
            OutputStream os = conn.getOutputStream();
            os.write(body);
            os.flush();
            os.close();
            int code = conn.getResponseCode();
            String text = readAll(code >= 400 ? conn.getErrorStream() : conn.getInputStream());
            return code >= 200 && code < 300 && text.indexOf("\"status\": 0") >= 0;
        } catch (Throwable ignored) {
            return false;
        } finally {
            try { if (conn != null) conn.disconnect(); } catch (Throwable ignored) { }
        }
    }

    private static HttpURLConnection open(String url, String method, int connect, int read) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(connect);
        conn.setReadTimeout(read);
        conn.setUseCaches(false);
        conn.setRequestMethod(method);
        conn.setRequestProperty("Accept", "application/json");
        conn.setRequestProperty("User-Agent", "YUMI-MUSIC/" + BuildConfig.VERSION_CODE);
        return conn;
    }

    private static JSONObject getJson(String url) {
        HttpURLConnection conn = null;
        InputStream in = null;
        try {
            conn = open(url, "GET", 5000, 6000);
            in = conn.getInputStream();
            String text = readAll(in);
            int start = text.indexOf('{');
            if (start < 0) return null;
            int depth = 0;
            boolean str = false, esc = false;
            for (int i = start; i < text.length(); i++) {
                char c = text.charAt(i);
                if (str) {
                    if (esc) esc = false;
                    else if (c == '\\') esc = true;
                    else if (c == '"') str = false;
                } else {
                    if (c == '"') str = true;
                    else if (c == '{') depth++;
                    else if (c == '}') {
                        depth--;
                        if (depth == 0) return new JSONObject(text.substring(start, i + 1));
                    }
                }
            }
            return null;
        } catch (Throwable ignored) {
            return null;
        } finally {
            try { if (in != null) in.close(); } catch (Throwable ignored) { }
            try { if (conn != null) conn.disconnect(); } catch (Throwable ignored) { }
        }
    }

    private static String readAll(InputStream in) {
        if (in == null) return "";
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toString("UTF-8");
        } catch (Throwable ignored) {
            return "";
        }
    }

    private static void put(JSONObject o, String k, String v) {
        try { if (v != null && v.length() > 0) o.put(k, v); } catch (Throwable ignored) { }
    }

    private static String safe(String s) { return s == null ? "" : s; }

    private static String today() {
        try {
            return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        } catch (Throwable t) {
            return "";
        }
    }

    private static String deviceHash(Context app) {
        try {
            SharedPreferences sp = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            String id = "";
            try { id = Settings.Secure.getString(app.getContentResolver(), Settings.Secure.ANDROID_ID); } catch (Throwable ignored) { }
            if (id == null || id.length() == 0) {
                id = sp.getString("device_seed", "");
                if (id == null || id.length() == 0) {
                    id = UUID.randomUUID().toString();
                    sp.edit().putString("device_seed", id).commit();
                }
            }
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest((app.getPackageName() + "|" + id).getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < bytes.length && sb.length() < 12; i++) {
                String h = Integer.toHexString(bytes[i] & 0xff);
                if (h.length() == 1) sb.append('0');
                sb.append(h);
            }
            return sb.toString();
        } catch (Throwable t) {
            return "unknown";
        }
    }
}
