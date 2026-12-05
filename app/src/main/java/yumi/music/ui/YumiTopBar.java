package yumi.music.ui;

import android.content.Context;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 统一顶栏：返回 / 标题 / 副标题 / 右侧操作，底部 1dp 分隔线。 */
public class YumiTopBar extends LinearLayout {

    private final YumiButton back;
    private final TextView title;
    private final TextView subtitle;
    private final LinearLayout actions;
    private final View divider;

    public YumiTopBar(Context c) {
        super(c);
        setOrientation(VERTICAL);
        setBackgroundColor(android.graphics.Color.TRANSPARENT);

        LinearLayout bar = new LinearLayout(c);
        bar.setOrientation(HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        Ui.padding(bar, 10, 6, 10, 6);
        addView(bar, new LayoutParams(LayoutParams.MATCH_PARENT, Ui.dp(c, 56)));

        back = new YumiButton(c).setVariant(YumiButton.GHOST).setCompact(true).setLabel("‹");
        back.setTextSize(24);
        back.setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                // 默认行为由 Activity 的返回键处理；没有监听时留给调用方覆盖。
            }
        });
        bar.addView(back, new LayoutParams(Ui.dp(c, 42), Ui.dp(c, 40)));

        LinearLayout words = new LinearLayout(c);
        words.setOrientation(VERTICAL);
        words.setGravity(Gravity.CENTER_VERTICAL);
        LayoutParams wlp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        wlp.leftMargin = Ui.dp(c, 8);
        bar.addView(words, wlp);

        title = new TextView(c);
        title.setTextSize(20);
        title.setTextColor(Ui.textMain(c));
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setSingleLine(true);
        words.addView(title);

        subtitle = new TextView(c);
        subtitle.setTextSize(11);
        subtitle.setTextColor(Ui.textDim(c));
        subtitle.setSingleLine(true);
        subtitle.setVisibility(View.GONE);
        words.addView(subtitle);

        actions = new LinearLayout(c);
        actions.setOrientation(HORIZONTAL);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        bar.addView(actions, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));

        divider = new View(c);
        divider.setBackgroundColor(Ui.divider(c));
        addView(divider, new LayoutParams(LayoutParams.MATCH_PARENT, 1));
    }

    public YumiTopBar setTitle(CharSequence s) {
        title.setText(s);
        return this;
    }

    public YumiTopBar setSubtitle(CharSequence s) {
        subtitle.setText(s);
        subtitle.setVisibility(s != null && s.length() > 0 ? View.VISIBLE : View.GONE);
        return this;
    }

    public YumiTopBar setOnBack(OnClickListener l) {
        back.setOnClickListener(l);
        return this;
    }

    public YumiTopBar setBackVisible(boolean visible) {
        back.setVisibility(visible ? View.VISIBLE : View.GONE);
        return this;
    }

    public YumiButton addAction(CharSequence s, OnClickListener l) {
        YumiButton b = new YumiButton(getContext()).setVariant(YumiButton.GHOST).setCompact(true)
                .setLabel(s);
        b.setOnClickListener(l);
        actions.addView(b);
        return b;
    }

    public void setDividerVisible(boolean visible) {
        divider.setVisibility(visible ? View.VISIBLE : View.GONE);
    }
}
