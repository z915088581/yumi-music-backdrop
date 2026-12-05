package yumi.music.ui;

import android.content.Context;
import android.graphics.Color;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 区块标题：左侧主题色竖条 + 主标题 + 副标题 + 右侧操作。 */
public class YumiSection extends LinearLayout {

    private final TextView title;
    private final TextView subtitle;
    private final LinearLayout actionBox;

    public YumiSection(Context c) {
        super(c);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        Ui.padding(this, 2, 8, 2, 8);

        View bar = new View(c);
        bar.setBackgroundColor(Ui.accent(c));
        addView(bar, new LayoutParams(Ui.dp(c, 3), Ui.dp(c, 18)));

        LinearLayout words = new LinearLayout(c);
        words.setOrientation(VERTICAL);
        LayoutParams wlp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        wlp.leftMargin = Ui.dp(c, 9);
        addView(words, wlp);

        title = new TextView(c);
        title.setTextSize(19);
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

        actionBox = new LinearLayout(c);
        actionBox.setOrientation(HORIZONTAL);
        actionBox.setGravity(Gravity.CENTER_VERTICAL);
        addView(actionBox, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
    }

    public YumiSection setTitle(CharSequence s) {
        title.setText(s);
        return this;
    }

    public YumiSection setSubtitle(CharSequence s) {
        subtitle.setText(s);
        subtitle.setVisibility(TextUtilsEmpty(s) ? View.GONE : View.VISIBLE);
        return this;
    }

    public YumiButton addAction(CharSequence s, OnClickListener l) {
        YumiButton b = new YumiButton(getContext()).setVariant(YumiButton.GHOST).setCompact(true)
                .setLabel(s);
        b.setOnClickListener(l);
        actionBox.addView(b);
        return b;
    }

    public void clearActions() {
        actionBox.removeAllViews();
    }

    private static boolean TextUtilsEmpty(CharSequence s) {
        return s == null || s.length() == 0;
    }
}
