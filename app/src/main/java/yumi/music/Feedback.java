package yumi.music;

import android.content.Context;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * v164 在线反馈：
 *  1) 关键词规则自动分类（网络/播放/界面/音源/功能建议/其他），无需联网、无延迟；
 *  2) 提交到 /api/yumi/feedback；
 *  3) 无论提交成功与否都先写本地队列（车机断网时也不丢），下次联网自动补传。
 */
public class Feedback {

    // 分类 id（网页端与此保持一致）
    public static final String CAT_NET = "net";
    public static final String CAT_PLAY = "play";
    public static final String CAT_UI = "ui";
    public static final String CAT_AUDIO = "audio";
    public static final String CAT_FEATURE = "feature";
    public static final String CAT_OTHER = "other";

    public static String catName(String cat) {
        if (CAT_NET.equals(cat)) return "网络问题";
        if (CAT_PLAY.equals(cat)) return "播放问题";
        if (CAT_UI.equals(cat)) return "界面问题";
        if (CAT_AUDIO.equals(cat)) return "音源音质";
        if (CAT_FEATURE.equals(cat)) return "功能建议";
        return "其他";
    }

    /** 分类关键词表：命中越多分越高，取最高分 */
    private static final String[][] DICT = {
            {CAT_NET, "网络|联网|连不上|连接失败|加载|加载失败|加载慢|超时|断网|没网|无网络|网速|wifi|无线|流量|网络错误|请求失败|服务器|一直转圈|转圈"},
            {CAT_PLAY, "没声音|无声|不出声|没声|卡顿|卡住|进度|进度条|播放失败|播不了|不能播放|闪退|崩溃|自动退出|自动暂停|停了|跳歌|切歌|暂停|继续播放|音画|不同步|杂音|爆音|破音|一卡一卡"},
            {CAT_UI, "界面|显示|错位|遮挡|挡住|看不见|看不清|看不全|字体|字号|颜色|配色|布局|按钮|图标|重叠|重叠|花了|黑屏|白屏|适配|横屏|竖屏|屏"},
            {CAT_AUDIO, "音质|音源|没版权|版权|试听|30秒|三十秒|vip|收费|会员|听不了|原唱|伴奏|翻唱|杂歌|音色|音量"},
            {CAT_FEATURE, "希望|建议|能不能|可以加|增加|支持|加个|加一个|新增|功能|想要|能否|求|适配|优化|改进|做个"},
    };

    /** 自动分类：返回分类 id */
    public static String classify(String text) {
        if (text == null || text.trim().length() == 0) return CAT_OTHER;
        String t = text.toLowerCase(Locale.US);
        int best = 0;
        String bestCat = CAT_OTHER;
        for (int i = 0; i < DICT.length; i++) {
            String[] words = DICT[i][1].split("\\|");
            int score = 0;
            for (int k = 0; k < words.length; k++) {
                if (t.indexOf(words[k].toLowerCase(Locale.US)) >= 0) score++;
            }
            if (score > best) {
                best = score;
                bestCat = DICT[i][0];
            }
        }
        // 「希望支持xx」这类偏建议：功能词命中≥2 且带请求语气，归到功能建议
        if (bestCat == CAT_OTHER && (t.indexOf("希望") >= 0 || t.indexOf("建议") >= 0)) {
            return CAT_FEATURE;
        }
        return bestCat;
    }

    // ---------------- 本地队列 ----------------

    private static File storeFile(Context ctx) {
        return new File(ctx.getFilesDir(), "feedback_queue.json");
    }

    public static synchronized List<JSONObject> loadLocal(Context ctx) {
        List<JSONObject> out = new ArrayList<JSONObject>();
        try {
            File f = storeFile(ctx);
            if (!f.exists()) return out;
            StringBuilder sb = new StringBuilder();
            BufferedReader r = new BufferedReader(
                    new InputStreamReader(new FileInputStream(f), "UTF-8"));
            String line;
            while ((line = r.readLine()) != null) sb.append(line);
            r.close();
            JSONArray arr = new JSONArray(sb.toString());
            for (int i = 0; i < arr.length(); i++) out.add(arr.getJSONObject(i));
        } catch (Throwable t) {
        }
        return out;
    }

    private static synchronized void saveLocal(Context ctx, List<JSONObject> list) {
        try {
            JSONArray arr = new JSONArray();
            for (int i = 0; i < list.size(); i++) arr.put(list.get(i));
            FileOutputStream fos = new FileOutputStream(storeFile(ctx), false);
            fos.write(arr.toString().getBytes("UTF-8"));
            fos.close();
        } catch (Throwable t) {
        }
    }

    /** 组装一条反馈记录（含设备指纹，便于定位车机问题） */
    public static JSONObject build(String text, boolean withLog) {
        JSONObject o = new JSONObject();
        try {
            o.put("id", System.currentTimeMillis() + "-" + (int) (Math.random() * 100000));
            o.put("ts", System.currentTimeMillis());
            String cat = classify(text);
            o.put("cat", cat);
            o.put("text", text == null ? "" : text.trim());
            o.put("ver", BuildConfig.VERSION_NAME);
            o.put("sdk", Build.VERSION.SDK_INT);
            o.put("model", Build.MODEL == null ? "" : Build.MODEL);
            o.put("brand", Build.BRAND == null ? "" : Build.BRAND);
            o.put("synced", false);
            if (withLog) {
                // 只带最近 1200 字，避免请求体过大
                String log = YLog.read();
                if (log != null && log.indexOf("暂无") < 0) {
                    o.put("log", log.length() > 1200
                            ? log.substring(log.length() - 1200) : log);
                }
            }
        } catch (Throwable t) {
        }
        return o;
    }

    /** 提交一条：先入本地队列，再尝试上传；失败保留待补传 */
    public static void submit(Context ctx, JSONObject rec) {
        List<JSONObject> list = loadLocal(ctx);
        list.add(rec);
        // 本地最多留 200 条
        while (list.size() > 200) list.remove(0);
        saveLocal(ctx, list);
        YLog.log("反馈已留存本地，待上传：" + rec.optString("id"));
        final Context fctx = ctx;
        new Thread(new Runnable() {
            public void run() {
                flush(fctx);
            }
        }).start();
    }

    /** 把未同步的全部补传（启动时也可调） */
    public static void flush(Context ctx) {
        try {
            List<JSONObject> list = loadLocal(ctx);
            boolean changed = false;
            for (int i = 0; i < list.size(); i++) {
                JSONObject o = list.get(i);
                if (o.optBoolean("synced", false)) continue;
                if (post(o)) {
                    o.put("synced", true);
                    changed = true;
                }
            }
            if (changed) saveLocal(ctx, list);
        } catch (Throwable t) {
        }
    }

    private static boolean post(JSONObject rec) {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(Api.BASE + "/api/yumi/feedback");
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(20000);
            conn.setReadTimeout(20000);
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            OutputStream os = conn.getOutputStream();
            os.write(rec.toString().getBytes("UTF-8"));
            os.close();
            int code = conn.getResponseCode();
            if (code != 200 && code != 201) {
                YLog.log("反馈上传 HTTP " + code);
                return false;
            }
            // 关键：接口未部署时站点会回落成首页 HTML，同样返回 200。
            // 必须校验响应体是 {"ok":true}，否则会变成"假成功"、永远不再补传。
            StringBuilder sb = new StringBuilder();
            BufferedReader br = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), "UTF-8"));
            String line;
            int guard = 0;
            while ((line = br.readLine()) != null && guard++ < 20) sb.append(line);
            br.close();
            String body = sb.toString();
            boolean ok = body.indexOf("\"ok\":true") >= 0 || body.indexOf("\"ok\": true") >= 0;
            YLog.log("反馈上传 HTTP " + code + " 响应="
                    + (body.length() > 120 ? body.substring(0, 120) : body));
            return ok;
        } catch (Throwable t) {
            YLog.log("反馈上传失败：" + t);
            return false;
        } finally {
            if (conn != null) try { conn.disconnect(); } catch (Throwable t) { }
        }
    }

    // ---------------- v363 反馈回复 ----------------

    /** 读取一条反馈的全部回复，楼层不限；返回按时间正序。 */
    public static List<JSONObject> fetchReplies(String parent) throws Exception {
        List<JSONObject> out = new ArrayList<JSONObject>();
        if (parent == null || parent.trim().length() == 0) return out;
        HttpURLConnection conn = null;
        try {
            String u = Api.BASE + "/api/yumi/feedback?replies="
                    + java.net.URLEncoder.encode(parent.trim(), "UTF-8")
                    + "&t=" + System.currentTimeMillis();
            conn = (HttpURLConnection) new URL(u).openConnection();
            conn.setConnectTimeout(20000);
            conn.setReadTimeout(20000);
            conn.setRequestMethod("GET");
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("Cache-Control", "no-cache");
            int code = conn.getResponseCode();
            if (code != 200) throw new Exception("HTTP " + code);
            BufferedReader br = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            int guard = 0;
            while ((line = br.readLine()) != null && guard++ < 4096) sb.append(line);
            br.close();
            String body = sb.toString().trim();
            if (!body.startsWith("[")) throw new Exception("接口返回异常");
            JSONArray arr = new JSONArray(body);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                JSONObject clean = new JSONObject();
                clean.put("id", o.optString("id", ""));
                clean.put("parent", o.optString("parent", parent));
                clean.put("ts", o.optLong("ts", 0));
                clean.put("nick", o.optString("nick", "匿名用户"));
                clean.put("uid", o.optString("uid", ""));
                clean.put("text", o.optString("text", ""));
                out.add(clean);
            }
        } finally {
            if (conn != null) try { conn.disconnect(); } catch (Throwable t) { }
        }
        return out;
    }

    /** 给一条反馈追加回复；服务端用独立 fbr: 键保存，不限楼层。 */
    public static void sendReply(String parent, String text, String uid, String nick)
            throws Exception {
        if (parent == null || parent.trim().length() == 0) throw new Exception("缺少反馈 ID");
        if (text == null || text.trim().length() == 0) throw new Exception("回复为空");
        JSONObject body = new JSONObject();
        body.put("replyTo", parent.trim());
        body.put("text", text.trim());
        body.put("ts", System.currentTimeMillis());
        body.put("id", System.currentTimeMillis() + "-" + (int) (Math.random() * 100000));
        body.put("uid", uid == null ? "" : uid);
        body.put("nick", nick == null || nick.length() == 0 ? "匿名用户" : nick);
        body.put("ver", BuildConfig.VERSION_NAME);
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(
                    Api.BASE + "/api/yumi/feedback").openConnection();
            conn.setConnectTimeout(20000);
            conn.setReadTimeout(20000);
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            OutputStream os = conn.getOutputStream();
            os.write(body.toString().getBytes("UTF-8"));
            os.close();
            int code = conn.getResponseCode();
            if (code != 200 && code != 201) throw new Exception("HTTP " + code);
            BufferedReader br = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            int guard = 0;
            while ((line = br.readLine()) != null && guard++ < 12) sb.append(line);
            br.close();
            String resp = sb.toString();
            if (resp.indexOf("\"ok\":true") < 0 && resp.indexOf("\"ok\": true") < 0) {
                throw new Exception("服务端未确认回复");
            }
            YLog.log("反馈回复已提交：" + parent);
        } finally {
            if (conn != null) try { conn.disconnect(); } catch (Throwable t) { }
        }
    }

    // ---------------- v347 公开反馈（已提反馈） ----------------

    /**
     * 拉取公开反馈列表。服务端 GET 返回 JSON 数组；这里只保留展示需要的字段，
     * 不把日志、机型、IP 等设备信息带进界面。crash 记录属于崩溃日志，不混入反馈。
     */
    public static List<JSONObject> fetchPublic(int limit) throws Exception {
        List<JSONObject> out = new ArrayList<JSONObject>();
        HttpURLConnection conn = null;
        try {
            String u = Api.BASE + "/api/yumi/feedback?limit=" + Math.max(1, Math.min(limit, 500))
                    + "&t=" + System.currentTimeMillis();
            URL url = new URL(u);
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(20000);
            conn.setReadTimeout(20000);
            conn.setRequestMethod("GET");
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("Cache-Control", "no-cache");
            int code = conn.getResponseCode();
            if (code != 200) throw new Exception("HTTP " + code);
            BufferedReader br = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            int guard = 0;
            while ((line = br.readLine()) != null && guard++ < 4096) sb.append(line);
            br.close();
            String body = sb.toString().trim();
            if (!body.startsWith("[")) throw new Exception("接口返回异常");
            JSONArray arr = new JSONArray(body);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String cat = o.optString("cat", CAT_OTHER);
                if ("crash".equals(cat)) continue;
                String text = o.optString("text", "").trim();
                if (text.length() == 0) continue;
                if (!CAT_NET.equals(cat) && !CAT_PLAY.equals(cat) && !CAT_UI.equals(cat)
                        && !CAT_AUDIO.equals(cat) && !CAT_FEATURE.equals(cat)
                        && !CAT_OTHER.equals(cat)) {
                    cat = classify(text);
                }
                JSONObject clean = new JSONObject();
                clean.put("id", o.optString("id", ""));
                clean.put("ts", o.optLong("ts", 0));
                clean.put("cat", cat);
                clean.put("text", text);
                clean.put("ver", o.optString("ver", ""));
                out.add(clean);
            }
            // 服务端已按时间倒序，这里再兜底排一次，避免旧 KV 顺序错乱
            java.util.Collections.sort(out, new java.util.Comparator<JSONObject>() {
                public int compare(JSONObject a, JSONObject b) {
                    long ta = a.optLong("ts", 0);
                    long tb = b.optLong("ts", 0);
                    if (tb > ta) return 1;
                    if (tb < ta) return -1;
                    return 0;
                }
            });
        } finally {
            if (conn != null) try { conn.disconnect(); } catch (Throwable t) { }
        }
        return out;
    }

    /** 公开列表只展示文字；手机号、邮箱做遮挡，避免把别人的隐私直接摊开。 */
    public static String publicText(String s) {
        if (s == null) return "";
        String t = s.trim();
        try {
            t = t.replaceAll("\\b\\d{17}[\\dXx]\\b", "[证件号已隐藏]");
            t = t.replaceAll("(?:\\+?86[- ]?)?1[3-9]\\d{9}", "[手机号已隐藏]");
            t = t.replaceAll("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}", "[邮箱已隐藏]");
            t = t.replaceAll("(?i)(QQ|微信|WeChat|VX)[:：\\s]*[A-Za-z0-9_-]{5,}", "$1：[已隐藏]");
        } catch (Throwable ignored) { }
        if (t.length() > 1200) t = t.substring(0, 1200) + "…";
        return t;
    }

    /** 导出为可粘贴文本（无后端时也能把内容交给开发者） */
    public static String exportText(Context ctx) {
        StringBuilder sb = new StringBuilder();
        List<JSONObject> list = loadLocal(ctx);
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);
        for (int i = 0; i < list.size(); i++) {
            JSONObject o = list.get(i);
            sb.append("#").append(i + 1).append(" ")
                    .append(f.format(new Date(o.optLong("ts", 0))))
                    .append(" [").append(catName(o.optString("cat")))
                    .append("] ").append(o.optString("text")).append("\n");
        }
        return sb.length() == 0 ? "（暂无反馈记录）" : sb.toString();
    }
}
