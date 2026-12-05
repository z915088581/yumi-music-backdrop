package yumi.music.ui;

import android.content.Context;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 设置行：标题 / 说明 / 开关或右侧值。 */
public class YumiSettingRow extends LinearLayout {

    private final TextView title;
    private final TextView subtitle;
    private final TextView value;
    private final YumiToggle toggle;
    private final View divider;

    public YumiSettingRow(Context c) {
        super(c);
        setOrientation(VERTICAL);

        LinearLayout row = new LinearLayout(c);
        row.setOrientation(HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        Ui.padding(row, 14, 8, 14, 8);
        addView(row, new LayoutParams(LayoutParams.MATCH_PARENT, Ui.dp(c, 58)));

        LinearLayout words = new LinearLayout(c);
        words.setOrientation(VERTICAL);
        words.setGravity(Gravity.CENTER_VERTICAL);
        LayoutParams wlp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        row.addView(words, wlp);

        title = new TextView(c);
        title.setTextSize(15);
        title.setTextColor(Ui.textMain(c));
        title.setSingleLine(true);
        words.addView(title);

        subtitle = new TextView(c);
        subtitle.setTextSize(11);
        subtitle.setTextColor(Ui.textDim(c));
        subtitle.setSingleLine(true);
        subtitle.setVisibility(View.GONE);
        words.addView(subtitle);

        value = new TextView(c);
        value.setTextSize(13);
        value.setTextColor(Ui.textDim(c));
        value.setGravity(Gravity.CENTER_VERTICAL);
        value.setVisibility(View.GONE);
        row.addView(value);

        toggle = new YumiToggle(c);
        LayoutParams tlp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        tlp.leftMargin = Ui.dp(c, 10);
        row.addView(toggle, tlp);

        divider = new View(c);
        divider.setBackgroundColor(Ui.divider(c));
        addView(divider, new LayoutParams(LayoutParams.MATCH_PARENT, 1));
    }

    public YumiSettingRow setTitle(CharSequence s) {
        title.setText(s);
        return this;
    }

    public YumiSettingRow setSubtitle(CharSequence s) {
        subtitle.setText(s);
        subtitle.setVisibility(s != null && s.length() > 0 ? View.VISIBLE : View.GONE);
        return this;
    }

    public YumiSettingRow setChecked(boolean checked) {
        toggle.setChecked(checked, false);
        return this;
    }

    public YumiSettingRow setOnCheckedChange(YumiToggle.OnCheckedChangeListener l) {
        toggle.setOnCheckedChangeListener(l);
        return this;
    }

    public YumiSettingRow setValue(CharSequence s) {
        value.setText(s);
        value.setVisibility(s != null && s.length() > 0 ? View.VISIBLE : View.GONE);
        toggle.setVisibility(View.GONE);
        return this;
    }

    public YumiSettingRow showToggle(boolean show) {
        toggle.setVisibility(show ? View.VISIBLE : View.GONE);
        return this;
    }

    public YumiToggle getToggle() {
        return toggle;
    }

    public YumiSettingRow setShowDivider(boolean show) {
        divider.setVisibility(show ? View.VISIBLE : View.GONE);
        return this;
    }
}
