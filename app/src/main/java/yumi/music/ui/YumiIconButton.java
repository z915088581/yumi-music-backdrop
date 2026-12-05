package yumi.music.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.util.AttributeSet;
import android.view.Gravity;
import android.widget.ImageView;

import yumi.music.IconFactory;

/** 统一图标按钮：播放/暂停/上一首/下一首/设置等，支持实心和描边两种。 */
public class YumiIconButton extends ImageView {

    private int iconType = IconFactory.PLAY;
    private boolean filled = false;
    private int sizeDp = 44;

    public YumiIconButton(Context c) {
        super(c);
        init();
    }

    public YumiIconButton(Context c, AttributeSet a) {
        super(c, a);
        init();
    }

    private void init() {
        setScaleType(ScaleType.CENTER);
        setPadding(Ui.dp(getContext(), 9), Ui.dp(getContext(), 9),
                Ui.dp(getContext(), 9), Ui.dp(getContext(), 9));
        applyStyle();
    }

    public YumiIconButton setIconType(int type) {
        iconType = type;
        applyStyle();
        return this;
    }

    public YumiIconButton setFilled(boolean filled) {
        this.filled = filled;
        applyStyle();
        return this;
    }

    public YumiIconButton setSizeDp(int sizeDp) {
        this.sizeDp = sizeDp;
        setLayoutParams(new android.view.ViewGroup.LayoutParams(
                Ui.dp(getContext(), sizeDp), Ui.dp(getContext(), sizeDp)));
        return this;
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        setAlpha(enabled ? 1f : 0.4f);
    }

    private void applyStyle() {
        Context c = getContext();
        int accent = Ui.accent(c);
        int onAccent = Ui.onColor(accent);
        int normal = filled ? accent : Color.TRANSPARENT;
        int pressed = filled ? Ui.mix(accent, 0xFF000000, 0.18f) : Ui.alpha(accent, 0x28);
        setBackgroundDrawable(Ui.pressable(c, normal, pressed, 0, 0f, 22));
        int color = filled ? onAccent : Ui.textDim(c);
        Bitmap bmp = IconFactory.icon(iconType, color, Ui.dp(c, 19));
        setImageBitmap(bmp);
        setContentDescription("图标按钮");
        setClickable(true);
        setFocusable(true);
    }
}
