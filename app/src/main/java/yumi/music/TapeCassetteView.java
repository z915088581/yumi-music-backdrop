package yumi.music;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;

import java.util.Locale;
import android.view.MotionEvent;
import android.view.View;

/**
 * 横屏大播放页第 7 套：整页磁带本体。
 *
 * 页面按 1920×720 设计坐标绘制，再按 View 实际尺寸缩放；左右两个卷盘共用
 * 同一个角度，播放时同向旋转。所有按钮都是本 View 自己绘制的图标键，
 * 不依赖布局里的文字按钮。
 */
public class TapeCassetteView extends View {

    public interface Host {
        String title();
        String artist();
        String lyricCurrent();
        String lyricNext1();
        String lyricNext2();
        Bitmap cover();
        int positionMs();
        int durationMs();
        boolean playing();
        boolean favorite();
        int mode();
        int accent();
        void onBack();
        void onPrev();
        void onPlayPause();
        void onNext();
        void onFavorite();
        void onMode();
        void onQueue();
        void onSeek(int ms);
    }

    private static final float DESIGN_W = 1920f;
    private static final float DESIGN_H = 720f;
    private static final int CREAM = 0xFFF3E7D4;
    private static final int CREAM_DIM = 0xFFCBB9A2;
    private static final int INK = 0xFF2C2925;
    private static final int SHELL_TOP = 0xFFF7F2E7;
    private static final int SHELL_BOTTOM = 0xFFD1C7B8;

    private Host host;
    private float reelAngle = 0f;
    private long lastFrame = 0L;
    private float drawScale = 1f, drawOffsetX = 0f, drawOffsetY = 0f;
    /** 高屏（4:3 / 16:10 / 16:9）使用的动态纵向布局，避免 16:9 设计稿上下留大黑边。 */
    private boolean tallLayout = false;
    private float designH = DESIGN_H;
    private float reelCy = 342f, reelR = 182f;
    private float reelCx1 = 430f, reelCx2 = 1490f;
    private float labelCenterY = 307f, labelScale = 1f;
    private float progressY = 542f;
    private float tallPanelTop = 0f, tallPanelBottom = 0f;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint iconPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF tmp = new RectF();
    private final RectF shellRect = new RectF(0, 0, DESIGN_W, DESIGN_H);
    private final RectF shellInnerRect = new RectF(10, 10, DESIGN_W - 10, DESIGN_H - 10);
    private final RectF coverRect = new RectF(1052, 164, 1202, 314);
    private final RectF reelArcRect = new RectF();
    private final RectF keyWellRect = new RectF(160, 568, 1760, 700);
    private final RectF keyWellInnerRect = new RectF(166, 574, 1754, 694);
    private LinearGradient shellGradient;
    private final LinearGradient[] keyGradients = new LinearGradient[6];
    private boolean drawFailed = false;

    private final RectF backRect = new RectF(28, 24, 98, 66);
    private final RectF seekRect = new RectF(104, 512, 1816, 568);
    private final RectF[] keyRects = new RectF[6];

    private Bitmap iconPrev, iconPlay, iconNext, iconFav, iconMode, iconQueue;
    private int iconPlaying = -1, iconModeValue = -1, iconFavValue = -1, iconAccent = 0;

    private boolean draggingSeek = false;
    private int pressIndex = -1;

    public TapeCassetteView(Context context) {
        super(context);
        setClickable(true);
        setFocusable(true);
        // 自绘页改用软件层：绕开部分 ROM 的硬件加速 RenderThread 原生崩溃，
        // 页面本身以静态磁带为主，只有两个卷盘在转，软件绘制的开销可接受。
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        stroke.setStyle(Paint.Style.STROKE);
        text.setStyle(Paint.Style.FILL);
        float keyW = 238f, gap = 12f, start = 216f, y = 595f, h = 78f;
        for (int i = 0; i < 6; i++) {
            keyRects[i] = new RectF(start + i * (keyW + gap), y,
                    start + i * (keyW + gap) + keyW, y + h);
        }
    }

    public void setHost(Host h) {
        host = h;
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w <= 0 || h <= 0) return;
        float aspect = w / (float) h;
        if (aspect < 2.15f) {
            tallLayout = true;
            drawScale = w / DESIGN_W;
            designH = h / drawScale;
            drawOffsetX = 0f;
            drawOffsetY = 0f;
            layoutTall();
        } else {
            tallLayout = false;
            designH = DESIGN_H;
            drawScale = Math.min(w / DESIGN_W, h / DESIGN_H);
            drawOffsetX = (w - DESIGN_W * drawScale) / 2f;
            drawOffsetY = (h - DESIGN_H * drawScale) / 2f;
            layoutWide();
        }
        shellGradient = null;
        for (int i = 0; i < 6; i++) keyGradients[i] = null;
    }

    /** 原 16:9 设计稿坐标。 */
    private void layoutWide() {
        reelCy = 342f;
        reelR = 182f;
        reelCx1 = 430f;
        reelCx2 = 1490f;
        labelCenterY = 307f;
        labelScale = 1f;
        tallPanelTop = tallPanelBottom = 0f;
        progressY = 542f;
        keyWellRect.set(160, 568, 1760, 700);
        keyWellInnerRect.set(166, 574, 1754, 694);
        keyRects[0].set(216, 595, 454, 673);
        for (int i = 1; i < 6; i++) {
            keyRects[i].set(keyRects[i - 1].left + 250, 595,
                    keyRects[i - 1].right + 250, 673);
        }
        seekRect.set(104, 512, 1816, 568);
    }

    /** 高屏：壳体铺满整屏，卷轴/显示区/传输键按高度重新分布，不拉伸图形。 */
    private void layoutTall() {
        float topBand = 74f;
        // 高屏不是把 16:9 画面放大，而是重新排一张“卡座面板”：
        // 卷轴更大、中央磁带窗放大，卷轴下方补一条 VU/状态面板，填掉原来的空白。
        reelCy = Math.max(topBand + 140f, designH * 0.30f);
        reelR = Math.min(286f, Math.max(190f, designH * 0.195f));
        reelCx1 = 320f;
        reelCx2 = 1600f;
        labelCenterY = designH * 0.285f;
        labelScale = Math.min(1.30f, 1f + designH * 0.0002f);
        float keyH = Math.min(88f, Math.max(72f, designH * 0.08f));
        float keyTop = designH - 72f - 24f - keyH;
        float keyWellTop = keyTop - 24f;
        float keyWellBottom = keyTop + keyH + 12f;
        keyWellRect.set(160, keyWellTop, 1760, keyWellBottom);
        keyWellInnerRect.set(166, keyWellTop + 6, 1754, keyWellBottom - 6);
        float keyW = 238f, gap = 12f, start = 216f;
        for (int i = 0; i < 6; i++) {
            keyRects[i].set(start + i * (keyW + gap), keyTop,
                    start + i * (keyW + gap) + keyW, keyTop + keyH);
        }
        progressY = keyWellTop - 30f;
        seekRect.set(104, progressY - 10f, 1816, progressY + 26f);
        // 卷轴/磁带窗下方的 VU 面板，避免 4:3 下半屏一大片空壳。
        // 面板必须落在卷轴下沿之外，否则 VU 窗会压住卷盘。
        float reelBottom = reelCy + reelR;
        float labelBottom = labelCenterY + (322f * labelScale) / 2f;
        tallPanelTop = Math.max(reelBottom, labelBottom) + 26f;
        tallPanelBottom = progressY - 42f;
        if (tallPanelBottom - tallPanelTop < 110f) {
            tallPanelBottom = tallPanelTop; // 太矮的画不画，避免挤在一起
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (getWidth() <= 0 || getHeight() <= 0) return;
        if (drawFailed) {
            canvas.drawColor(0xFF090807);
            return;
        }
        try {
            drawFrame(canvas);
        } catch (Throwable t) {
            // 自绘页任何一帧异常都不能把整个 App 带走；落日志后只显示黑底，
            // 下次启动会把日志同步到云端，方便定位具体绘制调用。
            drawFailed = true;
            try { YLog.log("TapeCassetteView draw " + t); } catch (Throwable ig) { }
            try { CrashLog.save(getContext(), t, "tape-draw"); } catch (Throwable ig) { }
            try { canvas.drawColor(0xFF090807); } catch (Throwable ig) { }
        }
    }

    private void drawFrame(Canvas canvas) {
        // 宽屏（>= 2.15:1）保持 16:9 等比居中；4:3 / 16:10 / 16:9 高屏走
        // layoutTall() 的满屏布局，壳体铺满上下，不再留两条大黑边。
        if (drawScale <= 0f) drawScale = 1f;

        long now = SystemClock.uptimeMillis();
        if (lastFrame == 0L) lastFrame = now;
        float dt = Math.min(0.06f, (now - lastFrame) / 1000f);
        lastFrame = now;
        if (host != null && host.playing()) {
            // 两个卷盘共用这一个角度，所以永远同向；速度约 48°/秒。
            reelAngle = (reelAngle + dt * 48f) % 360f;
        }

        canvas.drawColor(0xFF090807);
        canvas.save();
        canvas.translate(drawOffsetX, drawOffsetY);
        canvas.scale(drawScale, drawScale);

        drawShell(canvas);
        drawReels(canvas);
        drawLabel(canvas);
        drawTallDeckPanel(canvas);
        drawProgress(canvas);
        drawKeys(canvas);
        drawHeader(canvas);

        canvas.restore();

        if (isShown()) {
            postInvalidateDelayed(host != null && host.playing() ? 33 : 120);
        }
    }

    private void drawShell(Canvas c) {
        // 外壳主体：奶油白实体磁带，不是卡座面板。
        shellRect.set(0, 0, DESIGN_W, designH);
        shellInnerRect.set(10, 10, DESIGN_W - 10, designH - 10);
        if (shellGradient == null) {
            shellGradient = new LinearGradient(0, 0, 0, designH,
                    SHELL_TOP, SHELL_BOTTOM, Shader.TileMode.CLAMP);
        }
        fill.setShader(shellGradient);
        c.drawRoundRect(shellRect, 22, 22, fill);
        fill.setShader(null);

        // 上下注塑边
        float bottomBand = designH - 72f;
        fill.setColor(0xFFEDE6D9);
        c.drawRect(0, 0, DESIGN_W, 74, fill);
        fill.setColor(0xFFBEB4A5);
        c.drawRect(0, bottomBand, DESIGN_W, designH, fill);
        stroke.setColor(0x551E1A16);
        stroke.setStrokeWidth(1.5f);
        c.drawLine(0, 74, DESIGN_W, 74, stroke);
        c.drawLine(0, bottomBand, DESIGN_W, bottomBand, stroke);
        stroke.setColor(0x88FFFFFF);
        stroke.setStrokeWidth(1f);
        c.drawLine(24, 84, 1896, 84, stroke);

        // 外壳内圈高光
        stroke.setColor(0x44FFFFFF);
        stroke.setStrokeWidth(2f);
        c.drawRoundRect(shellInnerRect, 18, 18, stroke);

        // 螺丝
        drawScrew(c, 70, 96, 6);
        drawScrew(c, 1850, 96, 6);
        drawScrew(c, 70, designH - 30, 6);
        drawScrew(c, 1850, designH - 30, 6);
    }

    private void drawScrew(Canvas c, float x, float y, float r) {
        fill.setColor(0xFF4D463D);
        c.drawCircle(x, y, r, fill);
        stroke.setColor(0x55FFFFFF);
        stroke.setStrokeWidth(1f);
        c.drawCircle(x, y, r, stroke);
        stroke.setColor(0x44FFFFFF);
        c.drawCircle(x, y, r * 0.65f, stroke);
        stroke.setColor(0xAAEAE0D0);
        c.drawLine(x - r * 0.42f, y, x + r * 0.42f, y, stroke);
        c.drawLine(x, y - r * 0.42f, x, y + r * 0.42f, stroke);
    }

    private void drawReels(Canvas c) {
        drawOneReel(c, reelCx1, reelCy, reelR, reelAngle);
        drawOneReel(c, reelCx2, reelCy, reelR, reelAngle);
    }

    private void drawOneReel(Canvas c, float cx, float cy, float r, float angle) {
        fill.setColor(0xFF1A1714);
        c.drawCircle(cx, cy, r, fill);

        // 窗口内圈
        stroke.setColor(0x66F7E6D0);
        stroke.setStrokeWidth(2f);
        c.drawCircle(cx, cy, r - 5, stroke);
        stroke.setColor(0x33120E0B);
        c.drawCircle(cx, cy, r - 14, stroke);

        // 磁带卷，旋转的部分
        c.save();
        c.rotate(angle, cx, cy);
        fill.setColor(0xFF4A3021);
        c.drawCircle(cx, cy, r - 34, fill);
        for (int i = 0; i < 7; i++) {
            float rr = r - 42 - i * 9;
            if (rr < 58) break;
            stroke.setColor(i % 2 == 0 ? 0xFF6B4630 : 0xFF35241A);
            stroke.setStrokeWidth(i % 2 == 0 ? 2f : 1f);
            c.drawCircle(cx, cy, rr, stroke);
        }
        // 旋转标记：不规则的细弧和三个缺口，两个卷盘同角度。
        stroke.setColor(0x99C69363);
        stroke.setStrokeWidth(2f);
        reelArcRect.set(cx - (r - 40), cy - (r - 40),
                cx + (r - 40), cy + (r - 40));
        for (int i = 0; i < 8; i++) {
            float a = i * 45f;
            c.drawArc(reelArcRect, a, 18f, false, stroke);
        }
        fill.setColor(0xFF2A1D15);
        for (int i = 0; i < 3; i++) {
            float a = (float) Math.toRadians(i * 120f + 8f);
            c.drawCircle(cx + (r - 47) * (float) Math.cos(a),
                    cy + (r - 47) * (float) Math.sin(a), 5f, fill);
        }
        c.restore();

        // 轴心
        fill.setColor(0xFF3A3028);
        c.drawCircle(cx, cy, 56, fill);
        stroke.setColor(0xFFE5D5BC);
        stroke.setStrokeWidth(2f);
        c.drawCircle(cx, cy, 56, stroke);
        fill.setColor(0xFF181411);
        c.drawCircle(cx, cy, 22, fill);
        stroke.setColor(0xFFCBB79D);
        c.drawCircle(cx, cy, 22, stroke);

        c.save();
        c.rotate(angle, cx, cy);
        stroke.setColor(0xFFD9C6AB);
        stroke.setStrokeWidth(2f);
        for (int i = 0; i < 4; i++) {
            float a = (float) Math.toRadians(i * 90f);
            c.drawLine(cx + 26 * (float) Math.cos(a), cy + 26 * (float) Math.sin(a),
                    cx + 52 * (float) Math.cos(a), cy + 52 * (float) Math.sin(a), stroke);
        }
        c.restore();
    }

    private void drawLabel(Canvas c) {
        c.save();
        c.translate(960f, labelCenterY);
        c.scale(labelScale, labelScale);
        c.translate(-960f, -307f);
        // 中央黑色标签
        shadow(c, new RectF(694, 150, 1226, 476), 14, 0x66000000, 7);
        fill.setColor(0xFF191818);
        c.drawRoundRect(new RectF(700, 146, 1220, 468), 13, 13, fill);
        stroke.setColor(0x664D4338);
        stroke.setStrokeWidth(1.5f);
        c.drawRoundRect(new RectF(700, 146, 1220, 468), 13, 13, stroke);
        stroke.setColor(0x33FFFFFF);
        c.drawRoundRect(new RectF(706, 152, 1214, 462), 11, 11, stroke);

        drawCover(c);

        // 标签文字
        drawText(c, "YUMI  /  SIDE A  /  03", 718, 168, 8, 0xFFE1955D, true, 330);
        drawText(c, ellipsize(safe(host == null ? "YUMI MUSIC" : host.title()), 19, 330),
                718, 196, 19, 0xFFFAF3E5, true, 330, Typeface.SERIF);
        drawText(c, ellipsize(safe(host == null ? "" : host.artist()), 10, 330),
                718, 217, 10, 0xFFC6B4A0, false, 330);
        stroke.setColor(0x44D9C2A8);
        stroke.setStrokeWidth(1f);
        c.drawLine(718, 228, 1040, 228, stroke);
        drawText(c, "LYRICS  /  A-SIDE", 718, 239, 7, 0xFFE1955D, true, 330);

        String cur = safe(host == null ? "纯音乐，暂无歌词" : host.lyricCurrent());
        if (cur.length() == 0) cur = "纯音乐，暂无歌词";
        String[] two = wrapTwoLines(cur, 26, 330);
        drawText(c, two[0], 718, 276, 26, 0xFFFBF5E8, true, 330);
        if (two[1].length() > 0) {
            drawText(c, two[1], 718, 308, 26, 0xFFFBF5E8, true, 330);
        }
        String n1 = safe(host == null ? "" : host.lyricNext1());
        String n2 = safe(host == null ? "" : host.lyricNext2());
        if (n1.length() > 0) drawText(c, ellipsize(n1, 14, 330), 718, 338, 14, 0xFFD8C4AE, false, 330);
        if (n2.length() > 0) drawText(c, ellipsize(n2, 13, 330), 718, 358, 13, 0xFFAD9985, false, 330);
        drawText(c, "A / 03   ·   320 kbps   ·   无损", 718, 438, 8, 0xFFBBA38B, true, 330);
        c.restore();
    }

    private void drawCover(Canvas c) {
        RectF r = coverRect;
        Bitmap bmp = host == null ? null : host.cover();
        if (bmp != null && !bmp.isRecycled()) {
            // API 17 的硬件加速对 clipPath 支持不完整，部分车机会直接抛异常/掉帧；
            // 封面是方形，用 clipRect 即可，不触发 clipPath。
            c.save();
            c.clipRect(r);
            c.drawBitmap(bmp, null, r, iconPaint);
            c.restore();
        } else {
            fill.setColor(0xFF3A2D24);
            c.drawRoundRect(r, 7, 7, fill);
            drawTextCentered(c, "封面", r.centerX(), r.centerY() + 4, 11, 0xFFB99D84);
        }
        stroke.setColor(0x77EEDCC2);
        stroke.setStrokeWidth(1.5f);
        c.drawRoundRect(r, 7, 7, stroke);
    }

    /** 高屏专用：卷轴和磁带窗下方的 VU/状态面板，填掉下半屏空白。 */
    private void drawTallDeckPanel(Canvas c) {
        if (!tallLayout || tallPanelBottom - tallPanelTop < 110f) return;
        RectF panel = new RectF(160, tallPanelTop, 1760, tallPanelBottom);
        shadow(c, panel, 14, 0x33000000, 7);
        fill.setColor(0xFFE8DFCD);
        c.drawRoundRect(panel, 13, 13, fill);
        stroke.setColor(0xFFB9AA91);
        stroke.setStrokeWidth(1.2f);
        c.drawRoundRect(panel, 13, 13, stroke);
        stroke.setColor(0x55FFFFFF);
        stroke.setStrokeWidth(1f);
        c.drawRoundRect(new RectF(panel.left + 6, panel.top + 6,
                panel.right - 6, panel.bottom - 6), 10, 10, stroke);

        float h = panel.height();
        float vuW = 390;
        float vuH = Math.min(190, Math.max(104, h * 0.54f));
        float vuY = panel.centerY() - vuH / 2f + 6;
        drawVu(c, 190, vuY, vuW, vuH, false);
        drawVu(c, 1330, vuY, vuW, vuH, true);

        float cx = 960;
        drawTextCentered(c, "TYPE II", cx, panel.top + Math.max(40, h * 0.24f), 19,
                0xFF1C1916);
        drawTextCentered(c, "HIGH BIAS  ·  90 MIN", cx, panel.top + Math.max(68, h * 0.39f), 9,
                0xFF6B5F50);
        drawTextCentered(c, "DOLBY NR ON", cx, panel.top + Math.max(92, h * 0.54f), 9,
                0xFF6B5F50);

        RectF counter = new RectF(cx - 54, panel.top + Math.max(112, h * 0.69f),
                cx + 54, panel.top + Math.max(150, h * 0.87f));
        fill.setColor(0xFF1C1916);
        c.drawRoundRect(counter, 5, 5, fill);
        stroke.setColor(0x55FFFFFF);
        stroke.setStrokeWidth(1f);
        c.drawRoundRect(counter, 5, 5, stroke);
        drawTextCentered(c, "0042", cx, counter.centerY() + 5, 12, 0xFFE8DFCD);

        // 左下 / 右下角的小铭牌，避免面板像一块纯色补丁
        drawText(c, "YUMI  /  YM-332", 190, panel.bottom - 14, 8, 0xFF8C7D68, true, 260);
        drawTextRight(c, "ANALOG MASTER", 1730, panel.bottom - 14, 8, 0xFF8C7D68, true);
    }

    private void drawVu(Canvas c, float x, float y, float w, float h, boolean right) {
        fill.setColor(0xFF1D1B18);
        c.drawRoundRect(new RectF(x, y, x + w, y + h), 9, 9, fill);
        stroke.setColor(0xFF6B5F50);
        stroke.setStrokeWidth(1f);
        c.drawRoundRect(new RectF(x, y, x + w, y + h), 9, 9, stroke);

        float pad = 16;
        int bars = 12;
        float usable = w - pad * 2;
        float gap = 4;
        float bw = (usable - gap * (bars - 1)) / bars;
        float maxH = h - 30;
        long t = SystemClock.uptimeMillis();
        float phase = (t % 1200L) / 1200f;
        boolean playing = host != null && host.playing();
        for (int i = 0; i < bars; i++) {
            float level;
            if (playing) {
                level = 0.28f + 0.62f * Math.abs((float) Math.sin(phase * 6.283f
                        + i * 0.48f + (right ? 1.2f : 0f)));
            } else {
                level = 0.12f + (i % 3) * 0.03f;
            }
            float bh = Math.max(4f, maxH * level);
            float left = x + pad + i * (bw + gap);
            fill.setColor(i >= bars - 3 ? 0xFFDE843E : 0xFFC6935E);
            c.drawRect(left, y + h - 15 - bh, left + bw, y + h - 15, fill);
        }
        stroke.setColor(0x44FFFFFF);
        stroke.setStrokeWidth(1f);
        c.drawLine(x + pad, y + h - 15, x + w - pad, y + h - 15, stroke);
        drawTextCentered(c, right ? "R" : "L", x + w / 2f, y + h - 3, 9, 0xFFE8DFCD);
    }

    private void drawProgress(Canvas c) {
        int pos = host == null ? 0 : Math.max(0, host.positionMs());
        int dur = host == null ? 0 : Math.max(0, host.durationMs());
        float frac = dur > 0 ? Math.min(1f, pos / (float) dur) : 0f;
        float x1 = 128, x2 = 1792, y = progressY;
        stroke.setColor(0x442B2620);
        stroke.setStrokeWidth(2f);
        c.drawLine(x1, y, x2, y, stroke);
        // 磁带页使用设计稿固定的暖橙进度色，不跟随全局强调色，避免变成青绿。
        int accent = 0xFFDE843E;
        stroke.setColor(accent);
        stroke.setStrokeWidth(3f);
        c.drawLine(x1, y, x1 + (x2 - x1) * frac, y, stroke);
        fill.setColor(accent);
        c.drawCircle(x1 + (x2 - x1) * frac, y, 9, fill);
        stroke.setColor(0xAAFFF2DF);
        stroke.setStrokeWidth(1f);
        c.drawCircle(x1 + (x2 - x1) * frac, y, 9, stroke);

        drawText(c, formatTime(pos), 104, progressY - 7, 10, 0xFF3B342B, true, 110);
        drawTextRight(c, formatTime(dur), 1808, progressY - 7, 10, 0xFF3B342B, true);
    }

    private void drawKeys(Canvas c) {
        // 键槽：整体嵌入壳体底部，六个键等宽等距。
        fill.setColor(0xFFB7AD9D);
        c.drawRoundRect(keyWellRect, 16, 16, fill);
        stroke.setColor(0x99FFFFFF);
        stroke.setStrokeWidth(1f);
        c.drawRoundRect(keyWellRect, 16, 16, stroke);
        stroke.setColor(0x66000000);
        stroke.setStrokeWidth(2f);
        c.drawRoundRect(keyWellInnerRect, 14, 14, stroke);

        if (iconAccent != (host == null ? 0 : host.accent())) {
            iconPrev = iconPlay = iconNext = iconFav = iconMode = iconQueue = null;
            iconAccent = host == null ? 0 : host.accent();
        }
        int playing = host != null && host.playing() ? 1 : 0;
        int mode = host != null ? host.mode() : 0;
        int fav = host != null && host.favorite() ? 1 : 0;
        if (playing != iconPlaying || mode != iconModeValue || fav != iconFavValue) {
            iconPrev = iconNext = iconFav = iconMode = iconQueue = null;
            iconPlay = null;
            iconPlaying = playing;
            iconModeValue = mode;
            iconFavValue = fav;
        }
        int cream = 0xFFF3E7D4;
        if (iconPrev == null) {
            iconPrev = IconFactory.icon(IconFactory.PREV, cream, 32);
            iconNext = IconFactory.icon(IconFactory.NEXT, cream, 32);
            iconPlay = IconFactory.icon(playing == 1 ? IconFactory.PAUSE : IconFactory.PLAY,
                    cream, 34);
            iconFav = IconFactory.heart(cream, 31, fav == 1);
            int mt = mode == MusicService.MODE_SHUFFLE ? IconFactory.SHUFFLE
                    : (mode == MusicService.MODE_SINGLE ? IconFactory.REPEAT_ONE : IconFactory.ORDER);
            iconMode = IconFactory.icon(mt, cream, 31);
            iconQueue = IconFactory.icon(IconFactory.LIST, cream, 31);
        }

        for (int i = 0; i < 6; i++) {
            RectF r = keyRects[i];
            boolean active = i == 1;
            LinearGradient g = keyGradients[i];
            if (g == null) {
                g = active
                        ? new LinearGradient(r.left, r.top, r.left, r.bottom,
                        0xFFF7B273, 0xFFB95726, Shader.TileMode.CLAMP)
                        : new LinearGradient(r.left, r.top, r.left, r.bottom,
                        0xFF3B3631, 0xFF1B1917, Shader.TileMode.CLAMP);
                keyGradients[i] = g;
            }
            fill.setShader(g);
            c.drawRoundRect(r, 9, 9, fill);
            fill.setShader(null);
            stroke.setColor(active ? 0x88FFD8A8 : 0x55FFFFFF);
            stroke.setStrokeWidth(1.5f);
            c.drawRoundRect(r, 9, 9, stroke);
            stroke.setColor(active ? 0x55FFFFFF : 0x33FFFFFF);
            stroke.setStrokeWidth(1f);
            c.drawLine(r.left + 12, r.top + 7, r.right - 12, r.top + 7, stroke);

            Bitmap bmp = i == 0 ? iconPrev : i == 1 ? iconPlay : i == 2 ? iconNext
                    : i == 3 ? iconFav : i == 4 ? iconMode : iconQueue;
            if (bmp != null && !bmp.isRecycled()) {
                float w = bmp.getWidth(), h = bmp.getHeight();
                float cx = r.centerX(), cy = r.centerY();
                tmp.set(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f);
                c.drawBitmap(bmp, null, tmp, iconPaint);
            }
        }
    }

    private void drawHeader(Canvas c) {
        fill.setColor(0xFF1D1B18);
        c.drawRoundRect(backRect, 9, 9, fill);
        stroke.setColor(0x55FFFFFF);
        stroke.setStrokeWidth(1f);
        c.drawRoundRect(backRect, 9, 9, stroke);
        stroke.setColor(0xFFE8DAC4);
        stroke.setStrokeWidth(3f);
        c.drawLine(68, 36, 58, 45, stroke);
        c.drawLine(58, 45, 68, 54, stroke);

        drawText(c, "YUMI  MIXTAPE", 164, 48, 18, 0xFF26221E, true, 330);
        drawText(c, "SIDE A  ·  TYPE II  ·  90 MIN", 164, 68, 9, 0xFF6D6255, true, 330);

        fill.setColor(0xFF1D1B18);
        c.drawRoundRect(new RectF(1638, 25, 1892, 64), 9, 9, fill);
        stroke.setColor(0x44FFFFFF);
        stroke.setStrokeWidth(1f);
        c.drawRoundRect(new RectF(1638, 25, 1892, 64), 9, 9, stroke);
        drawTextCentered(c, "SIDE A  ·  C-90  ·  TYPE II", 1765, 48, 10, 0xFFF0DFC7);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (host == null || getWidth() <= 0 || getHeight() <= 0) return false;
        float x = (e.getX() - drawOffsetX) / drawScale;
        float y = (e.getY() - drawOffsetY) / drawScale;
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            if (seekRect.contains(x, y)) {
                draggingSeek = true;
                seekAt(x);
                return true;
            }
            if (backRect.contains(x, y)) {
                pressIndex = -2;
                return true;
            }
            pressIndex = indexAt(x, y);
            return pressIndex >= 0;
        }
        if (action == MotionEvent.ACTION_MOVE) {
            if (draggingSeek) {
                seekAt(x);
                return true;
            }
            return true;
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            if (draggingSeek) {
                draggingSeek = false;
                return true;
            }
            int up = indexAt(x, y);
            if (backRect.contains(x, y) && pressIndex == -2) {
                performClick();
                host.onBack();
                pressIndex = -1;
                return true;
            }
            if (up >= 0 && up == pressIndex) {
                performClick();
                switch (up) {
                    case 0: host.onPrev(); break;
                    case 1: host.onPlayPause(); break;
                    case 2: host.onNext(); break;
                    case 3: host.onFavorite(); break;
                    case 4: host.onMode(); break;
                    case 5: host.onQueue(); break;
                }
            }
            pressIndex = -1;
            return true;
        }
        return true;
    }

    private int indexAt(float x, float y) {
        for (int i = 0; i < 6; i++) if (keyRects[i].contains(x, y)) return i;
        // v353：部分 ROM 的窗口坐标和自绘坐标有 1dp 级偏移，按键边缘再加一圈
        // 命中缓冲；横向只放 6 设计像素（键间空隙 12），避免相邻两键命中区互相侵占。
        RectF hit = new RectF();
        for (int i = 0; i < 6; i++) {
            hit.set(keyRects[i]);
            hit.inset(-6f, -18f);
            if (hit.contains(x, y)) return i;
        }
        return -1;
    }

    private void seekAt(float x) {
        int dur = host.durationMs();
        if (dur <= 0) return;
        float f = (x - 128f) / (1792f - 128f);
        if (f < 0f) f = 0f;
        if (f > 1f) f = 1f;
        host.onSeek((int) (dur * f));
        invalidate();
    }

    // ---------------- 绘图工具 ----------------

    private void drawText(Canvas c, String s, float x, float y, float size, int color,
                          boolean bold, float maxWidth) {
        drawText(c, s, x, y, size, color, bold, maxWidth, Typeface.SANS_SERIF);
    }

    private void drawText(Canvas c, String s, float x, float y, float size, int color,
                          boolean bold, float maxWidth, Typeface family) {
        if (s == null || s.length() == 0) return;
        text.setTypeface(Typeface.create(family, bold ? Typeface.BOLD : Typeface.NORMAL));
        text.setTextSize(size);
        text.setColor(color);
        text.setTextAlign(Paint.Align.LEFT);
        text.setSubpixelText(true);
        String out = s;
        if (maxWidth > 0 && text.measureText(out) > maxWidth) {
            while (out.length() > 1 && text.measureText(out + "…") > maxWidth) {
                out = out.substring(0, out.length() - 1);
            }
            out = out + "…";
        }
        c.drawText(out, x, y, text);
    }

    private void drawTextCentered(Canvas c, String s, float x, float y, float size, int color) {
        if (s == null || s.length() == 0) return;
        text.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        text.setTextSize(size);
        text.setColor(color);
        text.setTextAlign(Paint.Align.CENTER);
        text.setSubpixelText(true);
        c.drawText(s, x, y, text);
    }

    private void drawTextRight(Canvas c, String s, float x, float y, float size, int color,
                               boolean bold) {
        if (s == null || s.length() == 0) return;
        text.setTypeface(Typeface.create(Typeface.SANS_SERIF, bold ? Typeface.BOLD : Typeface.NORMAL));
        text.setTextSize(size);
        text.setColor(color);
        text.setTextAlign(Paint.Align.RIGHT);
        text.setSubpixelText(true);
        c.drawText(s, x, y, text);
    }

    private void shadow(Canvas c, RectF r, float radius, int color, float dy) {
        fill.setColor(color);
        fill.setShader(null);
        c.drawRoundRect(new RectF(r.left, r.top + dy, r.right, r.bottom + dy), radius, radius, fill);
    }

    private String ellipsize(String s, float size, float maxWidth) {
        if (s == null) return "";
        text.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        text.setTextSize(size);
        if (text.measureText(s) <= maxWidth) return s;
        String out = s;
        while (out.length() > 1 && text.measureText(out + "…") > maxWidth) {
            out = out.substring(0, out.length() - 1);
        }
        return out + "…";
    }

    private String[] wrapTwoLines(String s, float size, float maxWidth) {
        if (s == null) s = "";
        text.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        text.setTextSize(size);
        if (text.measureText(s) <= maxWidth) return new String[]{s, ""};
        int split = s.length();
        while (split > 1 && text.measureText(s.substring(0, split)) > maxWidth) split--;
        if (split < 1) split = 1;
        String one = s.substring(0, split);
        String two = s.substring(split);
        if (text.measureText(two) > maxWidth) two = ellipsize(two, size, maxWidth);
        return new String[]{one, two};
    }

    private String safe(String s) {
        return s == null ? "" : s;
    }

    private String formatTime(int ms) {
        if (ms < 0) ms = 0;
        int sec = ms / 1000;
        return String.format(Locale.US, "%02d:%02d", sec / 60, sec % 60);
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }
}
