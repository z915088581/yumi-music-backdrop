package yumi.music;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.Rect;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.SeekBar;
import android.widget.TextView;

/**
 * 主题色统一着色（v229 起，v261 重写采样）
 *
 * 布局里有一批 shape drawable（bg_accent_sel / bg_nav_on / bg_circle_sel / bg_play_btn /
 * bg_playbar / bg_splash_fill …）把 #FF2FC6C6 写死在 XML 里，换主题时这些控件
 * 永远是青绿——个人中心"登录 / 注册"、注册登录弹窗的选中页签与确认按钮、大播放页播放键、
 * 底部播放条顶沿高光都属于这一类。
 *
 * v260 之前用 6×6 画布采样：圆角半径比画布还大，整块被裁成全透明，判定失败直接跳过，
 * 所以很多选中态依旧是青绿。v261 改成按 40×40 画布采样 + 色相判定（亮度/饱和度双阈值），
 * 并把 LayerDrawable（播放条那种"深色渐变 + 主题色细线"）拆层单独着色。
 */
public final class AccentSkin {

    /** 与 MainActivity.ACCENT_CHOICES 保持一致：这六个色值都算"主题色系" */
    private static final int[] KNOWN = {
            0xFF2FC6C6, 0xFF2FBF6B, 0xFF4D7CFF, 0xFFFFBA00, 0xFFFF4D4F, 0xFF9A6BFF, 0xFF0A84FF
    };

    /** 主题色色板自身的色块不能被二次染色，否则六个选项会全部变成当前主题色 */
    public static final String TAG_ACCENT_SWATCH = "yumi_accent_swatch";

    private AccentSkin() {
    }

    /** 对整个视图树重新着色；accent 为当前主题色 */
    public static void apply(View root, int accent) {
        if (root == null) return;
        try {
            walk(root, accent);
        } catch (Throwable t) {
            YLog.log("AccentSkin.apply: " + t);
        }
    }

    private static void walk(View v, int accent) {
        if (v == null) return;
        if (TAG_ACCENT_SWATCH.equals(v.getTag())) return;
        tintText(v, accent);
        // v274：TextView 的按压/选中高亮默认是系统黄色，统一改成主题色半透明
        if (v instanceof TextView) {
            try {
                ((TextView) v).setHighlightColor((accent & 0x00FFFFFF) | 0x33000000);
            } catch (Throwable t) {
            }
        }
        // SeekBar 的轨道/滑块由 MainActivity.applySeekTheme 整体重建，这里跳过避免互相覆盖
        if (!(v instanceof SeekBar)) tintBg(v, accent);
        // 列表按压高亮：XML 里 listSelector 同样是写死的 #2FC6C6 半透明块
        if (v instanceof AbsListView) {
            try {
                ((AbsListView) v).setSelector(selector(accent));
            } catch (Throwable t) {
            }
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) walk(g.getChildAt(i), accent);
        }
    }

    /** 给列表/歌词等控件显式设置主题色选中态 */
    public static StateListDrawable selectorFor(int accent) {
        return selector(accent);
    }

    /** 按压态：主题色 20% 透明圆角块；常态全透明 */
    private static StateListDrawable selector(int accent) {
        GradientDrawable pressed = new GradientDrawable();
        pressed.setColor((accent & 0xFFFFFF) | 0x33000000);
        pressed.setCornerRadius(8);
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_pressed}, pressed);
        s.addState(new int[]{}, new ColorDrawable(0x00000000));
        return s;
    }

    /** 文字色若属于主题色系 → 换成当前主题色（保留原有 alpha） */
    private static void tintText(View v, int accent) {
        if (!(v instanceof TextView)) return;
        TextView tv = (TextView) v;
        int c;
        try {
            c = tv.getCurrentTextColor();
        } catch (Throwable t) {
            return;
        }
        if (!isAccentColor(c)) return;
        int a = Color.alpha(c);
        tv.setTextColor(a >= 255 ? accent : ((a << 24) | (accent & 0xFFFFFF)));
    }

    private static void tintBg(View v, int accent) {
        Drawable d;
        try {
            d = v.getBackground();
        } catch (Throwable t) {
            return;
        }
        tintDrawable(d, accent, 0);
    }

    /**
     * 只给"整块都是主题色"的 drawable 上色：
     * - LayerDrawable 逐层判断（播放条 = 深色渐变底 + 主题色高光线，只染后一层）
     * - 位图背景（封面/缩略图）不动
     * - 圆角、描边、半透明都按原有 alpha 保留（SRC_IN）
     */
    private static void tintDrawable(Drawable d, int accent, int depth) {
        if (d == null || depth > 2) return;
        if (d instanceof BitmapDrawable) {
            // v394：搜索放大镜、收藏心等纯主题色小图标是 BitmapDrawable，旧版直接跳过。
            // 只染小尺寸、且不透明像素全是主题色的纯色图标；封面/壁纸等大图一律不动。
            int iw = d.getIntrinsicWidth(), ih = d.getIntrinsicHeight();
            if (iw > 0 && ih > 0 && Math.max(iw, ih) <= 256 && isAccentOnly(d)) {
                try { d.setColorFilter(accent, PorterDuff.Mode.SRC_IN); } catch (Throwable ignored) { }
            }
            return;
        }
        if (d instanceof LayerDrawable) {
            LayerDrawable l = (LayerDrawable) d;
            int n = l.getNumberOfLayers();
            for (int i = 0; i < n; i++) {
                tintDrawable(l.getDrawable(i), accent, depth + 1);
            }
            return;
        }
        if (d instanceof StateListDrawable) {
            // v394：旧版遇到 selector 直接 return，按钮按下态/选中态的青绿永远不换。
            // 逐状态着色，只改真正属于主题色的那一层，透明常态/白色描边层保持原样。
            StateListDrawable sl = (StateListDrawable) d;
            try {
                // getStateCount/getStateDrawable 是 @hide 公共方法，API 17 可直接反射。
                java.lang.reflect.Method countM = StateListDrawable.class.getMethod("getStateCount");
                java.lang.reflect.Method drawableM = StateListDrawable.class.getMethod("getStateDrawable", int.class);
                int n = ((Integer) countM.invoke(sl)).intValue();
                for (int i = 0; i < n; i++) {
                    tintDrawable((Drawable) drawableM.invoke(sl, Integer.valueOf(i)), accent, depth + 1);
                }
            } catch (Throwable ignored) { }
            return;
        }
        if (d instanceof ColorDrawable) {
            int c = ((ColorDrawable) d).getColor();
            if (isAccentColor(c)) d.setColorFilter(accent, PorterDuff.Mode.SRC_IN);
            return;
        }
        if (!isAccentOnly(d) && !isMostlyAccent(d)) return;
        try {
            d.setColorFilter(accent, PorterDuff.Mode.SRC_IN);
        } catch (Throwable t) {
        }
    }

    /**
     * v394：带白色发丝描边/高光的旧主题色渐变底，整块不是 100% 主题色，
     * 但主体仍是旧青绿。按不透明像素占比判定，避免 accent 渐变按钮永远不换色。
     */
    private static boolean isMostlyAccent(Drawable d) {
        Bitmap bm = null;
        Rect oldBounds = new Rect();
        try {
            d.copyBounds(oldBounds);
            bm = Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888);
            Canvas cv = new Canvas(bm);
            d.setBounds(0, 0, 40, 40);
            d.draw(cv);
            int opaque = 0, accentPx = 0;
            for (int y = 0; y < 40; y++) {
                for (int x = 0; x < 40; x++) {
                    int p = bm.getPixel(x, y);
                    if (Color.alpha(p) < 0x40) continue;
                    opaque++;
                    if (isAccentColor(p)) accentPx++;
                }
            }
            return opaque >= 8 && accentPx >= opaque * 0.55f;
        } catch (Throwable t) {
            return false;
        } finally {
            try { d.setBounds(oldBounds); } catch (Throwable ignored) { }
            if (bm != null) bm.recycle();
        }
    }

    /** 画到 40×40 缓冲后逐像素判定：至少 8 个不透明像素，且全部属于主题色系 */
    private static boolean isAccentOnly(Drawable d) {
        Bitmap bm = null;
        Rect oldBounds = new Rect();
        try {
            // v349：采样会临时改 Drawable 的 bounds。之前没有恢复，导致返回设置页后
            // 每张卡片的圆角描边按 40×40 的采样尺寸绘制，变成左上角一个小圆点。
            d.copyBounds(oldBounds);
            bm = Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888);
            Canvas cv = new Canvas(bm);
            d.setBounds(0, 0, 40, 40);
            d.draw(cv);
            int hit = 0;
            for (int y = 0; y < 40; y++) {
                for (int x = 0; x < 40; x++) {
                    int p = bm.getPixel(x, y);
                    if (Color.alpha(p) < 8) continue;
                    if (!isAccentColor(p)) return false;
                    hit++;
                }
            }
            return hit >= 8;
        } catch (Throwable t) {
            return false;
        } finally {
            try { d.setBounds(oldBounds); } catch (Throwable ignored) { }
            if (bm != null) bm.recycle();
        }
    }

    /** 给主题色审计用：这个颜色是否属于六套主题色系（含渐变深浅） */
    public static boolean isThemeAccentColor(int c) {
        return isAccentColor(c);
    }

    /**
     * 给主题色审计用：这个颜色是否就是当前主题色（允许同色相渐变深浅）。
     * 只比较颜色本身，不管 alpha；alpha 由调用方决定是否参与判断。
     */
    public static boolean matchesCurrentAccent(int c, int accent) {
        int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
        int ar = (accent >> 16) & 0xFF, ag = (accent >> 8) & 0xFF, ab = accent & 0xFF;
        int dr = r - ar, dg = g - ag, db = b - ab;
        if (dr * dr + dg * dg + db * db <= 3600) return true; // 约 60 级 RGB 误差
        float[] hsv = new float[3];
        float[] ah = new float[3];
        Color.RGBToHSV(r, g, b, hsv);
        Color.RGBToHSV(ar, ag, ab, ah);
        if (hsv[1] < 0.18f || hsv[2] < 0.30f) return false;
        float diff = Math.abs(hsv[0] - ah[0]);
        if (diff > 180f) diff = 360f - diff;
        return diff <= 14f;
    }

    /** 给主题色审计用：属于主题色系、但不是当前主题色 → 旧色残留 */
    public static boolean isStaleThemeColor(int c, int accent) {
        return isAccentColor(c) && !matchesCurrentAccent(c, accent);
    }

    /** 主题色系判定：先按六个已知色值算 RGB 距离，再退一步按色相（含渐变深浅） */
    private static boolean isAccentColor(int c) {
        int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
        for (int k : KNOWN) {
            int kr = (k >> 16) & 0xFF, kg = (k >> 8) & 0xFF, kb = k & 0xFF;
            int dr = r - kr, dg = g - kg, db = b - kb;
            if (dr * dr + dg * dg + db * db <= 1600) return true;
        }
        // 渐变派生色（如播放键 #4FD9D9 → #1FA8A8）：色相一致、饱和度够、亮度不太暗
        float[] hsv = new float[3];
        Color.RGBToHSV(r, g, b, hsv);
        if (hsv[1] < 0.22f || hsv[2] < 0.45f) return false;
        for (int k : KNOWN) {
            float[] kh = new float[3];
            Color.RGBToHSV((k >> 16) & 0xFF, (k >> 8) & 0xFF, k & 0xFF, kh);
            float diff = Math.abs(hsv[0] - kh[0]);
            if (diff > 180f) diff = 360f - diff;
            if (diff <= 16f) return true;
        }
        return false;
    }
}
