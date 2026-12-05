package yumi.music.ui;

import android.content.Context;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 统一空状态：大图标 / 标题 / 说明 / 可选操作按钮。 */
public class YumiEmptyView extends LinearLayout {

    private final TextView art;
    private final TextView title;
    private final TextView subtitle;
    private final YumiButton action;

    public YumiEmptyView(Context c) {
        super(c);
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER);
        Ui.padding(this, 24, 28, 24, 28);

        art = new TextView(c);
        art.setText("♪");
        art.setTextSize(36);
        art.setTextColor(Ui.accent(c));
        art.setGravity(Gravity.CENTER);
        addView(art);

        title = new TextView(c);
        title.setTextSize(17);
        title.setTextColor(Ui.textMain(c));
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        title.setText("这里还没有内容");
        LayoutParams tlp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        tlp.topMargin = Ui.dp(c, 6);
        addView(title, tlp);

        subtitle = new TextView(c);
        subtitle.setTextSize(12);
        subtitle.setTextColor(Ui.textDim(c));
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setText("换个条件试试，或去搜索喜欢的音乐");
        LayoutParams slp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dp(c, 4);
        addView(subtitle, slp);

        action = new YumiButton(c).setVariant(YumiButton.SECONDARY).setCompact(true)
                .setLabel("去搜索");
        LayoutParams alp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        alp.topMargin = Ui.dp(c, 12);
        addView(action, alp);
    }

    public YumiEmptyView setArt(CharSequence s) {
        art.setText(s);
        return this;
    }

    public YumiEmptyView setTitle(CharSequence s) {
        title.setText(s);
        return this;
    }

    public YumiEmptyView setSubtitle(CharSequence s) {
        subtitle.setText(s);
        return this;
    }

    public YumiEmptyView setAction(CharSequence s, OnClickListener l) {
        action.setText(s);
        action.setOnClickListener(l);
        action.setVisibility(s != null && s.length() > 0 ? View.VISIBLE : View.GONE);
        return this;
    }
}
