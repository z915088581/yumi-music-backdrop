package yumi.music.store;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * v426：云端主题引擎的最小画笔。
 *
 * 支持纯色、线性渐变、径向渐变三种填充；场景层和播放页布局树共用。
 * 只解析颜色/渐变参数，不执行任何云端代码。
 */
public class CloudPaint {

    public String type = "none";
    public int color = 0;
    public int[] colors = null;
    public float[] stops = null;
    public float angle = 90f;
    public float cx = 0.5f;
    public float cy = 0.5f;
    public float radius = 0.7f;
    public float alpha = 1f;

    public boolean isEmpty() {
        return "none".equals(type) && color == 0 && colors == null;
    }

    public static CloudPaint parse(Object o) {
        if (o == null) return null;
        if (o instanceof String) {
            String s = (String) o;
            if (s.length() == 0) return null;
            CloudPaint p = new CloudPaint();
            p.type = "color";
            p.color = safeColor(s, 0);
            return p;
        }
        if (!(o instanceof JSONObject)) return null;
        JSONObject j = (JSONObject) o;
        CloudPaint p = new CloudPaint();
        p.type = j.optString("type", "color");
        p.color = safeColor(j.optString("color", ""), 0);
        p.angle = (float) j.optDouble("angle", 90);
        p.cx = (float) j.optDouble("cx", 0.5);
        p.cy = (float) j.optDouble("cy", 0.5);
        p.radius = (float) j.optDouble("radius", 0.7);
        p.alpha = (float) j.optDouble("alpha", 1);
        if (p.alpha < 0f) p.alpha = 0f;
        if (p.alpha > 1f) p.alpha = 1f;
        JSONArray arr = j.optJSONArray("colors");
        if (arr != null && arr.length() > 0) {
            p.colors = new int[arr.length()];
            for (int i = 0; i < arr.length(); i++) {
                p.colors[i] = safeColor(arr.optString(i, ""), 0);
            }
        }
        JSONArray st = j.optJSONArray("stops");
        if (st != null && st.length() > 0) {
            p.stops = new float[st.length()];
            for (int i = 0; i < st.length(); i++) {
                p.stops[i] = (float) st.optDouble(i, 0);
            }
        }
        return p;
    }

    public static int safeColor(String s, int def) {
        if (s == null || s.length() == 0) return def;
        try {
            return Color.parseColor(s);
        } catch (Throwable t) {
            return def;
        }
    }

    public Drawable makeDrawable(Context ctx, float radiusPx) {
        if ("color".equals(type)) {
            GradientDrawable g = new GradientDrawable();
            g.setColor(color);
            g.setCornerRadius(Math.max(0f, radiusPx));
            return g;
        }
        if ("gradient".equals(type) && colors != null && colors.length > 0) {
            GradientDrawable g = new GradientDrawable();
            g.setOrientation(orientation(angle));
            g.setColors(colors);
            if (stops != null && stops.length == colors.length && colors.length >= 2) {
                // GradientDrawable 只接受等距渐变；stops 由场景渲染器处理。
            }
            g.setCornerRadius(Math.max(0f, radiusPx));
            g.setAlpha((int) (255 * alpha));
            return g;
        }
        return new ColorDrawable(0);
    }

    public Shader makeShader(RectF r) {
        if (colors == null || colors.length < 2) return null;
        if ("radial".equals(type)) {
            float cxp = r.left + r.width() * cx;
            float cyp = r.top + r.height() * cy;
            float rad = Math.max(1f, Math.max(r.width(), r.height()) * radius);
            return new RadialGradient(cxp, cyp, rad, colors, positions(), Shader.TileMode.CLAMP);
        }
        float dx = (float) Math.cos(Math.toRadians(angle));
        float dy = (float) Math.sin(Math.toRadians(angle));
        float cx0 = r.centerX() - dx * r.width() / 2f;
        float cy0 = r.centerY() - dy * r.height() / 2f;
        float cx1 = r.centerX() + dx * r.width() / 2f;
        float cy1 = r.centerY() + dy * r.height() / 2f;
        return new LinearGradient(cx0, cy0, cx1, cy1, colors, positions(), Shader.TileMode.CLAMP);
    }

    private float[] positions() {
        int n = colors == null ? 0 : colors.length;
        if (n <= 0) return new float[]{0f, 1f};
        if (stops != null && stops.length == n) return stops;
        float[] p = new float[n];
        for (int i = 0; i < n; i++) p[i] = n == 1 ? 0f : (float) i / (float) (n - 1);
        return p;
    }

    public void applyPaint(Paint p, RectF r) {
        p.reset();
        p.setAntiAlias(true);
        p.setStyle(Paint.Style.FILL);
        if ("color".equals(type)) {
            p.setColor(color);
        } else {
            Shader s = makeShader(r);
            if (s != null) p.setShader(s);
            else p.setColor(colors != null && colors.length > 0 ? colors[0] : color);
        }
        p.setAlpha((int) (255 * alpha));
    }

    private static GradientDrawable.Orientation orientation(float angle) {
        float a = angle % 360f;
        if (a < 0) a += 360f;
        if (a < 22.5f || a >= 337.5f) return GradientDrawable.Orientation.LEFT_RIGHT;
        if (a < 67.5f) return GradientDrawable.Orientation.TL_BR;
        if (a < 112.5f) return GradientDrawable.Orientation.TOP_BOTTOM;
        if (a < 157.5f) return GradientDrawable.Orientation.TR_BL;
        if (a < 202.5f) return GradientDrawable.Orientation.RIGHT_LEFT;
        if (a < 247.5f) return GradientDrawable.Orientation.BR_TL;
        if (a < 292.5f) return GradientDrawable.Orientation.BOTTOM_TOP;
        return GradientDrawable.Orientation.BL_TR;
    }
}
