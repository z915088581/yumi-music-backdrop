package yumi.music;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * v393 UI 审美审计：在一键全检的每一页跑一次，给出可执行的“哪里不好看”清单。
 *
 * 不靠主观打分，只查能量化的硬指标：
 *  - 点击目标尺寸（<36dp 记异常，<44dp 记提醒）
 *  - 同级控件间距是否统一、左边缘是否对齐
 *  - 字号层级是否过多、正文是否过小
 *  - 圆角是否在同一页出现过多规格
 *  - 是否还在用位图图标（项目规范优先 SVG）
 *  - “应跟随主题色”的按钮/选中态是否真的跟了当前 accent
 *
 * 主题色跟随是重点：会明确输出「[主题色未跟随] 页面｜控件 id｜类型｜当前色/期望色」，
 * 一键全检报告里可直接定位到按钮，不再只报整页旧色。
 */
public class UiAestheticAudit {

    public static class Result {
        public int errors;
        public int warnings;
        public int score = 100;
        public final List<String> issues = new ArrayList<String>();
        public String summary = "";
    }

    public interface Callback {
        void onDone(Result result);
    }

    private static final int MAX_VIEWS = 900;
    private static final int MAX_ISSUES = 80;
    private static final int MAX_ICON_WARN = 4;

    public static void run(final Activity activity, final View root,
                           final int accent, final String scene,
                           final Callback callback) {
        if (activity == null) return;
        activity.runOnUiThread(new Runnable() {
            public void run() {
                Result r = new Result();
                try {
                    audit(activity, root, accent, scene, r);
                } catch (Throwable t) {
                    r.errors++;
                    r.issues.add("[异常] UI 审美审计执行失败：" + t.getClass().getSimpleName());
                }
                r.score = Math.max(0, 100 - r.errors * 8 - r.warnings * 2);
                r.summary = "UI 审美审计：" + r.score + " 分 · "
                        + r.errors + " 项需处理 / " + r.warnings + " 项提醒";
                if (callback != null) callback.onDone(r);
            }
        });
    }

    private static void audit(Activity a, View root, int accent, String scene, Result r) {
        if (root == null || root.getWidth() <= 0 || root.getHeight() <= 0) {
            r.warnings++;
            r.issues.add("[提醒] 页面未完成布局，审美审计跳过");
            return;
        }
        Stats st = new Stats();
        scan(a, root, accent, st, r, 0);
        finishTypography(a, st, r);
        finishRadius(st, r);
        if (st.views >= MAX_VIEWS) {
            r.warnings++;
            r.issues.add("[提醒] 页面控件超过 " + MAX_VIEWS + " 个，只检查了前 " + MAX_VIEWS + " 个");
        }
    }

    private static class Stats {
        int views;
        final Set<Integer> textSizes = new HashSet<Integer>();
        final Set<Integer> radii = new HashSet<Integer>();
        int textCount;
        int iconWarn;
        int spacingWarn;
        int alignWarn;
    }

    private static void scan(Activity a, View v, int accent, Stats st, Result r, int depth) {
        if (v == null || v.getVisibility() != View.VISIBLE) return;
        if (st.views >= MAX_VIEWS) return;
        st.views++;

        int w = v.getWidth(), h = v.getHeight();
        boolean laidOut = ancestorsLaidOut(v);
        boolean clickable = v.isClickable() || hasClickListener(v);

        // 1) 点击目标尺寸：只查已经完成布局的可点击控件
        if (clickable && laidOut && w > 0 && h > 0) {
            int minDp = Math.round(Math.min(w, h) / a.getResources().getDisplayMetrics().density);
            if (minDp < 36) {
                add(r, true, "点击目标过小 " + minDp + "dp（建议 ≥44dp）：" + name(a, v));
            } else if (minDp < 44) {
                add(r, false, "点击目标偏小 " + minDp + "dp（建议 ≥44dp）：" + name(a, v));
            }
        }

        // 2) 文字层级 / 正文过小
        if (v instanceof TextView) {
            TextView t = (TextView) v;
            CharSequence cs = t.getText();
            if (cs != null && cs.toString().trim().length() > 0) {
                st.textCount++;
                st.textSizes.add(Math.round(t.getTextSize()));
                float sp = t.getTextSize() / a.getResources().getDisplayMetrics().scaledDensity;
                if (sp < 10f && cs.length() > 5) {
                    add(r, false, "正文过小 " + String.format(Locale.US, "%.1f", sp)
                            + "sp（建议 ≥11sp）：" + name(a, v));
                }
            }
        }

        // 3) 圆角规格：只收集可点击控件的背景，避免把内容图/封面算进去
        if (clickable && v.getBackground() != null) {
            float radius = cornerRadiusPx(v.getBackground());
            if (radius > 0) st.radii.add(Math.round(radius / a.getResources().getDisplayMetrics().density));
        }

        // 4) 位图图标：项目规范优先 SVG；只提示小尺寸可点击图标
        if (v instanceof ImageView && clickable) {
            Drawable d = ((ImageView) v).getDrawable();
            if (d instanceof BitmapDrawable) {
                Bitmap bm = ((BitmapDrawable) d).getBitmap();
                if (bm != null && Math.max(bm.getWidth(), bm.getHeight())
                        <= dp(a, 96) && st.iconWarn < MAX_ICON_WARN) {
                    st.iconWarn++;
                    add(r, false, "图标仍是位图，建议换 SVG：" + name(a, v));
                }
            }
        }

        // 5) 主题色跟随：把“应该用 accent”的按钮单独标出来
        checkAccentFollow(a, v, accent, clickable, r);

        // 6) 同级间距/对齐：只查简单、非滚动的 LinearLayout，避免列表复用误报
        if (v instanceof LinearLayout && depth < 18 && !inScrollable(v)
                && ((LinearLayout) v).getChildCount() >= 3
                && ((LinearLayout) v).getChildCount() <= 10) {
            checkSpacing(a, (LinearLayout) v, st, r);
        }

        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                scan(a, g.getChildAt(i), accent, st, r, depth + 1);
            }
        }
    }

    private static void checkSpacing(Activity a, LinearLayout box, Stats st, Result r) {
        int vertical = box.getOrientation() == LinearLayout.VERTICAL ? 1 : 0;
        int prevEnd = Integer.MIN_VALUE;
        int minGap = Integer.MAX_VALUE, maxGap = 0, gaps = 0;
        int firstLeft = Integer.MIN_VALUE, minLeft = Integer.MAX_VALUE, maxLeft = 0, lefts = 0;
        for (int i = 0; i < box.getChildCount(); i++) {
            View c = box.getChildAt(i);
            if (c == null || c.getVisibility() != View.VISIBLE
                    || c.getWidth() <= 0 || c.getHeight() <= 0) continue;
            if (vertical == 1) {
                int y = c.getTop();
                if (prevEnd != Integer.MIN_VALUE) {
                    int gap = y - prevEnd;
                    if (gap >= 0) {
                        gaps++;
                        minGap = Math.min(minGap, gap);
                        maxGap = Math.max(maxGap, gap);
                    }
                }
                prevEnd = c.getBottom();
            } else {
                int x = c.getLeft();
                if (prevEnd != Integer.MIN_VALUE) {
                    int gap = x - prevEnd;
                    if (gap >= 0) {
                        gaps++;
                        minGap = Math.min(minGap, gap);
                        maxGap = Math.max(maxGap, gap);
                    }
                }
                prevEnd = c.getRight();
                // 横向行内不比较左边缘，纵向容器才查对齐
            }
            if (c instanceof TextView) {
                lefts++;
                minLeft = Math.min(minLeft, c.getLeft());
                maxLeft = Math.max(maxLeft, c.getLeft());
            }
        }
        if (gaps >= 2) {
            int spread = maxGap - minGap;
            if (spread > dp(a, 10) && st.spacingWarn < 6) {
                st.spacingWarn++;
                add(r, false, "同级间距不统一（" + minGap + "~" + maxGap + "dp）："
                        + name(a, box));
            }
        }
        if (vertical == 1 && lefts >= 3 && maxLeft - minLeft > dp(a, 8) && st.alignWarn < 4) {
            st.alignWarn++;
            add(r, false, "同级文字左边缘未对齐（差 "
                    + Math.round((maxLeft - minLeft) / a.getResources().getDisplayMetrics().density)
                    + "dp）：" + name(a, box));
        }
    }

    private static void finishTypography(Activity a, Stats st, Result r) {
        if (st.textCount >= 12 && st.textSizes.size() > 8) {
            add(r, false, "字号层级过多（" + st.textSizes.size() + " 种，建议 ≤6 种）");
        }
    }

    private static void finishRadius(Stats st, Result r) {
        if (st.radii.size() > 4) {
            add(r, false, "圆角规格过多（" + st.radii.size() + " 种，建议统一 2~3 种）");
        }
    }

    /** 重点：应跟随主题色的按钮/选中态 */
    private static void checkAccentFollow(Activity a, View v, int accent,
                                          boolean clickable, Result r) {
        boolean required = "segOn".equals(String.valueOf(v.getTag()))
                || "accentRequired".equals(String.valueOf(v.getTag()))
                || "yumiAccentRequired".equals(String.valueOf(v.getTag()))
                || (clickable && v.isSelected())
                || (clickable && looksLikeAccentControl(a, v));

        if (!required) return;

        // TextView：文字/背景里出现已知主题色系但不是当前 accent
        if (v instanceof TextView) {
            TextView t = (TextView) v;
            int tc = t.getCurrentTextColor();
            if (Color.alpha(tc) >= 0x20 && AccentSkin.isThemeAccentColor(tc)
                    && !AccentSkin.matchesCurrentAccent(tc, accent)) {
                add(r, true, "[主题色未跟随] " + name(a, v) + "｜文字 " + hex(tc)
                        + "，应为 " + hex(accent));
                return;
            }
            if (v.isSelected() && Color.alpha(tc) >= 0x20
                    && !AccentSkin.matchesCurrentAccent(tc, accent)
                    && !drawableHasAccent(t.getBackground(), accent)) {
                add(r, false, "[主题色未跟随] " + name(a, v) + "｜选中态文字 " + hex(tc)
                        + "，应为 " + hex(accent));
                return;
            }
        }

        // 背景：纯色/圆角矩形背景是旧主题色
        int bgColor = solidBackgroundColor(v.getBackground());
        if (bgColor != 0 && Color.alpha(bgColor) >= 0x20
                && AccentSkin.isThemeAccentColor(bgColor)
                && !AccentSkin.matchesCurrentAccent(bgColor, accent)) {
            add(r, true, "[主题色未跟随] " + name(a, v) + "｜背景 " + hex(bgColor)
                    + "，应为 " + hex(accent));
            return;
        }

        // 图标：采样小图标里的旧主题色
        if (v instanceof ImageView) {
            Drawable d = ((ImageView) v).getDrawable();
            if (d != null && !(d instanceof BitmapDrawable
                    && ((BitmapDrawable) d).getBitmap() != null
                    && Math.max(((BitmapDrawable) d).getBitmap().getWidth(),
                    ((BitmapDrawable) d).getBitmap().getHeight()) > dp(a, 96))) {
                if (drawableHasStaleAccent(d, accent)) {
                    add(r, true, "[主题色未跟随] " + name(a, v) + "｜图标仍是旧主题色");
                }
            }
        }
    }

    /** id/tag 具备“主按钮/选中项”语义的控件才纳入跟随检查，避免把所有白字按钮误报。 */
    private static boolean looksLikeAccentControl(Activity a, View v) {
        String id = name(a, v).toLowerCase(Locale.US);
        return id.contains("tab") || id.contains("nav") || id.contains("seg")
                || id.contains("selected") || id.contains("active")
                || id.contains("primary") || id.contains("accent")
                || id.contains("playbtn") || id.contains("play_btn");
    }

    private static boolean drawableHasAccent(Drawable d, int accent) {
        int[] c = sample(d);
        if (c == null) return false;
        for (int p : c) {
            if (Color.alpha(p) >= 0x30 && AccentSkin.matchesCurrentAccent(p, accent)) return true;
        }
        return false;
    }

    private static boolean drawableHasStaleAccent(Drawable d, int accent) {
        int[] c = sample(d);
        if (c == null) return false;
        int theme = 0, stale = 0;
        for (int p : c) {
            if (Color.alpha(p) < 0x20) continue;
            if (AccentSkin.isThemeAccentColor(p)) {
                theme++;
                if (!AccentSkin.matchesCurrentAccent(p, accent)) stale++;
            }
        }
        return theme >= 8 && stale * 100 / theme >= 55;
    }

    private static int[] sample(Drawable d) {
        if (d == null) return null;
        Bitmap bm = null;
        Rect old = new Rect();
        try {
            d.copyBounds(old);
            bm = Bitmap.createBitmap(24, 24, Bitmap.Config.ARGB_8888);
            Canvas cv = new Canvas(bm);
            d.setBounds(0, 0, 24, 24);
            d.draw(cv);
            int[] out = new int[24 * 24];
            for (int y = 0; y < 24; y++) for (int x = 0; x < 24; x++)
                out[y * 24 + x] = bm.getPixel(x, y);
            return out;
        } catch (Throwable t) {
            return null;
        } finally {
            try { d.setBounds(old); } catch (Throwable ignored) { }
            if (bm != null) bm.recycle();
        }
    }

    private static int solidBackgroundColor(Drawable d) {
        if (d instanceof ColorDrawable) return ((ColorDrawable) d).getColor();
        if (d instanceof GradientDrawable) {
            try {
                java.lang.reflect.Method m = GradientDrawable.class.getMethod("getColor");
                Object c = m.invoke(d);
                if (c instanceof ColorStateList) return ((ColorStateList) c).getDefaultColor();
            } catch (Throwable ignored) { }
        }
        return 0;
    }

    private static float cornerRadiusPx(Drawable d) {
        if (!(d instanceof GradientDrawable)) return 0;
        try {
            java.lang.reflect.Method m = GradientDrawable.class.getMethod("getCornerRadius");
            Object v = m.invoke(d);
            if (v instanceof Float) return (Float) v;
        } catch (Throwable ignored) { }
        return 0;
    }

    private static boolean ancestorsLaidOut(View v) {
        View p = v;
        for (int i = 0; i < 6 && p != null; i++) {
            if (p.getWidth() <= 0 || p.getHeight() <= 0) return false;
            if (!(p.getParent() instanceof View)) break;
            p = (View) p.getParent();
        }
        return true;
    }

    private static boolean inScrollable(View v) {
        View p = v;
        for (int i = 0; i < 6 && p != null; i++) {
            if (p instanceof AbsListView || p instanceof ScrollView
                    || p instanceof GridView || p instanceof ListView) return true;
            if (!(p.getParent() instanceof View)) break;
            p = (View) p.getParent();
        }
        return false;
    }

    @SuppressWarnings("deprecation")
    private static boolean hasClickListener(View v) {
        try {
            return v.hasOnClickListeners();
        } catch (Throwable t) {
            return false;
        }
    }

    private static void add(Result r, boolean error, String msg) {
        if (r.issues.size() >= MAX_ISSUES) return;
        if (error) r.errors++; else r.warnings++;
        r.issues.add((error ? "[异常] " : "[提醒] ") + msg);
    }

    private static int dp(Activity a, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                a.getResources().getDisplayMetrics()));
    }

    private static String hex(int c) {
        return String.format(Locale.US, "#%06X", c & 0xFFFFFF);
    }

    private static String name(Activity a, View v) {
        try {
            int id = v.getId();
            if (id != -1) return a.getResources().getResourceEntryName(id);
        } catch (Throwable ignored) { }
        String tag = String.valueOf(v.getTag());
        if (tag != null && tag.length() > 0 && !"null".equals(tag)) return tag;
        return v.getClass().getSimpleName();
    }
}
