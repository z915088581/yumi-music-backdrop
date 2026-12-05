package yumi.music.adapter;

import android.graphics.Color;
import android.text.Layout;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.style.ClickableSpan;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * v392：合作歌手逐个可点。
 *
 * 之前歌手名整串挂一个 OnClickListener，遇到“A、B”只能进第一个歌手。
 * 这里把整串拆成多个歌手，每个名字一个 ClickableSpan，并用自定义触摸判定
 * 区分“点名字”和“滑列表”：点中名字才算点击，没点中名字时把事件还给 ListView。
 * 同时不再给歌手名加胶囊/箭头，视觉上比歌名轻。
 */
public final class ArtistSpans {

    public interface OnArtistClick {
        void onArtist(String name);
    }

    private ArtistSpans() {
    }

    /** 拆合作歌手：支持“、”“，”“,”“;”“；”“&”“|”以及“/”。 */
    public static List<String> split(String raw) {
        List<String> out = new ArrayList<String>();
        if (raw == null) return out;
        String s = raw.trim();
        if (s.length() == 0) return out;
        String[] parts = s.split("\\s*(?:、|，|,|;|；|&|\\|)\\s*|\\s*[/／]\\s*|(?i)\\s+(?:feat\\.?|ft\\.?|featuring)\\s+");
        for (int i = 0; i < parts.length; i++) {
            String p = parts[i] == null ? "" : parts[i].trim();
            if (p.length() == 0) continue;
            if (!out.contains(p)) out.add(p);
        }
        return out;
    }

    /** 生成带每个歌手点击区的 Spannable。没有可点歌手时退化为普通文本。 */
    public static CharSequence build(String raw, int linkColor, OnArtistClick cb) {
        List<String> names = split(raw);
        if (names.size() == 0) return raw == null ? "" : raw;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < names.size(); i++) {
            if (i > 0) sb.append(" / ");
            sb.append(names.get(i));
        }
        SpannableString sp = new SpannableString(sb.toString());
        int pos = 0;
        for (int i = 0; i < names.size(); i++) {
            if (i > 0) pos += 3;
            String name = names.get(i);
            int end = pos + name.length();
            sp.setSpan(new ArtistSpan(name, linkColor, cb), pos, end,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            pos = end;
        }
        return sp;
    }

    /** 给 TextView 装触摸判定；只需在创建 Holder 时调一次。 */
    public static void attach(final TextView tv) {
        if (tv == null) return;
        tv.setOnClickListener(null);
        tv.setClickable(false);
        tv.setFocusable(false);
        tv.setLongClickable(false);
        tv.setOnTouchListener(new View.OnTouchListener() {
            private float downX;
            private float downY;
            private ArtistSpan pressed;
            private final int slop = ViewConfiguration.get(tv.getContext()).getScaledTouchSlop();

            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = e.getX();
                        downY = e.getY();
                        pressed = findSpan((TextView) v, downX, downY);
                        if (pressed == null) return false;
                        v.setPressed(true);
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        if (pressed == null) return false;
                        if (Math.abs(e.getX() - downX) > slop
                                || Math.abs(e.getY() - downY) > slop) {
                            pressed = null;
                            v.setPressed(false);
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (pressed == null) return false;
                        ArtistSpan up = findSpan((TextView) v, e.getX(), e.getY());
                        if (up == pressed) {
                            v.setPressed(false);
                            try { pressed.onClick(v); } catch (Throwable ignored) { }
                        }
                        pressed = null;
                        v.setPressed(false);
                        return true;
                    case MotionEvent.ACTION_CANCEL:
                        pressed = null;
                        v.setPressed(false);
                        return true;
                }
                return false;
            }
        });
    }

    /** 按坐标找当前字符上的 ArtistSpan；找不到返回 null，让父列表处理滚动。 */
    private static ArtistSpan findSpan(TextView tv, float x, float y) {
        CharSequence text = tv.getText();
        if (!(text instanceof Spanned)) return null;
        Layout layout = tv.getLayout();
        if (layout == null || layout.getLineCount() == 0) return null;
        int line = layout.getLineForVertical((int) y);
        int offset = layout.getOffsetForHorizontal(line, x);
        Spanned sp = (Spanned) text;
        ArtistSpan[] spans = sp.getSpans(offset, offset, ArtistSpan.class);
        if (spans.length == 0 && offset > 0) {
            spans = sp.getSpans(offset - 1, offset - 1, ArtistSpan.class);
        }
        if (spans.length == 0) return null;
        ArtistSpan s = spans[0];
        int start = sp.getSpanStart(s);
        int end = sp.getSpanEnd(s);
        if (offset < start - 1 || offset > end + 1) return null;
        // 居中的大播放页歌手是 match_parent，点空白处不能误判成名字；
        // 只有横向落在名字字形范围内才算命中。
        float sx = layout.getPrimaryHorizontal(start);
        float ex = layout.getPrimaryHorizontal(end);
        float left = Math.min(sx, ex);
        float right = Math.max(sx, ex);
        int slop = ViewConfiguration.get(tv.getContext()).getScaledTouchSlop();
        if (x < left - slop || x > right + slop) return null;
        return s;
    }

    private static final class ArtistSpan extends ClickableSpan {
        private final String name;
        private final int color;
        private final OnArtistClick cb;

        ArtistSpan(String name, int color, OnArtistClick cb) {
            this.name = name;
            this.color = color;
            this.cb = cb;
        }

        @Override
        public void updateDrawState(TextPaint ds) {
            ds.setColor(color);
            ds.setUnderlineText(false);
            ds.setFakeBoldText(false);
        }

        @Override
        public void onClick(View widget) {
            if (cb != null && name != null && name.length() > 0) cb.onArtist(name);
        }
    }
}
