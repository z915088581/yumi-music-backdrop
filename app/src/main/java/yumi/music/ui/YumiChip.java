package yumi.music.ui;

import android.content.Context;
import android.graphics.Color;
import android.util.AttributeSet;
import android.view.Gravity;
import android.widget.TextView;

/** 胶囊标签 / 筛选项，选中时主题色填充。 */
public class YumiChip extends TextView {

    private boolean selectedChip = false;

    public YumiChip(Context c) {
        super(c);
        init();
    }

    public YumiChip(Context c, AttributeSet a) {
        super(c, a);
        init();
    }

    private void init() {
        setGravity(Gravity.CENTER);
        setTextSize(12);
        setSingleLine(true);
        setIncludeFontPadding(false);
        Ui.padding(this, 13, 6, 13, 6);
        setClickable(true);
        setFocusable(true);
        applyStyle();
    }

    public YumiChip setLabel(CharSequence s) {
        setText(s);
        return this;
    }

    public YumiChip setSelectedChip(boolean selected) {
        selectedChip = selected;
        applyStyle();
        return this;
    }

    public boolean isSelectedChip() {
        return selectedChip;
    }

    private void applyStyle() {
        Context c = getContext();
        int accent = Ui.accent(c);
        if (selectedChip) {
            setTextColor(Ui.onColor(accent));
            setBackgroundDrawable(Ui.shape(c, accent, accent, 1, 999));
        } else {
            setTextColor(Ui.textDim(c));
            setBackgroundDrawable(Ui.pressable(c,
                    Ui.alpha(Ui.textMain(c), 0x10),
                    Ui.alpha(accent, 0x28),
                    Ui.divider(c), 1, 999));
        }
    }
}
