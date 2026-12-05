package yumi.music.store;

import android.graphics.Color;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;

/**
 * v425：云端主题描述协议。
 *
 * 以前的 UI/播放页/唱片都靠整数 index 对应 Java 里的硬编码分支；v425 起，
 * 云端 pack.json 可以带一份 theme 配置，客户端按参数渲染，新增同协议的
 * 主题只需要上传预览图和 zip，不必再改 APK。
 *
 * 只描述数据，不下发可执行代码。
 */
public class CloudThemeSpec {

    public static final String KIND_COVER = "cover";
    public static final String KIND_PLAY = "play";

    public String raw = "";
    public String kind = "";

    // ---------- 唱片 ----------
    /** vinyl / rounded / circle / polaroid / mask */
    public String shape = "vinyl";
    public boolean spin = true;
    public int radiusDp = 16;
    public int borderDp = 1;
    public int borderColor = 0x66FFFFFF;
    public int discTop = 0xFF27313A;
    public int discMid = 0xFF141A20;
    public int discBottom = 0xFF070A0D;
    public float innerScale = 0.62f;
    public float padding = 0.06f;
    public String labelText = "";
    public int labelColor = 0xFFF2F5F8;
    public String mask = "";
    public ArrayList<Ring> rings = new ArrayList<Ring>();
    /** v426：scene 图层；存在时优先于 shape/rings 的通用参数渲染。 */
    public CloudScene scene = null;

    // ---------- 播放页 ----------
    /** gradient / color / image / none */
    public String bgType = "gradient";
    public int bgTop = 0xFF101722;
    public int bgMid = 0xFF0A1119;
    public int bgBottom = 0xFF030609;
    public int bgColor = 0xFF030609;
    public float bgAlpha = 1f;
    public String bgOrientation = "top_bottom";
    /** horizontal / vertical */
    public String layoutOrientation = "horizontal";
    public String[] order = new String[]{"art", "lyric", "queue"};
    public float artWeight = 1f;
    public float lyricWeight = 1.35f;
    public float queueWeight = 0f;
    public boolean queue = false;
    public boolean artVisible = true;
    public int artSizeDp = 0;
    public boolean controls = true;
    public String lyricAlign = "center";
    public int lyricCurrentSp = 0;
    public int lyricNextSp = 0;
    public int lyricNextCount = -1;
    public boolean lyricShadow = false;
    public int lyricPadLeft = -1;
    public int lyricPadTop = -1;
    public int lyricPadRight = -1;
    public int lyricPadBottom = -1;
    public String queueBgColor = "";
    /** v426：播放页任意布局树；存在时优先于 order/weights。 */
    public CloudNode tree = null;
    public CloudNode treePortrait = null;

    public static class Ring {
        public float inset = 0.92f;
        public int widthDp = 1;
        public int color = 0x55FFFFFF;
    }

    public boolean isCover() {
        return KIND_COVER.equals(kind);
    }

    public boolean isPlay() {
        return KIND_PLAY.equals(kind);
    }

    public static CloudThemeSpec parse(String raw) {
        if (raw == null || raw.trim().length() == 0) return null;
        try {
            return parse(new JSONObject(raw), raw);
        } catch (Throwable t) {
            return null;
        }
    }

    public static CloudThemeSpec parse(JSONObject o) {
        return o == null ? null : parse(o, o.toString());
    }

    private static CloudThemeSpec parse(JSONObject o, String raw) {
        if (o == null) return null;
        String kind = o.optString("kind", "");
        if (kind.length() == 0) return null;
        CloudThemeSpec s = new CloudThemeSpec();
        s.raw = raw == null ? o.toString() : raw;
        s.kind = kind;

        if (KIND_COVER.equals(kind)) {
            String shape = o.optString("shape", "vinyl");
            if (shape.length() > 0) s.shape = shape;
            s.spin = o.optBoolean("spin", true);
            s.radiusDp = Math.max(0, o.optInt("radius", 16));
            s.borderDp = Math.max(0, o.optInt("border", o.optInt("borderWidth", 1)));
            s.borderColor = color(o.optString("borderColor", "#66FFFFFF"), 0x66FFFFFF);
            JSONArray disc = o.optJSONArray("disc");
            if (disc == null) disc = o.optJSONArray("discColors");
            if (disc != null) {
                if (disc.length() > 0) s.discTop = color(disc.optString(0, ""), s.discTop);
                if (disc.length() > 1) s.discMid = color(disc.optString(1, ""), s.discMid);
                if (disc.length() > 2) s.discBottom = color(disc.optString(2, ""), s.discBottom);
            }
            s.innerScale = (float) o.optDouble("innerScale",
                    o.optDouble("inner", s.innerScale));
            if (s.innerScale <= 0.2f) s.innerScale = 0.62f;
            if (s.innerScale > 0.95f) s.innerScale = 0.62f;
            s.padding = (float) o.optDouble("padding", s.padding);
            if (s.padding < 0f) s.padding = 0f;
            if (s.padding > 0.35f) s.padding = 0.35f;
            s.mask = o.optString("mask", "");
            Object label = o.opt("label");
            if (label instanceof JSONObject) {
                JSONObject l = (JSONObject) label;
                s.labelText = l.optString("text", "");
                s.labelColor = color(l.optString("color", "#F2F5F8"), s.labelColor);
            } else if (label != null) {
                s.labelText = String.valueOf(label);
            }
            Object sceneObj = o.opt("scene");
            if (sceneObj instanceof JSONObject) {
                s.scene = CloudScene.parse((JSONObject) sceneObj);
                if (s.scene != null) s.shape = "scene";
            }
            JSONArray rings = o.optJSONArray("rings");
            if (rings != null) {
                for (int i = 0; i < rings.length(); i++) {
                    JSONObject r = rings.optJSONObject(i);
                    if (r == null) continue;
                    Ring ring = new Ring();
                    ring.inset = (float) r.optDouble("inset", 0.92f);
                    if (ring.inset <= 0f || ring.inset > 1f) ring.inset = 0.92f;
                    ring.widthDp = Math.max(1, r.optInt("width", 1));
                    ring.color = color(r.optString("color", "#55FFFFFF"), 0x55FFFFFF);
                    s.rings.add(ring);
                }
            }
            return s;
        }

        if (KIND_PLAY.equals(kind)) {
            Object bgObj = o.opt("background");
            if (bgObj instanceof JSONObject) {
                JSONObject bg = (JSONObject) bgObj;
                s.bgType = bg.optString("type", "gradient");
                s.bgAlpha = (float) bg.optDouble("alpha", 1);
                s.bgOrientation = bg.optString("orientation", "top_bottom");
                JSONArray colors = bg.optJSONArray("colors");
                if (colors != null) {
                    if (colors.length() > 0) s.bgTop = color(colors.optString(0, ""), s.bgTop);
                    if (colors.length() > 1) s.bgMid = color(colors.optString(1, ""), s.bgMid);
                    if (colors.length() > 2) s.bgBottom = color(colors.optString(2, ""), s.bgBottom);
                }
                s.bgColor = color(bg.optString("color", ""), s.bgColor);
            } else if (bgObj != null) {
                s.bgType = String.valueOf(bgObj);
            }

            JSONObject layout = o.optJSONObject("layout");
            if (layout != null) {
                Object treeObj = layout.opt("tree");
                if (treeObj instanceof JSONObject) s.tree = CloudNode.parse((JSONObject) treeObj);
                Object treePortraitObj = layout.opt("treePortrait");
                if (treePortraitObj instanceof JSONObject) {
                    s.treePortrait = CloudNode.parse((JSONObject) treePortraitObj);
                }
                s.layoutOrientation = layout.optString("orientation", "horizontal");
                s.artWeight = (float) layout.optDouble("artWeight", s.artWeight);
                s.lyricWeight = (float) layout.optDouble("lyricWeight", s.lyricWeight);
                s.queueWeight = (float) layout.optDouble("queueWeight", s.queueWeight);
                s.queue = layout.optBoolean("queue", s.queue);
                s.artVisible = layout.optBoolean("art", s.artVisible);
                s.artSizeDp = Math.max(0, layout.optInt("artSize", 0));
                s.controls = layout.optBoolean("controls", s.controls);
                JSONArray order = layout.optJSONArray("order");
                if (order != null && order.length() > 0) {
                    String[] arr = new String[order.length()];
                    for (int i = 0; i < order.length(); i++) arr[i] = order.optString(i, "");
                    s.order = arr;
                }
            }
            Object topTree = o.opt("tree");
            if (topTree instanceof JSONObject) s.tree = CloudNode.parse((JSONObject) topTree);
            Object topTreePortrait = o.opt("treePortrait");
            if (topTreePortrait instanceof JSONObject) s.treePortrait = CloudNode.parse((JSONObject) topTreePortrait);

            JSONObject lyric = o.optJSONObject("lyric");
            if (lyric != null) {
                s.lyricAlign = lyric.optString("align", s.lyricAlign);
                s.lyricCurrentSp = Math.max(0, lyric.optInt("currentSize", 0));
                s.lyricNextSp = Math.max(0, lyric.optInt("nextSize", 0));
                s.lyricNextCount = lyric.optInt("nextCount", -1);
                s.lyricShadow = lyric.optBoolean("shadow", false);
                s.lyricPadLeft = lyric.optInt("padLeft", -1);
                s.lyricPadTop = lyric.optInt("padTop", -1);
                s.lyricPadRight = lyric.optInt("padRight", -1);
                s.lyricPadBottom = lyric.optInt("padBottom", -1);
            }
            s.queueBgColor = o.optString("queueBg", "");
            return s;
        }

        return null;
    }

    private static int color(String s, int def) {
        if (s == null || s.length() == 0) return def;
        try {
            return Color.parseColor(s);
        } catch (Throwable t) {
            return def;
        }
    }
}
