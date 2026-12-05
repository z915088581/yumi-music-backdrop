package yumi.music.store;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

/**
 * v426：按 0..1 相对坐标摆放子 View 的帧容器。
 * 这是云端布局树能表达“任意位置/任意大小”的基础。
 */
public class CloudFrameLayout extends ViewGroup {

    public static class LayoutParams extends ViewGroup.LayoutParams {
        public float x;
        public float y;
        public float w;
        public float h;

        public LayoutParams(float x, float y, float w, float h) {
            super(0, 0);
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }
    }

    public CloudFrameLayout(Context context) {
        super(context);
        setClipChildren(false);
        setClipToPadding(false);
    }

    public static LayoutParams lp(float x, float y, float w, float h) {
        return new LayoutParams(x, y, w, h);
    }

    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int height = MeasureSpec.getSize(heightMeasureSpec);
        if (width <= 0) width = getSuggestedMinimumWidth();
        if (height <= 0) height = getSuggestedMinimumHeight();
        int contentW = Math.max(0, width - getPaddingLeft() - getPaddingRight());
        int contentH = Math.max(0, height - getPaddingTop() - getPaddingBottom());
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            LayoutParams lp = child.getLayoutParams() instanceof LayoutParams
                    ? (LayoutParams) child.getLayoutParams()
                    : new LayoutParams(0f, 0f, 1f, 1f);
            int cw = lp.w <= 0f ? contentW : (int) (contentW * lp.w);
            int ch = lp.h <= 0f ? contentH : (int) (contentH * lp.h);
            child.measure(MeasureSpec.makeMeasureSpec(Math.max(0, cw), MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(Math.max(0, ch), MeasureSpec.EXACTLY));
        }
        setMeasuredDimension(width, height);
    }

    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int contentW = Math.max(0, getWidth() - getPaddingLeft() - getPaddingRight());
        int contentH = Math.max(0, getHeight() - getPaddingTop() - getPaddingBottom());
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            LayoutParams lp = child.getLayoutParams() instanceof LayoutParams
                    ? (LayoutParams) child.getLayoutParams()
                    : new LayoutParams(0f, 0f, 1f, 1f);
            int left = getPaddingLeft() + (int) (contentW * lp.x);
            int top = getPaddingTop() + (int) (contentH * lp.y);
            int width = lp.w <= 0f ? contentW : (int) (contentW * lp.w);
            int height = lp.h <= 0f ? contentH : (int) (contentH * lp.h);
            child.layout(left, top, left + width, top + height);
        }
    }

    protected ViewGroup.LayoutParams generateDefaultLayoutParams() {
        return new LayoutParams(0f, 0f, 1f, 1f);
    }
}
