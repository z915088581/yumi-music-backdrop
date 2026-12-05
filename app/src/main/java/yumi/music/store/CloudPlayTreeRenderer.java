package yumi.music.store;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import yumi.music.CoverCache;

/**
 * v426：播放页布局树执行器。
 *
 * 云端可以下发 frame / linear / slot / text / image / shape / space 节点，
 * slot 直接复用现有 art（封面）、lyric（歌词）、queue（队列）三个真实控件，
 * 因此播放、歌词滚动、队列点击等逻辑全部保留，只是位置和层级由 JSON 决定。
 */
public class CloudPlayTreeRenderer {

    public static class Result {
        public View root;
        public HashMap<String, List<TextView>> bindings = new HashMap<String, List<TextView>>();
    }

    public static Result build(Context ctx, CloudNode node, Map<String, View> slots,
                               Bitmap cover, CloudAssetLoader loader,
                               float density, int screenW, int screenH) {
        Result r = new Result();
        if (node == null) return r;
        r.root = buildNode(ctx, node, slots, cover, loader, density, screenW, screenH, r);
        return r;
    }

    private static View buildNode(Context ctx, CloudNode n, Map<String, View> slots,
                                  Bitmap cover, CloudAssetLoader loader,
                                  float density, int screenW, int screenH, Result out) {
        if (n == null) return new View(ctx);
        String t = n.type;
        View v;
        if (CloudNode.T_FRAME.equals(t)) {
            CloudFrameLayout f = new CloudFrameLayout(ctx);
            applyBackground(f, n, density, screenH);
            f.setPadding((int) (n.padLeft * screenW), (int) (n.padTop * screenH),
                    (int) (n.padRight * screenW), (int) (n.padBottom * screenH));
            if (n.children != null) {
                for (int i = 0; i < n.children.size(); i++) {
                    CloudNode c = n.children.get(i);
                    View cv = buildNode(ctx, c, slots, cover, loader, density, screenW, screenH, out);
                    f.addView(cv, CloudFrameLayout.lp(c.x, c.y, c.w, c.h));
                }
            }
            v = f;
        } else if (CloudNode.T_LINEAR.equals(t)) {
            LinearLayout l = new LinearLayout(ctx);
            l.setOrientation("horizontal".equals(n.orientation)
                    ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
            applyBackground(l, n, density, screenH);
            if (n.children != null) {
                for (int i = 0; i < n.children.size(); i++) {
                    CloudNode c = n.children.get(i);
                    View cv = buildNode(ctx, c, slots, cover, loader, density, screenW, screenH, out);
                    LinearLayout.LayoutParams lp;
                    if (c.weight > 0f) {
                        if (l.getOrientation() == LinearLayout.HORIZONTAL) {
                            lp = new LinearLayout.LayoutParams(0,
                                    ViewGroup.LayoutParams.MATCH_PARENT, c.weight);
                        } else {
                            lp = new LinearLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT, 0, c.weight);
                        }
                    } else if (l.getOrientation() == LinearLayout.HORIZONTAL) {
                        lp = new LinearLayout.LayoutParams((int) (screenW * c.w),
                                ViewGroup.LayoutParams.MATCH_PARENT);
                    } else {
                        lp = new LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT, (int) (screenH * c.h));
                    }
                    l.addView(cv, lp);
                }
            }
            v = l;
        } else if (CloudNode.T_SLOT.equals(t)) {
            View s = slots.get(n.slot);
            v = s != null ? s : new View(ctx);
        } else if (CloudNode.T_TEXT.equals(t)) {
            TextView tv = new TextView(ctx);
            tv.setText(n.text == null ? "" : n.text);
            tv.setTextColor(n.color);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(1f, n.size * screenH));
            tv.setTypeface(n.bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            tv.setGravity(gravity(n.align) | Gravity.CENTER_VERTICAL);
            tv.setMaxLines(n.maxLines);
            tv.setEllipsize(android.text.TextUtils.TruncateAt.END);
            tv.setIncludeFontPadding(false);
            if (n.shadow) tv.setShadowLayer(5f, 0f, 2f, 0xCC000000);
            if (n.bind != null && n.bind.length() > 0) {
                List<TextView> list = out.bindings.get(n.bind);
                if (list == null) {
                    list = new ArrayList<TextView>();
                    out.bindings.put(n.bind, list);
                }
                list.add(tv);
            }
            v = tv;
        } else if (CloudNode.T_IMAGE.equals(t)) {
            ImageView iv = new ImageView(ctx);
            Bitmap bmp = null;
            if ("cover".equals(n.src)) bmp = cover;
            else if (loader != null && n.src != null && n.src.length() > 0) bmp = loader.load(n.src);
            if (bmp != null) {
                if ("circle".equals(n.shape)) bmp = CoverCache.circle(bmp);
                else if ("rounded".equals(n.shape) || n.radius > 0f) {
                    bmp = CoverCache.rounded(bmp, Math.max(1f, n.radius * screenH));
                }
                iv.setImageBitmap(bmp);
            }
            iv.setScaleType(scaleType(n.fit));
            iv.setAlpha(n.alpha);
            iv.setRotation(n.rotation);
            v = iv;
        } else if (CloudNode.T_SHAPE.equals(t)) {
            View shape = new View(ctx);
            GradientDrawable d = new GradientDrawable();
            if ("circle".equals(n.shape)) d.setShape(GradientDrawable.OVAL);
            else d.setCornerRadius(Math.max(0f, n.radius * screenH));
            if (n.fill != null && !"none".equals(n.fill.type)) {
                if (n.fill.colors != null && n.fill.colors.length > 0
                        && !"color".equals(n.fill.type)) {
                    d.setColors(n.fill.colors);
                } else {
                    d.setColor(n.fill.color);
                }
            } else {
                d.setColor(Color.TRANSPARENT);
            }
            if (n.strokeWidth > 0f) {
                d.setStroke((int) (n.strokeWidth * screenH), n.strokeColor);
            }
            shape.setBackgroundDrawable(d);
            v = shape;
        } else if (CloudNode.T_SPACE.equals(t)) {
            v = new View(ctx);
        } else {
            // 场景专用类型在播放页里当透明占位，避免云端多写一个节点就崩。
            v = new View(ctx);
        }
        v.setAlpha(n.alpha);
        v.setRotation(n.rotation);
        return v;
    }

    private static void applyBackground(View v, CloudNode n, float density, int screenH) {
        if (n.background == null || "none".equals(n.background.type)) {
            v.setBackgroundColor(Color.TRANSPARENT);
            return;
        }
        float radius = n.radius * screenH;
        v.setBackgroundDrawable(n.background.makeDrawable(v.getContext(), radius));
    }

    private static int gravity(String align) {
        if ("center".equals(align)) return Gravity.CENTER_HORIZONTAL;
        if ("right".equals(align)) return Gravity.RIGHT;
        return Gravity.LEFT;
    }

    private static ImageView.ScaleType scaleType(String fit) {
        if ("contain".equals(fit)) return ImageView.ScaleType.FIT_CENTER;
        if ("stretch".equals(fit)) return ImageView.ScaleType.FIT_XY;
        return ImageView.ScaleType.CENTER_CROP;
    }
}
