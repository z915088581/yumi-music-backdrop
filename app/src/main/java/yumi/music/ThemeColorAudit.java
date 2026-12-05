package yumi.music;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * v289 主题色审计：专门查“该跟主题色但还在用旧色”的残留。
 *
 * 和 v288 的 UI 显示自检分开：
 * - UI 显示自检查布局/白屏/裁切/对比度；
 * - 这里只查颜色：文字、背景、图标里是否还留着旧主题色（青绿/绿/蓝/黄/红/紫）。
 *
 * 不靠截图猜整体色调，而是遍历当前可见控件，读取文字色和 drawable 的实际颜色；
 * 照片/封面等大位图会被跳过，避免把图片里碰巧的青绿色误报成主题色。
 * 纯原生、API 17 可用，只在主线程访问 View。
 */
public class ThemeColorAudit {

    public static class Result {
        public int errors;
        public int warnings;
        public boolean skipped;
        public final List<String> issues = new ArrayList<String>();
        public String summary = "";
    }

    public interface Callback {
        void onDone(Result result);
    }

    private static final int MAX_ISSUES = 120;
    private static final int MAX_VIEWS = 800;
    private static final int SAMPLE = 24;
    private static final int MIN_OPAQUE = 8;
    private static final int MIN_STALE = 8;
    private static final int STALE_PERCENT = 55;

    public static void run(final Activity activity, final View root,
                           final int accent, final String scene, final Callback callback) {
        if (activity == null) return;
        activity.runOnUiThread(new Runnable() {
            public void run() {
                Result r = new Result();
                try {
                    audit(activity, root, accent, scene, r);
                } catch (Throwable t) {
                    r.errors++;
                    r.issues.add("[异常] 主题色审计执行失败：" + t.getClass().getSimpleName());
                    IssueMonitor.report("主题色", "主题色审计执行失败", t, IssueMonitor.SEV_ERROR);
                }
                r.summary = r.skipped
                        ? "主题色审计：页面未完成布局，已跳过"
                        : "主题色审计：" + r.errors + " 项旧色残留"
                        + (r.warnings > 0 ? " / " + r.warnings + " 项提醒" : "");
                if (callback != null) callback.onDone(r);
            }
        });
    }

    private static void audit(Activity a, View root, int accent, String scene, Result r) {
        if (root == null || root.getWidth() <= 0 || root.getHeight() <= 0) {
            r.skipped = true;
            return;
        }
        int[] count = new int[]{0};
        scan(a, root, accent, count, r);
        if (count[0] >= MAX_VIEWS) {
            r.warnings++;
            r.issues.add("[提醒] 页面控件超过 " + MAX_VIEWS + " 个，只检查了前 " + MAX_VIEWS + " 个");
        }
    }

    private static void scan(Activity a, View v, int accent, int[] count, Result r) {
        if (v == null || v.getVisibility() != View.VISIBLE) return;
        if (count[0] >= MAX_VIEWS) return;
        count[0]++;
        // v295：整块页面/浮层停在 alpha=0 时，颜色其实没有显示出来。
        // 以前直接 return，会把“整页透明”误判成 0 项旧色残留。
        if (v.getAlpha() <= 0.01f) {
            if (v instanceof ViewGroup && v.getWidth() > dp(a, 180)
                    && v.getHeight() > dp(a, 180)) {
                add(r, true, "整块区域透明，主题色没有显示：" + name(a, v));
            }
            return;
        }

        // 主题色选择器里的六个色块本来就要同时显示六种主题色，不能当旧色报
        if (AccentSkin.TAG_ACCENT_SWATCH.equals(v.getTag())) return;
        // 头像预设色是用户选的独立颜色，不是“旧主题色残留”
        if ("yumi_avatar".equals(String.valueOf(v.getTag()))) return;

        // 文字色：旧主题色残留在 TextView 上最常见
        if (v instanceof TextView) {
            TextView t = (TextView) v;
            CharSequence cs = t.getText();
            if (cs != null && cs.toString().trim().length() > 0) {
                int tc = t.getCurrentTextColor();
                if (Color.alpha(tc) >= 0x20 && AccentSkin.isStaleThemeColor(tc, accent)) {
                    add(r, true, "文字仍是旧主题色 " + hex(tc) + "：" + name(a, v)
                            + "（当前 " + hex(accent) + "）");
                }
            }
            Drawable[] compounds = null;
            try { compounds = t.getCompoundDrawables(); } catch (Throwable ignored) { }
            if (compounds != null) {
                for (Drawable d : compounds) {
                    if (d == null) continue;
                    checkDrawable(a, v, d, accent, r, "文字旁图标", false);
                }
            }
        }

        // 背景：照片/封面大图跳过；色块、描边、渐变、状态底都检查
        Drawable bg = null;
        try { bg = v.getBackground(); } catch (Throwable ignored) { }
        // v295：标记为 segOn 的选中态，文字必须用当前主题色，或者底色本身是主题色。
        // 不能只判断“旧色系”，否则灰色/白色/红色硬编码选中态会漏掉。
        if (v instanceof TextView && "segOn".equals(String.valueOf(v.getTag()))) {
            int tc = ((TextView) v).getCurrentTextColor();
            if (Color.alpha(tc) >= 0x20
                    && !AccentSkin.matchesCurrentAccent(tc, accent)
                    && !drawableHasTheme(a, bg)) {
                add(r, true, "选中态文字没有跟当前主题色 " + hex(tc)
                        + "：" + name(a, v) + "（当前 " + hex(accent) + "）");
            }
        }
        checkDrawable(a, v, bg, accent, r, "背景", true);

        // 图标：只查小图，封面/专辑图不查，避免把图片里的青绿色误判
        if (v instanceof ImageView) {
            Drawable d = null;
            try { d = ((ImageView) v).getDrawable(); } catch (Throwable ignored) { }
            checkDrawable(a, v, d, accent, r, "图标", true);
        }

        // 进度条：已播放段通常是主题色
        if (v instanceof ProgressBar) {
            ProgressBar pb = (ProgressBar) v;
            try {
                if (!pb.isIndeterminate()) {
                    checkDrawable(a, v, pb.getProgressDrawable(), accent, r, "进度条", false);
                }
            } catch (Throwable ignored) { }
        }

        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                scan(a, g.getChildAt(i), accent, count, r);
            }
        }
    }

    /** 采样背景里是否含当前主题色；用于区分“白字+主题色底”和“白字+非主题底” */
    private static boolean drawableHasTheme(Activity a, Drawable d) {
        if (d == null) return false;
        Bitmap bm = null;
        try {
            bm = Bitmap.createBitmap(SAMPLE, SAMPLE, Bitmap.Config.ARGB_8888);
            Canvas cv = new Canvas(bm);
            Rect old = new Rect();
            d.copyBounds(old);
            d.setBounds(0, 0, SAMPLE, SAMPLE);
            d.draw(cv);
            d.setBounds(old);
            int hit = 0;
            for (int y = 0; y < SAMPLE; y++) {
                for (int x = 0; x < SAMPLE; x++) {
                    int p = bm.getPixel(x, y);
                    if (Color.alpha(p) >= 0x40 && AccentSkin.isThemeAccentColor(p)) hit++;
                }
            }
            return hit >= MIN_OPAQUE;
        } catch (Throwable ignored) {
            return false;
        } finally {
            if (bm != null) bm.recycle();
        }
    }

    /**
     * 把一个 drawable 画到 24×24 的小图上，统计其中有多少像素是主题色、多少是旧主题色。
     * 只有“主题色像素里绝大多数都是旧色”才报，避免深色玻璃底 + 主题色描边这种正常控件误报。
     */
    private static void checkDrawable(Activity a, View v, Drawable d, int accent,
                                      Result r, String kind, boolean skipPhoto) {
        if (d == null) return;
        try {
            // v393：整页背景常是 LayerDrawable[壁纸位图 + 半透明遮罩]。
            // 旧逻辑只跳 BitmapDrawable，壁纸棕色会被缩成 24×24 反复报旧黄色。
            if (skipPhoto && hasLargeBitmap(d, a)) return;
            Rect old = new Rect();
            d.copyBounds(old);
            Bitmap bm = Bitmap.createBitmap(SAMPLE, SAMPLE, Bitmap.Config.ARGB_8888);
            Canvas cv = new Canvas(bm);
            d.setBounds(0, 0, SAMPLE, SAMPLE);
            d.draw(cv);
            d.setBounds(old);

            int opaque = 0, theme = 0, stale = 0;
            long sr = 0, sg = 0, sb = 0;
            for (int y = 0; y < SAMPLE; y++) {
                for (int x = 0; x < SAMPLE; x++) {
                    int p = bm.getPixel(x, y);
                    // v295：选中底、描边、导航底色经常是 10%～20% 透明度的 accent，
                    // 原来 alpha<0x40 全部跳过，旧主题色底根本进不了统计。
                    // 这里放宽到 alpha>=0x10，颜色分量仍按原 RGB 比较。
                    if (Color.alpha(p) < 0x10) continue;
                    opaque++;
                    if (!AccentSkin.isThemeAccentColor(p)) continue;
                    theme++;
                    if (AccentSkin.isStaleThemeColor(p, accent)) {
                        stale++;
                        sr += Color.red(p); sg += Color.green(p); sb += Color.blue(p);
                    }
                }
            }
            bm.recycle();
            if (opaque < MIN_OPAQUE || theme < MIN_OPAQUE || stale < MIN_STALE) return;
            if (stale * 100 / theme < STALE_PERCENT) return;

            int avg = Color.rgb((int) (sr / stale), (int) (sg / stale), (int) (sb / stale));
            add(r, true, kind + "仍是旧主题色 " + hex(avg) + "：" + name(a, v)
                    + "（当前 " + hex(accent) + "）");
        } catch (Throwable ignored) {
            // 单个 drawable 采样失败不能影响整页审计
        }
    }

    private static boolean hasLargeBitmap(Drawable d, Activity a) {
        if (d == null) return false;
        if (d instanceof BitmapDrawable) {
            Bitmap src = ((BitmapDrawable) d).getBitmap();
            return src != null && (src.getWidth() > dp(a, 96) || src.getHeight() > dp(a, 96));
        }
        if (d instanceof LayerDrawable) {
            LayerDrawable ld = (LayerDrawable) d;
            for (int i = 0; i < ld.getNumberOfLayers(); i++) {
                if (hasLargeBitmap(ld.getDrawable(i), a)) return true;
            }
        }
        return false;
    }

    private static void add(Result r, boolean error, String msg) {
        if (r.issues.size() >= MAX_ISSUES) return;
        if (error) r.errors++; else r.warnings++;
        r.issues.add((error ? "[异常] " : "[提醒] ") + msg);
    }

    private static String hex(int c) {
        return String.format(Locale.US, "#%06X", c & 0xFFFFFF);
    }

    private static String name(android.content.Context c, View v) {
        String label = "";
        try {
            int id = v.getId();
            if (id != -1) label = c.getResources().getResourceEntryName(id);
        } catch (Throwable ignored) { }
        if (label.length() == 0) label = v.getClass().getSimpleName();
        if ("segOn".equals(String.valueOf(v.getTag()))) label += "（选中态）";
        return label;
    }

    private static int dp(android.content.Context c, int v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }
}
