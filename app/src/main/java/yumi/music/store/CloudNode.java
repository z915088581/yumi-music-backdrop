package yumi.music.store;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;

/**
 * v426：通用云端节点。
 *
 * 同一份节点树同时服务两件事：
 *  - cover.scene：场景图层（rect/circle/ring/line/polygon/image/text/group）
 *  - play.layout.tree：播放页布局树（frame/linear/slot/text/image/shape/space）
 *
 * 坐标统一用 0..1 的相对值；尺寸也按父容器比例计算，因此同一份主题能适配
 * 手机竖屏、车机横屏和不同分辨率，不需要在 APK 里写死 dp。
 */
public class CloudNode {

    public static final String T_FRAME = "frame";
    public static final String T_LINEAR = "linear";
    public static final String T_SLOT = "slot";
    public static final String T_TEXT = "text";
    public static final String T_IMAGE = "image";
    public static final String T_SHAPE = "shape";
    public static final String T_SPACE = "space";
    public static final String T_RECT = "rect";
    public static final String T_CIRCLE = "circle";
    public static final String T_RING = "ring";
    public static final String T_LINE = "line";
    public static final String T_POLYGON = "polygon";
    public static final String T_GROUP = "group";
    public static final String T_ARC = "arc";

    public String type = T_FRAME;
    public String slot = "";
    public String bind = "";
    public String text = "";
    public String src = "";
    public String fit = "cover";
    public String shape = "rect";
    public String align = "left";
    public String orientation = "vertical";
    public String blend = "";

    public float x = 0f;
    public float y = 0f;
    public float w = 0.4f;
    public float h = 0.2f;
    public float x2 = 0f;
    public float y2 = 0f;
    public float r = 0.2f;
    public float radius = 0f;
    public float size = 0.04f;
    public float weight = 0f;
    public float alpha = 1f;
    public float rotation = 0f;
    public float strokeWidth = 0f;
    public float angleStart = 0f;
    public float angleSweep = 180f;
    public int strokeColor = 0xFFFFFFFF;
    public float padLeft = 0f;
    public float padTop = 0f;
    public float padRight = 0f;
    public float padBottom = 0f;

    public int color = 0xFFFFFFFF;
    public int maxLines = 1;
    public boolean bold = false;
    public boolean shadow = false;

    public CloudPaint fill = null;
    public CloudPaint stroke = null;
    public CloudPaint background = null;
    public float[] points = null;
    public ArrayList<CloudNode> children = null;

    public static CloudNode parse(JSONObject o) {
        if (o == null) return null;
        CloudNode n = new CloudNode();
        n.type = o.optString("type", T_FRAME);
        n.slot = o.optString("slot", "");
        n.bind = o.optString("bind", "");
        n.text = o.optString("text", "");
        n.src = o.optString("src", "");
        n.fit = o.optString("fit", "cover");
        n.shape = o.optString("shape", "rect");
        n.align = o.optString("align", "left");
        n.orientation = o.optString("orientation", "vertical");
        n.blend = o.optString("blend", "");

        n.x = (float) o.optDouble("x", n.x);
        n.y = (float) o.optDouble("y", n.y);
        n.w = (float) o.optDouble("w", n.w);
        n.h = (float) o.optDouble("h", n.h);
        n.x2 = (float) o.optDouble("x2", n.x);
        n.y2 = (float) o.optDouble("y2", n.y);
        n.r = (float) o.optDouble("r", n.r);
        n.radius = (float) o.optDouble("radius", n.radius);
        n.size = (float) o.optDouble("size", n.size);
        n.weight = (float) o.optDouble("weight", n.weight);
        n.alpha = (float) o.optDouble("alpha", n.alpha);
        n.rotation = (float) o.optDouble("rotation", n.rotation);
        n.strokeWidth = (float) o.optDouble("strokeWidth",
                o.optDouble("strokeWidthPx", n.strokeWidth));
        n.angleStart = (float) o.optDouble("startAngle", n.angleStart);
        n.angleSweep = (float) o.optDouble("sweepAngle", n.angleSweep);
        n.strokeColor = CloudPaint.safeColor(o.optString("strokeColor", ""), n.strokeColor);
        n.padLeft = (float) o.optDouble("padLeft", n.padLeft);
        n.padTop = (float) o.optDouble("padTop", n.padTop);
        n.padRight = (float) o.optDouble("padRight", n.padRight);
        n.padBottom = (float) o.optDouble("padBottom", n.padBottom);

        n.color = CloudPaint.safeColor(o.optString("color", "#FFFFFF"), n.color);
        n.maxLines = Math.max(1, o.optInt("maxLines", n.maxLines));
        n.bold = o.optBoolean("bold", n.bold);
        n.shadow = o.optBoolean("shadow", n.shadow);

        Object fill = o.opt("fill");
        if (fill == null && o.has("color") && isShape(n.type)) fill = o.optString("color", "");
        n.fill = CloudPaint.parse(fill);
        Object bg = o.opt("background");
        n.background = CloudPaint.parse(bg);
        Object stroke = o.opt("stroke");
        if (stroke instanceof JSONObject) {
            n.stroke = CloudPaint.parse(stroke);
            n.strokeWidth = (float) ((JSONObject) stroke).optDouble("width", n.strokeWidth);
            n.strokeColor = CloudPaint.safeColor(((JSONObject) stroke).optString("color", ""), n.strokeColor);
        } else if (stroke instanceof String && ((String) stroke).length() > 0) {
            n.stroke = CloudPaint.parse(stroke);
            n.strokeColor = CloudPaint.safeColor((String) stroke, n.strokeColor);
        } else {
            n.stroke = CloudPaint.parse(o.opt("stroke"));
        }

        JSONArray pts = o.optJSONArray("points");
        if (pts != null) {
            n.points = new float[pts.length()];
            for (int i = 0; i < pts.length(); i++) n.points[i] = (float) pts.optDouble(i, 0);
        }

        JSONArray kids = o.optJSONArray("children");
        if (kids == null) kids = o.optJSONArray("layers");
        if (kids != null) {
            n.children = new ArrayList<CloudNode>();
            for (int i = 0; i < kids.length(); i++) {
                JSONObject c = kids.optJSONObject(i);
                CloudNode child = parse(c);
                if (child != null) n.children.add(child);
            }
        }
        return n;
    }

    private static boolean isShape(String t) {
        return T_SHAPE.equals(t) || T_RECT.equals(t) || T_CIRCLE.equals(t)
                || T_RING.equals(t) || T_LINE.equals(t) || T_POLYGON.equals(t)
                || T_ARC.equals(t);
    }
}
