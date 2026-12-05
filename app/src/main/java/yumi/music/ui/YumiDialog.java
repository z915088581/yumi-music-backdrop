package yumi.music.ui;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 统一弹窗：圆角卡片 + 标题 + 正文 + 主/次按钮。 */
public final class YumiDialog {

    public interface OnAction {
        void onAction(int which);
    }

    public static final int POSITIVE = 1;
    public static final int NEGATIVE = 0;

    private YumiDialog() {
    }

    public static Dialog show(Context c, CharSequence titleText, CharSequence message,
                              CharSequence positiveText, CharSequence negativeText,
                              final OnAction action) {
        final Dialog d = new Dialog(c);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        YumiCard card = new YumiCard(c);
        card.setOrientation(LinearLayout.VERTICAL);
        Ui.padding(card, 20, 18, 20, 16);

        TextView title = new TextView(c);
        title.setText(titleText);
        title.setTextSize(19);
        title.setTextColor(Ui.textMain(c));
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        card.addView(title);

        TextView messageView = new TextView(c);
        messageView.setText(message);
        messageView.setTextSize(13);
        messageView.setTextColor(Ui.textDim(c));
        messageView.setLineSpacing(Ui.dp(c, 3), 1f);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = Ui.dp(c, 8);
        card.addView(messageView, mlp);

        LinearLayout buttons = new LinearLayout(c);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = Ui.dp(c, 16);
        card.addView(buttons, blp);

        if (negativeText != null && negativeText.length() > 0) {
            YumiButton neg = new YumiButton(c).setVariant(YumiButton.GHOST).setCompact(true)
                    .setLabel(negativeText);
            neg.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    d.dismiss();
                    if (action != null) action.onAction(NEGATIVE);
                }
            });
            LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            nlp.rightMargin = Ui.dp(c, 8);
            buttons.addView(neg, nlp);
        }

        YumiButton pos = new YumiButton(c).setVariant(YumiButton.PRIMARY).setCompact(true)
                .setLabel(positiveText == null ? "确定" : positiveText);
        pos.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                d.dismiss();
                if (action != null) action.onAction(POSITIVE);
            }
        });
        buttons.addView(pos, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        d.setContentView(card);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setDimAmount(0.55f);
            w.addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setGravity(Gravity.CENTER);
        }
        d.show();
        if (w != null) {
            int width = Math.min(Ui.screenWidth(c) - Ui.dp(c, 48), Ui.dp(c, 480));
            w.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        return d;
    }
}
