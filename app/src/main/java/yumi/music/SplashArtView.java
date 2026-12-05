package yumi.music;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** 启动图自绘动画：声波柱 / 旋转唱片+进度弧（API17 兼容，无矢量图） */
public class SplashArtView extends View {

    public static final int MODE_WAVE = 1;
    public static final int MODE_DISC = 2;
    public static final int MODE_ORBIT = 3;
    public static final int MODE_RADIAL = 4;
    public static final int MODE_TAPE = 5;
    public static final int MODE_MAC = 7;
    public static final int MODE_IPHONE = 8;

    private int mode = MODE_WAVE;
    private Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float t = 0f;
    private ValueAnimator anim;

    private int accentCache = 0;

    private int accent() {
        if (accentCache == 0) {
            try {
                accentCache = new yumi.music.store.SkinStore(getContext()).getAccent();
            } catch (Throwable t) {
                accentCache = accent();
            }
        }
        return accentCache;
    }

    public SplashArtView(Context c) { super(c); }
    public SplashArtView(Context c, AttributeSet a) { super(c, a); }

    public void setMode(int m) { mode = m; invalidate(); }

    public void start() {
        if (anim != null) return;
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(2600);
        anim.setRepeatCount(ValueAnimator.INFINITE);
        anim.setInterpolator(new LinearInterpolator());
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(ValueAnimator a) {
                Object v = a.getAnimatedValue();
                t = v instanceof Float ? (Float) v : 0f;
                invalidate();
            }
        });
        anim.start();
    }

    public void stop() {
        if (anim != null) { anim.cancel(); anim = null; }
    }

    private int dpx(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        if (mode == MODE_WAVE) drawWave(c, w, h);
        else if (mode == MODE_DISC) drawDisc(c, w, h);
        else if (mode == MODE_ORBIT) drawOrbit(c, w, h);
        else if (mode == MODE_RADIAL) drawRadial(c, w, h);
        else if (mode == MODE_MAC) drawMac(c, w, h);
        else if (mode == MODE_IPHONE) drawIphone(c, w, h);
        else drawTape(c, w, h);
    }


    /** v394：MAC 启动图改整屏，浅色桌面铺满画布，品牌/声波/进度都画在里面。 */
    private void drawMac(Canvas c, int w, int h) {
        float topH = Math.max(dpx(44), Math.min(h * 0.085f, dpx(64)));
        float side = Math.max(dpx(18), w * 0.018f);

        // 全屏浅色底：顶部近白，底部偏蓝灰，比原来的 300dp 小窗口更像 macOS 桌面。
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0xFFFDFDFE, 0xFFF0F4FA}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);

        // 顶部菜单栏
        p.setColor(0xFFECECF0);
        c.drawRect(0, 0, w, topH, p);
        p.setColor(0x22000000);
        c.drawRect(0, topH - dpx(1), w, topH, p);

        // 红黄绿窗口按钮
        float dotR = Math.max(dpx(4.5f), Math.min(dpx(7), topH * 0.12f));
        float cy = topH / 2f;
        windowDot(c, side + dotR, cy, 0xFFFF5F57, dotR);
        windowDot(c, side + dotR * 2.7f, cy, 0xFFFEBC2E, dotR);
        windowDot(c, side + dotR * 4.4f, cy, 0xFF28C840, dotR);

        // 菜单栏标题
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextAlign(Paint.Align.LEFT);
        p.setTextSize(Math.max(dpx(13), Math.min(dpx(20), topH * 0.33f)));
        p.setColor(0xFF1D1D1F);
        float titleBaseline = cy - (p.ascent() + p.descent()) / 2f;
        c.drawText("YUMI MUSIC", side + dotR * 7.4f, titleBaseline, p);

        // 右侧状态
        p.setTypeface(Typeface.DEFAULT);
        p.setTextAlign(Paint.Align.RIGHT);
        p.setTextSize(Math.max(dpx(10), Math.min(dpx(14), topH * 0.24f)));
        p.setColor(0x991D1D1F);
        c.drawText("系统蓝 · 正在启动", w - side, titleBaseline, p);

        // 中央品牌：整屏视觉中心
        float bodyTop = topH;
        float bodyH = h - bodyTop;
        float brandSize = Math.max(dpx(38), Math.min(w * 0.10f, h * 0.22f));
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(brandSize);
        p.setColor(0xFF1D1D1F);
        float brandCy = bodyTop + bodyH * 0.34f;
        c.drawText("YUMI", w / 2f, brandCy - (p.ascent() + p.descent()) / 2f, p);

        // MUSIC 副标
        float subSize = Math.max(dpx(11), Math.min(w * 0.025f, h * 0.055f));
        p.setTextSize(subSize);
        p.setColor(0xFF0A84FF);
        c.drawText("M U S I C", w / 2f, brandCy + brandSize * 0.78f, p);

        // 全宽声波
        float waveCy = bodyTop + bodyH * 0.68f;
        float maxH = bodyH * 0.18f;
        int n = 40;
        float gap = w * 0.78f / (n + 1);
        float startX = w * 0.11f + gap;
        p.setStyle(Paint.Style.FILL);
        for (int i = 0; i < n; i++) {
            float v = 0.5f + 0.5f * (float) Math.sin((t * 2f + i * 0.13f) * 3.1416f);
            float bh = dpx(4) + maxH * v;
            float x = startX + gap * i;
            p.setColor(0xFF0A84FF);
            c.drawRoundRect(new RectF(x, waveCy - bh / 2f, x + gap * 0.44f, waveCy + bh / 2f),
                    gap * 0.22f, gap * 0.22f, p);
        }

        // 底部提示与进度
        float bottom = h - Math.max(dpx(18), h * 0.03f);
        float tipSize = Math.max(dpx(10), Math.min(dpx(14), h * 0.025f));
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(tipSize);
        p.setTypeface(Typeface.DEFAULT);
        p.setColor(0x991D1D1F);
        c.drawText("正在准备音源…", w / 2f, bottom - dpx(14), p);

        float barW = w * 0.30f;
        float barH = dpx(3);
        float bx = (w - barW) / 2f;
        float by = bottom - dpx(4);
        p.setColor(0x140A84FF);
        c.drawRoundRect(new RectF(bx, by, bx + barW, by + barH), barH / 2f, barH / 2f, p);
        p.setColor(0xFF0A84FF);
        float pw = barW * (0.15f + 0.8f * t);
        c.drawRoundRect(new RectF(bx, by, bx + pw, by + barH), barH / 2f, barH / 2f, p);
    }

    /** v395：iPhone 锁屏式整屏启动图：纯黑底 + 9:41 + 白色 YUMI + 系统蓝 MUSIC + home bar。 */
    private void drawIphone(Canvas c, int w, int h) {
        p.setStyle(Paint.Style.FILL);
        p.setShader(null);
        p.setColor(0xFF000000);
        c.drawRect(0, 0, w, h, p);

        // 中央极淡的系统蓝呼吸光，让纯黑不呆板；不抢文字。
        p.setShader(new LinearGradient(0, h * 0.22f, 0, h * 0.78f,
                new int[]{0x00007AFF, 0x22007AFF, 0x00007AFF}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, h * 0.22f, w, h * 0.78f, p);
        p.setShader(null);

        float side = Math.max(dpx(18), w * 0.04f);
        float top = Math.max(dpx(22), h * 0.028f);
        // 顶部状态栏：实际系统时间 + 信号/Wi-Fi/电池（v402：不再写死 9:41）
        p.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        p.setTextAlign(Paint.Align.LEFT);
        p.setTextSize(Math.max(dpx(12), Math.min(dpx(24), h * 0.032f)));
        p.setColor(0xFFFFFFFF);
        String clockText;
        try {
            clockText = android.text.format.DateFormat.getTimeFormat(getContext())
                    .format(new java.util.Date());
        } catch (Throwable t) {
            clockText = "9:41";
        }
        c.drawText(clockText, side, top + p.getTextSize() * 0.85f, p);
        float right = w - side;
        float by = top;
        // 电池：外框 + 内部填充 + 右侧电池帽；v405 把填充右侧再留宽一点，电量块更明显。
        float bw = dpx(21), bh = dpx(10);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dpx(1.0f));
        p.setColor(0xFFFFFFFF);
        c.drawRoundRect(new RectF(right - bw, by, right, by + bh), dpx(3), dpx(3), p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF);
        c.drawRoundRect(new RectF(right - bw + dpx(3.0f), by + dpx(3f),
                right - dpx(4.8f), by + bh - dpx(3f)), dpx(1.5f), dpx(1.5f), p);
        // 电池帽
        c.drawRoundRect(new RectF(right + dpx(1f), by + dpx(3.2f),
                right + dpx(2.4f), by + bh - dpx(3.2f)), dpx(0.8f), dpx(0.8f), p);
        // Wi-Fi 三段弧 + 底部中心点：外框高度压到 10dp，和信号柱/电池同高。
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dpx(1.4f));
        p.setColor(0xFFFFFFFF);
        float wcx = right - bw - dpx(21.4f), wcy = by + dpx(4.6f);
        for (int i = 0; i < 3; i++) {
            float rx = dpx(3.0f) + i * dpx(2.2f);
            float ry = dpx(1.7f) + i * dpx(1.2f);
            c.drawArc(new RectF(wcx - rx, wcy - ry, wcx + rx, wcy + ry), 205f, 130f, false, p);
        }
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(wcx, by + dpx(9.1f), dpx(1.0f), p);
        // 信号柱：v405 柱宽 3.2dp、间距 4.2dp、第一根起高 4.6dp，四根都读成“柱子”而不是点。
        float sx = wcx - dpx(41f);
        for (int i = 0; i < 4; i++) {
            float hh = dpx(4.6f) + i * dpx(1.8f);
            c.drawRoundRect(new RectF(sx + i * dpx(4.2f), by + bh - hh,
                    sx + i * dpx(4.2f) + dpx(3.2f), by + bh),
                    dpx(0.7f), dpx(0.7f), p);
        }

        // 品牌：整屏视觉中心
        float brandCy = h * 0.45f;
        float brandSize = Math.max(dpx(40), Math.min(w * 0.14f, h * 0.22f));
        p.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(brandSize);
        p.setColor(0xFFFFFFFF);
        c.drawText("YUMI", w / 2f, brandCy - (p.ascent() + p.descent()) / 2f, p);

        p.setTextSize(Math.max(dpx(11), Math.min(w * 0.026f, h * 0.055f)));
        p.setColor(0xFF007AFF);
        c.drawText("M U S I C", w / 2f, brandCy + brandSize * 0.82f, p);

        // 底部：进度线 + 提示 + home indicator
        float bottom = h - Math.max(dpx(28), h * 0.05f);
        float barW = w * 0.34f;
        float barH = dpx(3);
        float bx = (w - barW) / 2f;
        float by2 = bottom - dpx(34);
        p.setColor(0x22007AFF);
        c.drawRoundRect(new RectF(bx, by2, bx + barW, by2 + barH), barH / 2f, barH / 2f, p);
        p.setColor(0xFF007AFF);
        float pw = barW * (0.12f + 0.78f * t);
        c.drawRoundRect(new RectF(bx, by2, bx + pw, by2 + barH), barH / 2f, barH / 2f, p);

        p.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL));
        p.setTextSize(Math.max(dpx(11), Math.min(dpx(15), h * 0.025f)));
        p.setColor(0x66FFFFFF);
        c.drawText("正在启动", w / 2f, by2 + dpx(22), p);

        float hbW = Math.min(w * 0.30f, dpx(150));
        p.setColor(0xCCFFFFFF);
        c.drawRoundRect(new RectF((w - hbW) / 2f, h - dpx(12),
                (w + hbW) / 2f, h - dpx(8)), dpx(2), dpx(2), p);
    }

    private void windowDot(Canvas c, float x, float y, int color, float radius) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        c.drawCircle(x, y, radius, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dpx(0.6f));
        p.setColor(0x33000000);
        c.drawCircle(x, y, radius, p);
        p.setStyle(Paint.Style.FILL);
    }

    private void drawWave(Canvas c, int w, int h) {
        int n = 26;
        float gap = w / (float) n;
        float barW = gap * 0.44f;
        p.setStyle(Paint.Style.FILL);
        for (int i = 0; i < n; i++) {
            float phase = i * 0.19f;
            float v = 0.5f + 0.5f * (float) Math.sin((t * 2f + phase) * 3.1416f);
            float mid = (n - 1) / 2f;
            float dist = mid == 0 ? 0 : Math.abs(i - mid) / mid;
            float amp = 1f - 0.62f * dist;
            float bh = h * (0.14f + 0.86f * v * amp);
            float x = i * gap + (gap - barW) / 2f;
            int alpha = (int) (95 + 145 * v);
            p.setColor((alpha << 24) | 0x2FC6C6);
            float top = (h - bh) / 2f;
            c.drawRect(x, top, x + barW, top + bh, p);
        }
    }

    private void drawDisc(Canvas c, int w, int h) {
        int ac = accent();
        float cx = w / 2f, cy = h / 2f;
        float r = Math.min(w, h) / 2f * 0.94f;
        RectF oval = new RectF(cx - r, cy - r, cx + r, cy + r);

        // 黑胶本体：实心盘面 + 细外沿，不再只画同心圆被误认成「呼吸环」。
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF14181D);
        c.drawCircle(cx, cy, r, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dpx(2));
        p.setColor((ac & 0xFFFFFF) | 0x66000000);
        c.drawCircle(cx, cy, r - dpx(1.5f), p);

        // 唱片纹槽：从内到外逐圈减弱，用极细线表现黑胶质感。
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dpx(1));
        for (int i = 0; i < 9; i++) {
            float rr = r * (0.50f + i * 0.048f);
            p.setColor(0x18FFFFFF);
            c.drawCircle(cx, cy, rr, p);
        }

        // 转动的高光弧，让「黑胶在转」一眼可见。
        p.setStrokeWidth(dpx(2));
        p.setColor((ac & 0xFFFFFF) | 0x55000000);
        float angle = (float) Math.toRadians(t * 360f - 90f);
        c.drawArc(oval, -90f + t * 360f, 42f, false, p);

        // 中央纸标 + 音符，替代原来看不出是唱片的细圆环。
        float label = r * 0.30f;
        p.setStyle(Paint.Style.FILL);
        p.setColor(ac);
        c.drawCircle(cx, cy, label, p);
        p.setColor(0x33000000);
        c.drawCircle(cx, cy, label * 0.78f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dpx(2));
        p.setColor(0xCCFFFFFF);
        float nr = label * 0.46f;
        c.drawCircle(cx - nr * 0.38f, cy + nr * 0.34f, nr * 0.27f, p);
        c.drawCircle(cx + nr * 0.38f, cy + nr * 0.34f, nr * 0.27f, p);
        c.drawLine(cx - nr * 0.38f, cy + nr * 0.34f,
                cx - nr * 0.38f, cy - nr * 0.58f, p);
        c.drawLine(cx - nr * 0.38f, cy - nr * 0.58f,
                cx + nr * 0.52f, cy - nr * 0.72f, p);

        // 中心轴孔与针尖高光
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF0B0E11);
        c.drawCircle(cx, cy, dpx(3.5f), p);
        p.setColor(0xAAFFFFFF);
        float sx = cx + (r * 0.82f) * (float) Math.cos(angle);
        float sy = cy + (r * 0.82f) * (float) Math.sin(angle);
        c.drawCircle(sx, sy, dpx(2), p);
    }

    private void drawOrbit(Canvas c, int w, int h) {
        int ac = accent();
        float cx = w / 2f, cy = h / 2f;
        float r = Math.min(w, h) / 2f;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dpx(1));
        for (int i = 0; i < 3; i++) {
            float rr = r * (0.52f + i * 0.19f);
            p.setColor((ac & 0xFFFFFF) | (i == 2 ? 0x66 : 0x22) << 24);
            c.drawCircle(cx, cy, rr, p);
        }
        // 中心唱片
        p.setStyle(Paint.Style.FILL);
        p.setColor((ac & 0xFFFFFF) | 0x33000000);
        c.drawCircle(cx, cy, r * 0.22f, p);
        p.setColor(ac);
        float ang = (float) Math.toRadians(t * 360f - 90f);
        float rr = r * 0.90f;
        c.drawCircle(cx + rr * (float) Math.cos(ang), cy + rr * (float) Math.sin(ang),
                dpx(4), p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dpx(2));
        p.setColor(ac);
        c.drawCircle(cx, cy, r * 0.30f, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor((ac & 0xFFFFFF) | 0x99000000);
        c.drawCircle(cx, cy, r * 0.10f, p);
    }

    private void drawRadial(Canvas c, int w, int h) {
        int ac = accent();
        float cx = w / 2f, cy = h / 2f;
        float r = Math.min(w, h) / 2f;
        p.setStyle(Paint.Style.FILL);
        int n = 48;
        for (int i = 0; i < n; i++) {
            float ang = (float) (i * Math.PI * 2 / n);
            float pulse = 0.5f + 0.5f * (float) Math.sin(t * 2f * Math.PI + i * 0.55f);
            float inner = r * 0.44f;
            float outer = r * (0.60f + 0.28f * pulse);
            float x1 = cx + inner * (float) Math.cos(ang);
            float y1 = cy + inner * (float) Math.sin(ang);
            float x2 = cx + outer * (float) Math.cos(ang);
            float y2 = cy + outer * (float) Math.sin(ang);
            p.setColor((ac & 0xFFFFFF) | ((80 + (int) (110 * pulse)) << 24));
            c.drawLine(x1, y1, x2, y2, p);
        }
        p.setColor((ac & 0xFFFFFF) | 0x22000000);
        c.drawCircle(cx, cy, r * 0.34f, p);
        p.setColor(ac);
        c.drawCircle(cx, cy, r * 0.055f, p);
    }

    private void drawTape(Canvas c, int w, int h) {
        int ac = accent();
        float pad = Math.min(w, h) * 0.10f;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFE8E2D2);
        c.drawRoundRect(new RectF(pad, pad * 1.2f, w - pad, h - pad * 1.2f),
                dpx(10), dpx(10), p);
        p.setColor(0xFF1C2024);
        c.drawRoundRect(new RectF(pad * 1.8f, pad * 2.0f, w - pad * 1.8f, h - pad * 2.0f),
                dpx(5), dpx(5), p);
        // two reels
        float cy = h * 0.48f;
        float r = Math.min(w, h) * 0.16f;
        float left = w * 0.33f, right = w * 0.67f;
        for (int s = 0; s < 2; s++) {
            float cx = s == 0 ? left : right;
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFD8D0BE);
            c.drawCircle(cx, cy, r, p);
            p.setColor(0xFF232A2E);
            c.drawCircle(cx, cy, r * 0.55f, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dpx(1));
            p.setColor(0xFF9E9686);
            for (int k = 0; k < 6; k++) {
                float a = (float) (k * Math.PI / 3 + t * 2f * Math.PI * (s == 0 ? 1 : -1));
                c.drawLine(cx, cy, cx + r * 0.45f * (float) Math.cos(a),
                        cy + r * 0.45f * (float) Math.sin(a), p);
            }
        }
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dpx(2));
        p.setColor(0xFF7A7568);
        c.drawLine(left, cy, right, cy, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(ac);
        c.drawRoundRect(new RectF(w * 0.36f, h * 0.78f, w * 0.64f, h * 0.85f),
                dpx(3), dpx(3), p);
    }
}
