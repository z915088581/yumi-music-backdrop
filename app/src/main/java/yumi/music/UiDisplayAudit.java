package yumi.music;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Environment;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * v288 UI 显示自检：不靠点击，直接检查当前屏幕的布局与渲染结果。
 * 能查：控件零尺寸、LinearLayout 子控件重叠、图片按钮无图、文字透明、
 * 文字被固定高度裁切、页面大面积纯色（白屏/内容未加载）、文字与背景对比度过低。
 * 同时可保存当前页面 PNG 到 /sdcard/YUMI/，方便把真实画面发回来复核。
 *
 * 纯原生、API 17 可用；只在主线程遍历和 draw，避免跨线程 View 访问。
 */
public class UiDisplayAudit {

    public static class Result {
        public int errors;
        public int warnings;
        public final List<String> issues = new ArrayList<String>();
        public String screenshot = "";
        public String summary = "";
    }

    public interface Callback {
        void onDone(Result result);
    }

    private static final int MAX_ISSUES = 120;
    private static final int MAX_VIEWS = 800;

    public static void run(final Activity activity, final View root,
                           final String scene, final boolean saveShot,
                           final Callback callback) {
        if (activity == null) return;
        activity.runOnUiThread(new Runnable() {
            public void run() {
                Result r = new Result();
                try {
                    audit(activity, root, scene, saveShot, r);
                } catch (Throwable t) {
                    r.errors++;
                    r.issues.add("[异常] UI 显示自检执行失败：" + t.getClass().getSimpleName());
                    IssueMonitor.report("UI显示", "UI 显示自检执行失败", t, IssueMonitor.SEV_ERROR);
                }
                r.summary = "UI 显示自检：" + r.errors + " 项异常 / " + r.warnings + " 项提醒";
                if (!r.screenshot.isEmpty()) r.summary += " · 截图已保存";
                if (callback != null) callback.onDone(r);
            }
        });
    }

    private static void audit(Activity a, View root, String scene,
                              boolean saveShot, Result r) {
        if (root == null || root.getWidth() <= 0 || root.getHeight() <= 0) {
            r.errors++;
            r.issues.add("[异常] 当前页面没有完成布局，无法检查（" + scene + "）");
            return;
        }
        List<TextView> texts = new ArrayList<TextView>();
        int[] count = new int[]{0};
        scan(a, root, texts, count, r);
        if (count[0] >= MAX_VIEWS) {
            r.warnings++;
            r.issues.add("[提醒] 页面控件超过 " + MAX_VIEWS + " 个，只检查了前 " + MAX_VIEWS + " 个");
        }
        if (r.issues.size() == 0) {
            // 没有结构问题时仍然截一张图；纯色/对比度分析在下方做
        }

        Bitmap bmp = null;
        try {
            bmp = Bitmap.createBitmap(root.getWidth(), root.getHeight(), Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bmp);
            root.draw(canvas);
        } catch (Throwable t) {
            r.warnings++;
            r.issues.add("[提醒] 页面截图失败：" + t.getClass().getSimpleName());
            bmp = null;
        }
        if (bmp != null) {
            try {
                analyzeBlank(bmp, isOverlayScene(scene), r);
                analyzeContrast(root, bmp, texts, r);
                if (saveShot) r.screenshot = saveShot(a, bmp);
            } catch (Throwable t) {
                r.warnings++;
                r.issues.add("[提醒] 截图分析失败：" + t.getClass().getSimpleName());
            } finally {
                try { bmp.recycle(); } catch (Throwable t) { }
            }
        }
        if (r.issues.size() > MAX_ISSUES) {
            while (r.issues.size() > MAX_ISSUES) r.issues.remove(r.issues.size() - 1);
            r.issues.add("……（问题过多，只显示前 " + MAX_ISSUES + " 条）");
        }
    }

    private static void scan(Activity a, View v, List<TextView> texts,
                             int[] count, Result r) {
        if (v == null || v.getVisibility() != View.VISIBLE) return;
        if (count[0] >= MAX_VIEWS) return;
        count[0]++;
        // 系统状态栏/导航栏背景本来就可能透明，不是 App 页面控件，不能报“页面看不见”
        String sysBar = idName(a, v);
        if ("navigationBarBackground".equals(sysBar)
                || "statusBarBackground".equals(sysBar)) {
            return;
        }
        // v294：整页/根浮层停在 alpha=0 时，文字和按钮逻辑上都“可见”，但实际全透明。
        // 之前只查背景/尺寸，会把这种透明叠层误判为 0 异常。
        if (v.getAlpha() < 0.05f) {
            add(r, true, "控件完全透明，页面看不见：" + idName(a, v));
            return;
        }
        int w = v.getWidth(), h = v.getHeight();
        // 父容器还没完成测量时，ScrollView/LinearLayout 的子控件会暂时全是 0。
        // 这类“父级未测量”的 0 尺寸不能算到每个子控件头上，否则一页会刷出几十条假异常；
        // 只检查父级已经真正布局过的控件。
        boolean laidOutAncestor = ancestorsLaidOut(v);
        if ((w <= 0 || h <= 0) && laidOutAncestor && hasContent(v)) {
            add(r, true, "控件尺寸为 0：" + idName(a, v));
        }
        if (v instanceof ImageView) {
            ImageView iv = (ImageView) v;
            if (iv.isClickable() && iv.getDrawable() == null && w > 0 && h > 0) {
                add(r, false, "图片按钮没有图：" + idName(a, v));
            }
        }
        if (v instanceof TextView) {
            TextView t = (TextView) v;
            CharSequence cs = t.getText();
            if (cs != null && cs.toString().trim().length() > 0) {
                if (Color.alpha(t.getCurrentTextColor()) == 0) {
                    add(r, true, "文字完全透明，内容看不见：" + idName(a, v));
                }
                if (laidOutAncestor && t.getHeight() > 0 && t.getLayout() != null
                        && t.getLayout().getHeight() > t.getHeight() + dp(a, 4)
                        && t.getEllipsize() == null) {
                    add(r, false, "文字被固定高度裁切：" + idName(a, v));
                }
                texts.add(t);
            }
        }
        if (v instanceof LinearLayout) {
            checkLinearOverlap(a, (LinearLayout) v, r);
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                scan(a, g.getChildAt(i), texts, count, r);
            }
        }
    }

    private static void checkLinearOverlap(Activity a, LinearLayout layout, Result r) {
        int dp2 = dp(a, 2);
        View prev = null;
        for (int i = 0; i < layout.getChildCount(); i++) {
            View child = layout.getChildAt(i);
            if (child == null || child.getVisibility() != View.VISIBLE) continue;
            if (child.getWidth() <= 0 || child.getHeight() <= 0) continue;
            if (prev != null) {
                if (layout.getOrientation() == LinearLayout.VERTICAL) {
                    if (prev.getBottom() > child.getTop() + dp2) {
                        add(r, true, "上下控件重叠：" + idName(a, prev) + " / " + idName(a, child));
                    }
                } else {
                    if (prev.getRight() > child.getLeft() + dp2) {
                        add(r, true, "左右控件重叠：" + idName(a, prev) + " / " + idName(a, child));
                    }
                }
            }
            prev = child;
        }
    }

    /** v 的所有 View 祖先是否都已完成测量并且是可见的。 */
    /**
     * v300：检查列表行/播放按钮等 ImageView 的 Bitmap 是否还是旧青绿。
     * 之前 UI 自检只看背景、文字、尺寸，位图图标完全漏检；歌曲行的爱心/加号
     * 又正好是 IconFactory 运行时生成的 Bitmap，所以会漏到用户眼前。
     */
    public static int scanLegacyActionIcons(Activity a, View root, int accent, Result r) {
        if (root == null || isLegacyCyan(accent)) return 0;
        int[] found = new int[]{0};
        scanLegacyIcons(a, root, r, found);
        return found[0];
    }

    private static void scanLegacyIcons(Activity a, View v, Result r, int[] found) {
        if (v == null || v.getVisibility() != View.VISIBLE || found[0] >= 12) return;
        if (v instanceof ImageView) {
            ImageView iv = (ImageView) v;
            String id = idName(a, iv);
            if (isActionIconId(id)) {
                int hits = legacyCyanHits(iv.getDrawable());
                if (hits >= 2) {
                    add(r, true, "图标仍是旧主题色 #2FC6C6：" + id);
                    found[0]++;
                }
            }
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                scanLegacyIcons(a, g.getChildAt(i), r, found);
            }
        }
    }

    private static boolean isActionIconId(String id) {
        return "itemFav".equals(id) || "itemAdd".equals(id)
                || "gridCardPlay".equals(id) || "btnPlay".equals(id)
                || "btnPlayOverlay".equals(id) || "btnSidePlay".equals(id)
                || "btnFav".equals(id) || "btnSideFav".equals(id)
                || "btnMode".equals(id) || "btnPrev".equals(id)
                || "btnNext".equals(id);
    }

    private static int legacyCyanHits(Drawable d) {
        if (d == null) return 0;
        Bitmap bm = null;
        boolean owned = false;
        Rect oldBounds = new Rect();
        try {
            if (d instanceof BitmapDrawable) {
                bm = ((BitmapDrawable) d).getBitmap();
            } else {
                d.copyBounds(oldBounds);
                bm = Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888);
                owned = true;
                Canvas cv = new Canvas(bm);
                d.setBounds(0, 0, 40, 40);
                d.draw(cv);
            }
            if (bm == null) return 0;
            int hits = 0;
            int stepX = Math.max(1, bm.getWidth() / 40);
            int stepY = Math.max(1, bm.getHeight() / 40);
            for (int y = 0; y < bm.getHeight(); y += stepY) {
                for (int x = 0; x < bm.getWidth(); x += stepX) {
                    int c = bm.getPixel(x, y);
                    if (Color.alpha(c) < 0x66) continue;
                    int rr = Color.red(c), gg = Color.green(c), bb = Color.blue(c);
                    if (Math.abs(rr - 47) <= 18 && Math.abs(gg - 198) <= 18
                            && Math.abs(bb - 198) <= 18) {
                        hits++;
                    }
                }
            }
            return hits;
        } catch (Throwable t) {
            return 0;
        } finally {
            if (owned) { try { d.setBounds(oldBounds); } catch (Throwable ignored) { } }
            if (owned && bm != null) {
                try { bm.recycle(); } catch (Throwable t) { }
            }
        }
    }

    private static boolean isLegacyCyan(int c) {
        int rr = (c >> 16) & 0xFF, gg = (c >> 8) & 0xFF, bb = c & 0xFF;
        return Math.abs(rr - 47) <= 12 && Math.abs(gg - 198) <= 12
                && Math.abs(bb - 198) <= 12;
    }

    private static boolean ancestorsLaidOut(View v) {
        android.view.ViewParent p = v == null ? null : v.getParent();
        while (p instanceof View) {
            View pv = (View) p;
            if (pv.getVisibility() != View.VISIBLE) return false;
            if (pv.getWidth() <= 0 || pv.getHeight() <= 0) return false;
            p = pv.getParent();
        }
        return true;
    }

    private static boolean hasContent(View v) {
        if (v instanceof TextView) {
            CharSequence cs = ((TextView) v).getText();
            return cs != null && cs.toString().trim().length() > 0;
        }
        if (v instanceof ImageView) {
            return ((ImageView) v).getDrawable() != null || v.isClickable();
        }
        return v.isClickable();
    }

    private static boolean isOverlayScene(String scene) {
        return "歌词页".equals(scene) || "搜索栏".equals(scene)
                || "播放列表".equals(scene) || "画中画/悬浮窗面板".equals(scene);
    }

    private static void analyzeBlank(Bitmap bmp, boolean overlay, Result r) {
        // 歌词页/搜索栏/播放列表/画中画是全屏暗底覆盖层，正常状态就会有大面积同一底色。
        // 继续按内容页的白屏阈值判定只会制造 94%~98% 的假异常；内容页仍照常检查。
        if (overlay) return;
        int stepX = Math.max(1, bmp.getWidth() / 24);
        int stepY = Math.max(1, bmp.getHeight() / 24);
        int total = 0;
        int[] colors = new int[24 * 24];
        int n = 0;
        for (int y = 0; y < bmp.getHeight(); y += stepY) {
            for (int x = 0; x < bmp.getWidth(); x += stepX) {
                if (n >= colors.length) break;
                colors[n++] = bmp.getPixel(x, y);
                total++;
            }
            if (n >= colors.length) break;
        }
        if (n == 0) return;
        int topColor = 0, topCount = 0;
        for (int i = 0; i < n; i++) {
            int c = colors[i];
            int same = 0;
            for (int j = 0; j < n; j++) {
                if (colors[j] == c) same++;
            }
            if (same > topCount) { topCount = same; topColor = c; }
        }
        int pct = topCount * 100 / n;
        if (pct >= 98) {
            add(r, true, "页面 " + pct + "% 为同一颜色，疑似白屏/内容未加载（#"
                    + String.format("%06X", topColor & 0xFFFFFF) + "）");
        } else if (pct >= 95) {
            add(r, false, "页面 " + pct + "% 为同一颜色，可能内容未铺满（#"
                    + String.format("%06X", topColor & 0xFFFFFF) + "）");
        }
    }

    private static void analyzeContrast(View root, Bitmap bmp, List<TextView> texts, Result r) {
        int[] rootLoc = new int[2];
        root.getLocationOnScreen(rootLoc);
        int checked = 0;
        for (int i = 0; i < texts.size(); i++) {
            TextView t = texts.get(i);
            if (t == null || t.getVisibility() != View.VISIBLE) continue;
            int tc = t.getCurrentTextColor();
            if (Color.alpha(tc) < 0x99) continue; // 禁用/弱化文字是设计选择，不报
            int w = t.getWidth(), h = t.getHeight();
            if (w < dp(t.getContext(), 8) || h < dp(t.getContext(), 8)) continue;
            int[] loc = new int[2];
            t.getLocationOnScreen(loc);
            int x = loc[0] - rootLoc[0], y = loc[1] - rootLoc[1];
            if (x < 0 || y < 0 || x + w > bmp.getWidth() || y + h > bmp.getHeight()) continue;
            // v301：原来取文字框四个角的内侧点，正好会采到文字笔画本身，
            // 白字被当成“白底”，于是一堆正常控件被报成 1.1:1。
            // 改为统计文字框内的主色（排除与文字色接近的像素），用真正占比最高的背景色判定。
            int dominant = dominantColor(bmp, x, y, w, h, tc);
            if (dominant == 0) continue;
            double textL = lum(tc);
            double l = lum(dominant);
            double worst = (Math.max(textL, l) + 0.05) / (Math.min(textL, l) + 0.05);
            if (worst < 1.35 && checked < 6) {
                add(r, false, "文字与背景对比度低（" + String.format("%.1f", worst)
                        + ":1）：" + idName(t.getContext(), t));
                checked++;
            }
        }
    }

    /** 文字框内真正占比最高的背景色；文字笔画像素会被排除。 */
    private static int dominantColor(Bitmap bmp, int x, int y, int w, int h, int textColor) {
        int step = Math.max(1, Math.min(w, h) / 18);
        int[] colors = new int[256];
        int[] counts = new int[256];
        int n = 0;
        for (int yy = y + 1; yy < y + h - 1; yy += step) {
            for (int xx = x + 1; xx < x + w - 1; xx += step) {
                int c = bmp.getPixel(xx, yy);
                if (Color.alpha(c) < 0x80) continue;
                if (colorNear(c, textColor, 70)) continue;
                int key = ((c >> 16 & 0xFF) / 16) << 8
                        | ((c >> 8 & 0xFF) / 16) << 4
                        | ((c & 0xFF) / 16);
                int idx = -1;
                for (int i = 0; i < n; i++) {
                    if (colors[i] == key) { idx = i; break; }
                }
                if (idx < 0 && n < colors.length) { idx = n; colors[n++] = key; }
                if (idx >= 0) counts[idx]++;
            }
        }
        int best = -1, bestCount = 0, total = 0;
        for (int i = 0; i < n; i++) {
            total += counts[i];
            if (counts[i] > bestCount) { bestCount = counts[i]; best = i; }
        }
        if (best < 0 || total < 8 || bestCount * 100 / total < 55) return 0;
        int r = (colors[best] >> 8 & 0xF) * 16 + 8;
        int g = (colors[best] >> 4 & 0xF) * 16 + 8;
        int b = (colors[best] & 0xF) * 16 + 8;
        return Color.rgb(r, g, b);
    }

    private static boolean colorNear(int a, int b, int tol) {
        return Math.abs(Color.red(a) - Color.red(b)) <= tol
                && Math.abs(Color.green(a) - Color.green(b)) <= tol
                && Math.abs(Color.blue(a) - Color.blue(b)) <= tol;
    }

    private static int sample(Bitmap bmp, int x, int y) {
        int r = 0, g = 0, b = 0, n = 0;
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                int px = Math.max(0, Math.min(bmp.getWidth() - 1, x + dx));
                int py = Math.max(0, Math.min(bmp.getHeight() - 1, y + dy));
                int c = bmp.getPixel(px, py);
                r += Color.red(c); g += Color.green(c); b += Color.blue(c); n++;
            }
        }
        return Color.rgb(r / n, g / n, b / n);
    }

    private static double lum(int color) {
        return 0.2126 * channel(Color.red(color))
                + 0.7152 * channel(Color.green(color))
                + 0.0722 * channel(Color.blue(color));
    }

    private static double channel(int v) {
        double c = v / 255.0;
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    private static String saveShot(Activity a, Bitmap bmp) {
        String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        File dir = new File(Environment.getExternalStorageDirectory(), "YUMI");
        if (!dir.exists()) dir.mkdirs();
        File f = new File(dir, "ui_audit_" + stamp + ".png");
        try {
            FileOutputStream fos = new FileOutputStream(f);
            bmp.compress(Bitmap.CompressFormat.PNG, 92, fos);
            fos.close();
            if (f.exists() && f.length() > 0) {
                cleanup(dir);
                return f.getAbsolutePath();
            }
        } catch (Throwable t) { }
        try {
            File fallback = new File(a.getFilesDir(), "ui_audit_" + stamp + ".png");
            FileOutputStream fos = new FileOutputStream(fallback);
            bmp.compress(Bitmap.CompressFormat.PNG, 92, fos);
            fos.close();
            return fallback.getAbsolutePath();
        } catch (Throwable t) {
            return "";
        }
    }

    private static void cleanup(File dir) {
        try {
            File[] all = dir.listFiles();
            if (all == null) return;
            List<File> shots = new ArrayList<File>();
            for (File f : all) {
                if (f != null && f.getName().startsWith("ui_audit_")
                        && f.getName().endsWith(".png")) shots.add(f);
            }
            if (shots.size() <= 8) return;
            File[] files = shots.toArray(new File[shots.size()]);
            java.util.Arrays.sort(files, new java.util.Comparator<File>() {
                public int compare(File x, File y) {
                    return x.lastModified() == y.lastModified() ? 0
                            : (x.lastModified() < y.lastModified() ? -1 : 1);
                }
            });
            for (int i = 0; i < files.length - 8; i++) files[i].delete();
        } catch (Throwable t) { }
    }

    private static void add(Result r, boolean error, String msg) {
        if (error) r.errors++; else r.warnings++;
        if (r.issues.size() < MAX_ISSUES + 2) r.issues.add((error ? "[异常] " : "[提醒] ") + msg);
    }

    private static String idName(android.content.Context c, View v) {
        try {
            int id = v.getId();
            if (id != -1) return c.getResources().getResourceEntryName(id);
        } catch (Throwable t) { }
        return v.getClass().getSimpleName();
    }

    private static int dp(android.content.Context c, int v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }
}
