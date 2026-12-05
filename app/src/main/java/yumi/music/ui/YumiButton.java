package yumi.music.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.util.AttributeSet;
import android.view.Gravity;
import android.widget.TextView;

import yumi.music.IconFactory;

/** 统一按钮：主操作 / 次级 / 幽灵 / 危险 / 纯文字。 */
public class YumiButton extends TextView {

    public static final int PRIMARY = 0;
    public static final int SECONDARY = 1;
    public static final int GHOST = 2;
    public static final int DANGER = 3;
    public static final int TEXT = 4;

    private int variant = SECONDARY;
    private boolean compact = false;
    private int iconType = -1;

    public YumiButton(Context c) {
        super(c);
        init();
    }

    public YumiButton(Context c, AttributeSet a) {
        super(c, a);
        init();
    }

    private void init() {
        setGravity(Gravity.CENTER);
        setSingleLine(true);
        setTextSize(15);
        setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        setIncludeFontPadding(false);
        setCompoundDrawablePadding(Ui.dp(getContext(), 7));
        setMinHeight(Ui.dp(getContext(), 44));
        Ui.padding(this, 18, 10, 18, 10);
        setClickable(true);
        setFocusable(true);
        setVariant(SECONDARY);
    }

    public YumiButton setVariant(int v) {
        variant = v;
        applyStyle();
        return this;
    }

    public int getVariant() {
        return variant;
    }

    public YumiButton setCompact(boolean compact) {
        this.compact = compact;
        setMinHeight(Ui.dp(getContext(), compact ? 34 : 44));
        Ui.padding(this, compact ? 11 : 18, compact ? 6 : 10,
                compact ? 11 : 18, compact ? 6 : 10);
        setTextSize(compact ? 13 : 15);
        applyStyle();
        return this;
    }

    public YumiButton setLabel(CharSequence label) {
        setText(label);
        return this;
    }

    public YumiButton setIconType(int type) {
        iconType = type;
        applyStyle();
        return this;
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        setAlpha(enabled ? 1f : 0.42f);
    }

    private void applyStyle() {
        Context c = getContext();
        int accent = Ui.accent(c);
        int onAccent = Ui.onColor(accent);
        int textMain = Ui.textMain(c);
        int textDim = Ui.textDim(c);
        int divider = Ui.divider(c);
        int normal = Color.TRANSPARENT;
        int pressed = Ui.alpha(accent, 0x33);
        int stroke = 0;
        float strokeDp = 0;
        int textColor = textDim;

        if (variant == PRIMARY) {
            normal = accent;
            pressed = Ui.mix(accent, 0xFF000000, 0.16f);
            textColor = onAccent;
        } else if (variant == SECONDARY) {
            normal = Ui.alpha(accent, 0x18);
            pressed = Ui.alpha(accent, 0x38);
            stroke = Ui.alpha(accent, 0x88);
            strokeDp = 1;
            textColor = accent;
        } else if (variant == DANGER) {
            normal = Ui.DANGER;
            pressed = Ui.mix(Ui.DANGER, 0xFF000000, 0.18f);
            textColor = 0xFFFFFFFF;
        } else if (variant == TEXT) {
            normal = Color.TRANSPARENT;
            pressed = Ui.alpha(textMain, 0x14);
            textColor = textMain;
        } else { // GHOST
            normal = Color.TRANSPARENT;
            pressed = Ui.alpha(accent, 0x22);
            textColor = textDim;
        }

        setTextColor(textColor);
        setBackgroundDrawable(Ui.pressable(c, normal, pressed, stroke, strokeDp, compact ? 10 : 12));
        if (iconType >= 0) {
            int size = Ui.dp(c, compact ? 16 : 18);
            int color = variant == PRIMARY || variant == DANGER ? onAccent : textColor;
            Bitmap bmp = IconFactory.icon(iconType, color, size);
            setCompoundDrawablesWithIntrinsicBounds(new android.graphics.drawable.BitmapDrawable(
                    c.getResources(), bmp), null, null, null);
        } else {
            setCompoundDrawablesWithIntrinsicBounds(null, null, null, null);
        }
    }
}
