package yumi.music.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

/** 原生绘制的开关，不依赖系统 Holo/Material 样式，深色和浅色皮肤一致。 */
public class YumiToggle extends View {

    public interface OnCheckedChangeListener {
        void onCheckedChanged(YumiToggle v, boolean checked);
    }

    private boolean checked = false;
    private float fraction = 0f;
    private ValueAnimator animator;
    private OnCheckedChangeListener listener;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    public YumiToggle(Context c) {
        super(c);
        init();
    }

    public YumiToggle(Context c, AttributeSet a) {
        super(c, a);
        init();
    }

    private void init() {
        setClickable(true);
        setFocusable(true);
    }

    public void setOnCheckedChangeListener(OnCheckedChangeListener l) {
        listener = l;
    }

    public boolean isChecked() {
        return checked;
    }

    public void setChecked(boolean value) {
        setChecked(value, true);
    }

    public void setChecked(boolean value, boolean animate) {
        if (checked == value) return;
        checked = value;
        float target = checked ? 1f : 0f;
        if (animator != null) animator.cancel();
        if (!animate) {
            fraction = target;
            invalidate();
            return;
        }
        animator = ValueAnimator.ofFloat(fraction, target);
        animator.setDuration(150);
        animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(ValueAnimator a) {
                fraction = (Float) a.getAnimatedValue();
                invalidate();
            }
        });
        animator.start();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = Ui.dp(getContext(), 46);
        int h = Ui.dp(getContext(), 26);
        setMeasuredDimension(resolveSize(w, widthMeasureSpec), resolveSize(h, heightMeasureSpec));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        Context c = getContext();
        int accent = Ui.accent(c);
        int offTrack = Ui.light(c) ? 0x22000000 : 0x33FFFFFF;
        float h = getHeight();
        float w = getWidth();
        float radius = h / 2f;
        paint.setColor(Ui.mix(offTrack, accent, fraction));
        rect.set(0, 0, w, h);
        canvas.drawRoundRect(rect, radius, radius, paint);

        float thumbRadius = Math.max(1, h / 2f - Ui.dp(c, 3));
        float left = thumbRadius + Ui.dp(c, 3);
        float right = w - thumbRadius - Ui.dp(c, 3);
        float cx = left + (right - left) * fraction;
        float cy = h / 2f;
        paint.setColor(Color.WHITE);
        canvas.drawCircle(cx, cy, thumbRadius, paint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (!isEnabled()) return false;
        if (e.getAction() == MotionEvent.ACTION_UP) {
            if (e.getX() >= 0 && e.getX() <= getWidth() && e.getY() >= 0 && e.getY() <= getHeight()) {
                setChecked(!checked, true);
                performClick();
                if (listener != null) listener.onCheckedChanged(this, checked);
            }
            return true;
        }
        return true;
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        setAlpha(enabled ? 1f : 0.4f);
    }
}
