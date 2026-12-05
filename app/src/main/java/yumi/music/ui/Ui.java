package yumi.music.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.util.DisplayMetrics;
import android.view.View;
import android.widget.TextView;

import yumi.music.store.SkinStore;

/**
 * YUMI 全界面组件库 · 设计令牌与绘制工具。
 *
 * 所有组件只使用 SkinStore 的皮肤和强调色，不写死青绿；
 * 浅色皮肤自动切深色文字，深色皮肤自动切浅色文字。
 */
public final class Ui {

    public static final int DANGER = 0xFFFF5A5F;
    public static final int SUCCESS = 0xFF35C77B;
    public static final int WARNING = 0xFFFFB020;

    private Ui() {
    }

    public static int dp(Context c, float v) {
        if (c == null) return (int) v;
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    public static int screenWidth(Context c) {
        DisplayMetrics dm = c.getResources().getDisplayMetrics();
        return dm.widthPixels;
    }

    public static SkinStore.Skin skin(Context c) {
        return new SkinStore(c).getSkin();
    }

    public static int accent(Context c) {
        return new SkinStore(c).getAccent();
    }

    public static boolean light(Context c) {
        return skin(c).light;
    }

    public static int surface(Context c) {
        return skin(c).panel;
    }

    public static int surfaceAlt(Context c) {
        return light(c) ? 0xFFF0F2F5 : 0xFF1B212B;
    }

    public static int textMain(Context c) {
        return light(c) ? 0xFF111418 : 0xFFFFFFFF;
    }

    public static int textDim(Context c) {
        return light(c) ? 0x99111418 : 0x99FFFFFF;
    }

    public static int textWeak(Context c) {
        return light(c) ? 0x66111418 : 0x66FFFFFF;
    }

    public static int divider(Context c) {
        return light(c) ? 0x14000000 : 0x14FFFFFF;
    }

    public static int track(Context c) {
        return light(c) ? 0x22000000 : 0x22FFFFFF;
    }

    public static GradientDrawable screenBg(Context c) {
        SkinStore.Skin s = skin(c);
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{s.bgStart, s.bgEnd});
        return g;
    }

    public static GradientDrawable shape(Context c, int fill, int stroke, float strokeDp, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(c, radiusDp));
        if (strokeDp > 0f) g.setStroke(Math.max(1, dp(c, strokeDp)), stroke);
        return g;
    }

    /** 普通 / 按下的双层背景；不依赖 Ripple，Android 4.2 也能用。 */
    public static StateListDrawable pressable(Context c, int normal, int pressed,
                                              int stroke, float strokeDp, float radiusDp) {
        GradientDrawable n = shape(c, normal, stroke, strokeDp, radiusDp);
        GradientDrawable p = shape(c, pressed, stroke, strokeDp, radiusDp);
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_enabled, android.R.attr.state_pressed}, p);
        s.addState(new int[]{android.R.attr.state_enabled}, n);
        s.addState(new int[]{}, n);
        return s;
    }

    public static int alpha(int color, int a) {
        return (color & 0x00FFFFFF) | ((a & 0xFF) << 24);
    }

    public static int mix(int from, int to, float f) {
        if (f < 0f) f = 0f;
        if (f > 1f) f = 1f;
        int a = (int) (Color.alpha(from) + (Color.alpha(to) - Color.alpha(from)) * f);
        int r = (int) (Color.red(from) + (Color.red(to) - Color.red(from)) * f);
        int g = (int) (Color.green(from) + (Color.green(to) - Color.green(from)) * f);
        int b = (int) (Color.blue(from) + (Color.blue(to) - Color.blue(from)) * f);
        return Color.argb(a, r, g, b);
    }

    /** 根据底色亮度选择黑或白前景，主题色再亮也能保证按钮文字可读。 */
    public static int onColor(int bg) {
        double lum = (0.299 * Color.red(bg) + 0.587 * Color.green(bg) + 0.114 * Color.blue(bg)) / 255.0;
        return lum > 0.62 ? 0xFF101418 : 0xFFFFFFFF;
    }

    public static TextView text(Context c, CharSequence s, float sizeSp, int color) {
        TextView tv = new TextView(c);
        tv.setText(s);
        tv.setTextSize(sizeSp);
        tv.setTextColor(color);
        return tv;
    }

    public static void padding(View v, int l, int t, int r, int b) {
        v.setPadding(dp(v.getContext(), l), dp(v.getContext(), t),
                dp(v.getContext(), r), dp(v.getContext(), b));
    }
}
