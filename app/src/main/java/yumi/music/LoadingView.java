package yumi.music;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

/**
 * v187 列表加载态：3 列 × 2 行卡片骨架 + 顶部提示语，整体做呼吸闪烁。
 * 纯自绘（API17 可用），不依赖任何动画资源。
 */
public class LoadingView extends View {

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rf = new RectF();
    private float phase = 0f;
    private String tip = "正在加载…";
    private ValueAnimator anim;

    public LoadingView(Context c) {
        super(c);
        p.setStyle(Paint.Style.FILL);
    }

    public LoadingView(Context c, AttributeSet a) {
        super(c, a);
        p.setStyle(Paint.Style.FILL);
    }

    public void setTip(String s) {
        tip = (s == null) ? "" : s;
        invalidate();
    }

    public void start() {
        if (anim != null) return;
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(1150);
        anim.setRepeatCount(ValueAnimator.INFINITE);
        anim.setRepeatMode(ValueAnimator.REVERSE);
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(ValueAnimator a) {
                phase = ((Float) a.getAnimatedValue()).floatValue();
                invalidate();
            }
        });
        anim.start();
    }

    public void stop() {
        if (anim != null) {
            anim.cancel();
            anim = null;
        }
        phase = 0f;
        invalidate();
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        int cols = 3, rows = 2;
        float pad = dp(16), gap = dp(14);
        float cw = (w - pad * 2 - gap * (cols - 1)) / cols;
        float availH = h - pad * 2 - dp(40) - gap * (rows - 1);
        float ch = availH / rows;
        if (ch > cw * 0.72f) ch = cw * 0.72f;

        float a = 0.30f + 0.42f * phase;   // 呼吸透明度
        int cardColor = (((int) (a * 255)) << 24) | 0xFFFFFF;
        int barColor = (((int) (a * 150)) << 24) | 0xFFFFFF;

        // 顶部提示
        p.setColor(0x73FFFFFF);
        p.setTextSize(dp(15));
        p.setTextAlign(Paint.Align.CENTER);
        c.drawText(tip, w / 2f, pad + dp(18), p);

        float top = pad + dp(40);
        for (int r = 0; r < rows; r++) {
            for (int col = 0; col < cols; col++) {
                float left = pad + col * (cw + gap);
                float t = top + r * (ch + gap);
                rf.set(left, t, left + cw, t + ch);
                p.setColor(cardColor);
                c.drawRoundRect(rf, dp(12), dp(12), p);

                // 卡片底部的两行"文字"骨架
                float bx = left + dp(12);
                float by = t + ch - dp(26);
                p.setColor(barColor);
                rf.set(bx, by, bx + cw * 0.62f, by + dp(6));
                c.drawRoundRect(rf, dp(3), dp(3), p);
                rf.set(bx, by + dp(11), bx + cw * 0.40f, by + dp(17));
                c.drawRoundRect(rf, dp(3), dp(3), p);
            }
        }
    }
}
