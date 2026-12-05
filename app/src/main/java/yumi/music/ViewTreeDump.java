package yumi.music;

import android.app.Activity;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import java.util.Locale;

/**
 * v290 页面结构摘要：给 AI 诊断包用，替代截图。
 *
 * 只记录可见控件的 id、类型、位置尺寸、文字色、背景类型、选中标记和截断文字，
 * 不生成、不保存 PNG；上传的是结构化文本，主 Agent 可以直接读。
 */
public class ViewTreeDump {

    public static String dump(Activity a, View root, int maxViews, int maxChars) {
        if (a == null || root == null) return "";
        StringBuilder sb = new StringBuilder();
        int[] count = new int[]{0};
        walk(a, root, 0, count, maxViews, maxChars, sb);
        return sb.toString();
    }

    private static boolean walk(Activity a, View v, int depth, int[] count,
                                int maxViews, int maxChars, StringBuilder sb) {
        if (v == null || v.getVisibility() != View.VISIBLE) return true;
        if (count[0] >= maxViews || sb.length() >= maxChars) return false;
        count[0]++;
        for (int i = 0; i < depth && i < 8; i++) sb.append("  ");
        sb.append(name(a, v)).append(" [").append(v.getLeft()).append(",")
                .append(v.getTop()).append(",").append(v.getWidth()).append("×")
                .append(v.getHeight()).append("]");
        if (v.getAlpha() < 0.99f) {
            sb.append(" alpha=").append(String.format(Locale.US, "%.2f", v.getAlpha()));
        }
        if ("segOn".equals(String.valueOf(v.getTag()))) sb.append(" tag=segOn");
        if (v instanceof TextView) {
            TextView t = (TextView) v;
            sb.append(" textColor=").append(hex(t.getCurrentTextColor()));
            CharSequence cs = t.getText();
            if (cs != null) {
                String text = cs.toString().replace('\n', ' ').trim();
                if (text.length() > 0) {
                    if (text.length() > 48) text = text.substring(0, 48) + "…";
                    sb.append(" text=\"").append(text).append("\"");
                }
            }
        }
        Drawable bg = null;
        try { bg = v.getBackground(); } catch (Throwable ignored) { }
        if (bg != null) {
            sb.append(" bg=").append(bg.getClass().getSimpleName());
        }
        sb.append("\n");
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                if (!walk(a, g.getChildAt(i), depth + 1, count,
                        maxViews, maxChars, sb)) break;
            }
        }
        return sb.length() < maxChars;
    }

    private static String name(Activity a, View v) {
        String label = "";
        try {
            int id = v.getId();
            if (id != -1) label = a.getResources().getResourceEntryName(id);
        } catch (Throwable ignored) { }
        if (label.length() == 0) label = v.getClass().getSimpleName();
        return label;
    }

    private static String hex(int c) {
        return String.format(Locale.US, "#%08X", c);
    }
}
