package yumi.music;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;

/** 启动页 16:9 整屏缩略：0 呼吸环 / 1 声波 / 2 唱片 / 3 极简文字 */
public class SplashPreviewView extends View {

    private final int style;
    private boolean selected;
    private int accent = 0xFF2FC6C6;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    public SplashPreviewView(Context c, int style, boolean selected) {
        super(c);
        this.style = style;
        this.selected = selected;
        try {
            accent = new yumi.music.store.SkinStore(c).getAccent();
        } catch (Throwable t) {
        }
    }

    @Override
    protected void onMeasure(int wspec, int hspec) {
        int w = MeasureSpec.getSize(wspec);
        if (w <= 0) w = getResources().getDisplayMetrics().widthPixels / 2;
        setMeasuredDimension(w, (int) (w * 9f / 16f));
    }

    private int a(int alpha) {
        return (accent & 0xFFFFFF) | (alpha << 24);
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        float dp = getResources().getDisplayMetrics().density;
        float radius = 9 * dp;

        // 圆角裁剪
        Path clip = new Path();
        clip.addRoundRect(new RectF(0, 0, w, h), radius, radius, Path.Direction.CW);
        c.save();
        c.clipPath(clip);

        if (style == 7) {
            // v394：MAC 启动图已改整屏，预览也同步画整屏浅色桌面，不再画成小窗口。
            drawMacPreview(c, w, h, dp);
            c.restore();
            drawPreviewBorder(c, w, h, dp, radius);
            return;
        }
        if (style == 8) {
            // v395：iPhone 锁屏式启动图预览。
            drawIphonePreview(c, w, h, dp);
            c.restore();
            drawPreviewBorder(c, w, h, dp, radius);
            return;
        }

        // 背景：深青黑渐变 + 中心微光（对齐 bg_splash）
        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0xFF0B1618, 0xFF060C0D}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(new RadialGradient(w / 2f, h * 0.46f, h * 0.62f,
                new int[]{a(0x1F), 0x00000000}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);

        float s = h / 600f;                 // 1dp 对应的像素
        float cy = h / 2f;

        // 垂直堆叠总高度，用于居中偏移
        float artH = style == 0 ? 132 : (style == 1 ? 112 : (style == 2 ? 196 : 0));
        float brandPx = Math.max(11f, (style == 3 ? 56 : 34) * s);
        float subPx = Math.max(7.5f, 12 * s);
        float gapArt = 20 * s, gapSub = 4 * s, gapBar = 26 * s;
        float blockH = artH * s + gapArt + brandPx + gapSub + subPx
                + (style == 3 ? 0 : gapBar + 2 * s);
        float top = cy - blockH / 2f;

        if (style == 0) {
            float r = 66 * s, rcx = w / 2f, rcy = top + r;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1.2f, 1.6f * s));
            p.setColor(a(0x44));
            c.drawCircle(rcx, rcy, r, p);
            p.setColor(a(0x99));
            c.drawCircle(rcx, rcy, r - 3 * s, p);
            // 音符：符头 + 符干 + 符尾
            p.setStyle(Paint.Style.FILL);
            p.setColor(accent);
            float nr = 30 * s;
            c.drawCircle(rcx - nr * 0.42f, rcy + nr * 0.62f, nr * 0.40f, p);
            p.setColor(accent);
            c.drawRect(rcx - nr * 0.16f, rcy - nr * 0.9f, rcx - nr * 0.02f, rcy + nr * 0.62f, p);
            Path flag = new Path();
            flag.moveTo(rcx - nr * 0.02f, rcy - nr * 0.9f);
            flag.quadTo(rcx + nr * 0.5f, rcy - nr * 0.8f, rcx + nr * 0.44f, rcy - nr * 0.3f);
            flag.lineTo(rcx + nr * 0.22f, rcy - nr * 0.42f);
            flag.lineTo(rcx - nr * 0.02f, rcy - nr * 0.5f);
            flag.close();
            c.drawPath(flag, p);
            top += artH * s + gapArt;
        } else if (style == 1) {
            float aw = 260 * s, ah = 112 * s, cx = w / 2f;
            float[] hs = {0.34f, 0.66f, 1.0f, 0.66f, 0.34f};
            float bw = 8 * s, gap = 10 * s;
            float total = hs.length * bw + (hs.length - 1) * gap;
            float x = cx - total / 2f, by = top + s * (112 * 0.5f);
            p.setStyle(Paint.Style.FILL);
            for (int i = 0; i < hs.length; i++) {
                float bh = ah * 0.86f * hs[i];
                p.setColor(a(i == 2 ? 0xFF : 0xAA));
                c.drawRoundRect(new RectF(x, by - bh / 2f, x + bw, by + bh / 2f), bw / 2f, bw / 2f, p);
                x += bw + gap;
            }
            top += artH * s + gapArt;
        } else if (style == 2) {
            float r = 98 * s, cx = w / 2f, rcy = top + r;
            p.setStyle(Paint.Style.FILL);
            p.setColor(a(0x18));
            c.drawCircle(cx, rcy, r, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1f, 1.2f * s));
            p.setColor(a(0x66));
            c.drawCircle(cx, rcy, r, p);
            p.setColor(a(0x3D));
            c.drawCircle(cx, rcy, r * 0.64f, p);
            c.drawCircle(cx, rcy, r * 0.34f, p);
            p.setColor(accent);
            p.setStrokeWidth(Math.max(1.2f, 1.8f * s));
            c.drawLine(cx, rcy, cx + r * 0.6f, rcy - r * 0.55f, p);
            p.setStyle(Paint.Style.FILL);
            c.drawCircle(cx, rcy, Math.max(1.6f, 3 * s), p);
            top += artH * s + gapArt;
        }

        // 品牌
        p.setStyle(Paint.Style.FILL);
        p.setShader(null);
        p.setColor(0xF2FFFFFF);
        p.setTextSize(brandPx);
        p.setTypeface(style == 3 ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT_BOLD);
        p.setTextAlign(Paint.Align.CENTER);
        c.drawText("YUMI", w / 2f, top + brandPx, p);
        top += brandPx + gapSub;

        // 副标
        p.setColor(a(0x73));
        p.setTextSize(subPx);
        p.setTypeface(Typeface.DEFAULT);
        c.drawText("M U S I C · 车载横屏", w / 2f, top + subPx, p);
        top += subPx;

        if (style != 3) {
            top += gapBar;
            float barW = 220 * s, bx = (w - barW) / 2f;
            float barH = Math.max(1.4f, 2 * s);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0x1FFFFFFF);
            c.drawRoundRect(new RectF(bx, top, bx + barW, top + barH), barH / 2f, barH / 2f, p);
            p.setColor(accent);
            c.drawRoundRect(new RectF(bx, top, bx + barW * 0.78f, top + barH), barH / 2f, barH / 2f, p);
        } else {
            // 极简：下方扫光条
            float sw = 64 * s;
            float y = top + 22 * s;
            p.setColor(a(0xE6));
            c.drawRoundRect(new RectF(w / 2f - 110 * s, y, w / 2f - 110 * s + sw, y + Math.max(1.6f, 2 * s)),
                    Math.max(1f, s), Math.max(1f, s), p);
        }

        c.restore();

        drawPreviewBorder(c, w, h, dp, radius);
    }

    /** MAC 全屏启动图的小预览：浅色桌面 + 菜单栏 + 大 YUMI + 全宽声波。 */
    private void drawMacPreview(Canvas c, float w, float h, float dp) {
        float topH = Math.max(8 * dp, h * 0.10f);
        float side = w * 0.055f;
        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0xFFFDFDFE, 0xFFF0F4FA}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFECECF0);
        c.drawRect(0, 0, w, topH, p);
        p.setColor(0x22000000);
        c.drawRect(0, topH - 1f, w, topH, p);
        float dr = Math.max(1.8f, Math.min(3.2f, topH * 0.12f));
        float cy = topH / 2f;
        p.setColor(0xFFFF5F57); c.drawCircle(side, cy, dr, p);
        p.setColor(0xFFFEBC2E); c.drawCircle(side + dr * 2.7f, cy, dr, p);
        p.setColor(0xFF28C840); c.drawCircle(side + dr * 5.4f, cy, dr, p);
        p.setColor(0xFF1D1D1F);
        p.setTextAlign(Paint.Align.LEFT);
        p.setTextSize(Math.max(5.5f * dp, topH * 0.30f));
        p.setTypeface(Typeface.DEFAULT_BOLD);
        float base = cy - (p.ascent() + p.descent()) / 2f;
        c.drawText("YUMI MUSIC", side + dr * 8f, base, p);

        float brand = Math.max(18 * dp, Math.min(w * 0.12f, h * 0.24f));
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextSize(brand);
        p.setColor(0xFF1D1D1F);
        float bcy = topH + (h - topH) * 0.34f;
        c.drawText("YUMI", w / 2f, bcy - (p.ascent() + p.descent()) / 2f, p);
        p.setTextSize(Math.max(5 * dp, h * 0.055f));
        p.setColor(0xFF0A84FF);
        p.setTypeface(Typeface.DEFAULT);
        c.drawText("M U S I C", w / 2f, bcy + brand * 0.72f, p);

        float waveCy = topH + (h - topH) * 0.67f;
        float maxH = (h - topH) * 0.18f;
        int n = 18;
        float gap = w * 0.78f / (n + 1);
        float x0 = w * 0.11f + gap;
        p.setStyle(Paint.Style.FILL);
        for (int i = 0; i < n; i++) {
            float v = 0.5f + 0.5f * (float) Math.sin(i * 0.7f);
            float bh = dp * 1.2f + maxH * v;
            p.setColor(0xFF0A84FF);
            c.drawRoundRect(new RectF(x0 + gap * i, waveCy - bh / 2f,
                    x0 + gap * i + gap * 0.45f, waveCy + bh / 2f), gap * 0.2f, gap * 0.2f, p);
        }
        float barW = w * 0.30f, by = h - 7 * dp;
        p.setColor(0x140A84FF);
        c.drawRoundRect(new RectF((w - barW) / 2f, by, (w + barW) / 2f, by + 2 * dp), dp, dp, p);
        p.setColor(0xFF0A84FF);
        c.drawRoundRect(new RectF((w - barW) / 2f, by, (w - barW) / 2f + barW * 0.78f, by + 2 * dp), dp, dp, p);
    }

    /** iPhone 启动图缩略：黑底 + 白色 YUMI + 系统蓝 MUSIC + home bar。 */
    private void drawIphonePreview(Canvas c, float w, float h, float dp) {
        p.setStyle(Paint.Style.FILL);
        p.setShader(null);
        p.setColor(0xFF000000);
        c.drawRect(0, 0, w, h, p);
        p.setShader(new LinearGradient(0, h * 0.2f, 0, h * 0.8f,
                new int[]{0x00007AFF, 0x1F007AFF, 0x00007AFF}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, h * 0.2f, w, h * 0.8f, p);
        p.setShader(null);

        float s = h / 600f;
        p.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        p.setTextAlign(Paint.Align.LEFT);
        p.setTextSize(Math.max(7f, 18 * s));
        p.setColor(0xFFFFFFFF);
        c.drawText("9:41", 18 * s, 40 * s, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1f, 1.4f * s));
        p.setColor(0x66FFFFFF);
        c.drawRoundRect(new RectF(w - 68 * s, 22 * s, w - 22 * s, 40 * s),
                5 * s, 5 * s, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF);
        c.drawRoundRect(new RectF(w - 65 * s, 25 * s, w - 38 * s, 37 * s),
                3 * s, 3 * s, p);

        float brand = Math.max(18f, 76 * s);
        p.setTextSize(brand);
        p.setTextAlign(Paint.Align.CENTER);
        p.setColor(0xFFFFFFFF);
        c.drawText("YUMI", w / 2f, h * 0.46f, p);
        p.setTextSize(Math.max(6f, 15 * s));
        p.setColor(0xFF007AFF);
        c.drawText("M U S I C", w / 2f, h * 0.46f + 30 * s, p);

        p.setStyle(Paint.Style.FILL);
        p.setColor(0x22007AFF);
        c.drawRoundRect(new RectF(w * 0.33f, h - 62 * s, w * 0.67f, h - 58 * s),
                2 * s, 2 * s, p);
        p.setColor(0xFF007AFF);
        c.drawRoundRect(new RectF(w * 0.33f, h - 62 * s, w * 0.54f, h - 58 * s),
                2 * s, 2 * s, p);
        p.setColor(0x66FFFFFF);
        c.drawRoundRect(new RectF(w * 0.38f, h - 14 * s, w * 0.62f, h - 10 * s),
                2 * s, 2 * s, p);
    }

    private void drawPreviewBorder(Canvas c, float w, float h, float dp, float radius) {
        p.setStyle(Paint.Style.STROKE);
        p.setShader(null);
        p.setStrokeWidth(selected ? Math.max(2f, 1.6f * dp) : 1f);
        p.setColor(selected ? accent : 0x33FFFFFF);
        c.drawRoundRect(new RectF(0.5f, 0.5f, w - 0.5f, h - 0.5f), radius, radius, p);
    }
}
