package yumi.music.ui;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.LinearLayout;

/** 统一卡片容器：圆角、细描边、统一内边距。 */
public class YumiCard extends LinearLayout {

    public YumiCard(Context c) {
        super(c);
        init();
    }

    public YumiCard(Context c, AttributeSet a) {
        super(c, a);
        init();
    }

    private void init() {
        setOrientation(VERTICAL);
        Ui.padding(this, 16, 14, 16, 14);
        refresh();
    }

    public YumiCard refresh() {
        Context c = getContext();
        setBackgroundDrawable(Ui.shape(c, Ui.surface(c), Ui.divider(c), 1, 18));
        return this;
    }

    public YumiCard setAccentTop(boolean accentTop) {
        Context c = getContext();
        setBackgroundDrawable(Ui.shape(c,
                accentTop ? Ui.alpha(Ui.accent(c), 0x10) : Ui.surface(c),
                accentTop ? Ui.alpha(Ui.accent(c), 0x55) : Ui.divider(c), 1, 18));
        return this;
    }
}
