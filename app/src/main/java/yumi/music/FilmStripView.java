package yumi.music;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

/**
 * v350：胶片界面风格的边框与颗粒层。
 *
 * 这一层永远放在 mainRoot 的最底层，所有文字、卡片、播放条都画在它上面，
 * 所以不会挡点击，也不会盖住内容。静态模式只画固定齿孔；动态模式让上下齿孔
 * 左右走片、左右齿孔上下走片，并轻微移动颗粒。它只负责“胶片”氛围，不改动
 * 原有布局和控件，低端车机也不会因为动画掉帧。
 */
public class FilmStripView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF hole = new RectF();
    private final Matrix grainMatrix = new Matrix();

    private int accent = 0xFFD8A24A;
    private boolean dynamic = false;
    private boolean gateMode = false;
    private float offset = 0f;
    private long lastTick = 0L;
    private Bitmap grain;
    private BitmapShader grainShader;
    private final Runnable ticker = new Runnable() {
        public void run() {
            if (!dynamic) return;
            offset = (SystemClock.uptimeMillis() / 22f) % dp(27);
            lastTick = SystemClock.uptimeMillis();
            invalidate();
            postDelayed(this, 90);
        }
    };

    public FilmStripView(Context c) {
        super(c);
        setWillNotDraw(false);
        setClickable(false);
        setFocusable(false);
        setFocusableInTouchMode(false);
        textPaint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        buildGrain();
    }

    public void setAccent(int color) {
        accent = color;
        invalidate();
    }

    public void setDynamic(boolean on) {
        if (dynamic == on) return;
        dynamic = on;
        removeCallbacks(ticker);
        if (on) {
            invalidate();
            postDelayed(ticker, 90);
        } else {
            offset = 0f;
            invalidate();
        }
    }

    public boolean isDynamic() { return dynamic; }

    /** 用在专辑封面上的小型胶片片门：边框更细、齿孔更小，中间保持透明。 */
    public void setGateMode(boolean on) {
        if (gateMode == on) return;
        gateMode = on;
        invalidate();
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    private void buildGrain() {
        try {
            int n = 96;
            grain = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
            int[] px = new int[n * n];
            java.util.Random r = new java.util.Random(0x59A17C3DL);
            for (int i = 0; i < px.length; i++) {
                int v = r.nextInt(100);
                if (v < 52) px[i] = 0x00000000;
                else if (v < 79) px[i] = 0x12FFFFFF;
                else if (v < 93) px[i] = 0x0C000000;
                else px[i] = 0x1AFFFFFF;
            }
            grain.setPixels(px, 0, n, 0, 0, n, n);
            grainShader = new BitmapShader(grain, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
        } catch (Throwable ignored) { }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (dynamic) {
            invalidate();
            postDelayed(ticker, 90);
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(ticker);
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;

        float band = gateMode ? dp(12) : dp(26);
        float side = gateMode ? dp(11) : dp(12);
        float holeW = gateMode ? dp(8) : dp(11), holeH = gateMode ? dp(4) : dp(6);
        float step = gateMode ? dp(18) : dp(27);

        // 胶片底色：只铺四条边，不压内容；边缘用极深的暖黑，保留下面皮肤的渐变。
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(null);
        paint.setColor(gateMode ? 0xCC120D09 : 0xE6120D09);
        c.drawRect(0, 0, w, band, paint);
        c.drawRect(0, h - band, w, h, paint);
        c.drawRect(0, 0, side, h, paint);
        c.drawRect(w - side, 0, w, h, paint);

        // 齿孔：上下走片 + 左右走片；静态模式 offset=0，动态模式整体平移。
        float off = dynamic ? offset : 0f;
        paint.setColor(0xFF070504);
        for (float x = -step + off; x < w + step; x += step) {
            hole.set(x, (band - holeH) / 2f, x + holeW, (band + holeH) / 2f);
            c.drawRoundRect(hole, dp(2), dp(2), paint);
            hole.set(x, h - band + (band - holeH) / 2f,
                    x + holeW, h - band + (band + holeH) / 2f);
            c.drawRoundRect(hole, dp(2), dp(2), paint);
        }
        for (float y = -step + off; y < h + step; y += step) {
            hole.set((side - holeH) / 2f, y, (side + holeH) / 2f, y + holeW);
            c.drawRoundRect(hole, dp(2), dp(2), paint);
            hole.set(w - side + (side - holeH) / 2f, y,
                    w - side + (side + holeH) / 2f, y + holeW);
            c.drawRoundRect(hole, dp(2), dp(2), paint);
        }

        // 齿孔罩一层暖色描边，胶片边缘不会死黑
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1));
        paint.setColor((accent & 0x00FFFFFF) | 0x44000000);
        for (float x = -step + off; x < w + step; x += step) {
            hole.set(x, (band - holeH) / 2f, x + holeW, (band + holeH) / 2f);
            c.drawRoundRect(hole, dp(2), dp(2), paint);
            hole.set(x, h - band + (band - holeH) / 2f,
                    x + holeW, h - band + (band + holeH) / 2f);
            c.drawRoundRect(hole, dp(2), dp(2), paint);
        }

        // 画面边缘的细亮线：像胶片片基的反光
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1));
        paint.setColor((accent & 0x00FFFFFF) | 0x66000000);
        c.drawLine(0, band, w, band, paint);
        c.drawLine(0, h - band, w, h - band, paint);
        c.drawLine(side, 0, side, h, paint);
        c.drawLine(w - side, 0, w - side, h, paint);

        // 细颗粒，只在胶片边界附近更明显；整屏也铺一层很淡的颗粒
        if (grainShader != null) {
            if (dynamic) {
                grainMatrix.setTranslate((SystemClock.uptimeMillis() / 5L) % 96,
                        (SystemClock.uptimeMillis() / 7L) % 96);
                grainShader.setLocalMatrix(grainMatrix);
            } else {
                grainMatrix.reset();
                grainShader.setLocalMatrix(grainMatrix);
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(grainShader);
            paint.setAlpha(gateMode ? 0x0C : 0x14);
            c.drawRect(0, 0, w, h, paint);
            paint.setShader(null);
            paint.setAlpha(255);
        }

        // 上方片头的暗字，低调标出胶片规格；专辑封面上的小片门不写字
        if (!gateMode) {
            textPaint.setTextSize(dp(8));
            textPaint.setColor((accent & 0x00FFFFFF) | 0x77000000);
            c.drawText("35MM", side + dp(7), band - dp(8), textPaint);
            String mark = "YUMI FILM" + (dynamic ? " / RUN" : " / STILL");
            textPaint.setTextSize(dp(8));
            paint.setStyle(Paint.Style.FILL);
            c.drawText(mark, w - side - textPaint.measureText(mark) - dp(7),
                    h - band + dp(17), textPaint);
        }

    }
}
