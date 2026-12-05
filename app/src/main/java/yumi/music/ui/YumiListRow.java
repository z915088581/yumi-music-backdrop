package yumi.music.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 统一列表行：封面 / 标题 / 副标题 / 右侧值，带可选分隔线。 */
public class YumiListRow extends LinearLayout {

    private final LinearLayout row;
    private final ImageView cover;
    private final TextView title;
    private final TextView subtitle;
    private final TextView trailing;
    private final View divider;
    private OnClickListener rowClickListener;

    public YumiListRow(Context c) {
        super(c);
        setOrientation(VERTICAL);

        row = new LinearLayout(c);
        row.setOrientation(HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        Ui.padding(row, 10, 8, 10, 8);
        row.setBackgroundDrawable(Ui.pressable(c, Color.TRANSPARENT, Ui.alpha(Ui.accent(c), 0x18), 0, 0, 12));
        addView(row, new LayoutParams(LayoutParams.MATCH_PARENT, Ui.dp(c, 68)));

        cover = new ImageView(c);
        cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        cover.setBackgroundDrawable(Ui.shape(c, Ui.alpha(Ui.accent(c), 0x28), 0, 0, 12));
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            try {
                cover.setClipToOutline(true);
            } catch (Throwable t) {
            }
        }
        row.addView(cover, new LayoutParams(Ui.dp(c, 48), Ui.dp(c, 48)));

        LinearLayout words = new LinearLayout(c);
        words.setOrientation(VERTICAL);
        words.setGravity(Gravity.CENTER_VERTICAL);
        LayoutParams wlp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        wlp.leftMargin = Ui.dp(c, 11);
        row.addView(words, wlp);

        title = new TextView(c);
        title.setTextSize(15);
        title.setTextColor(Ui.textMain(c));
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        words.addView(title);

        subtitle = new TextView(c);
        subtitle.setTextSize(11);
        subtitle.setTextColor(Ui.textDim(c));
        subtitle.setSingleLine(true);
        subtitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        subtitle.setVisibility(View.GONE);
        words.addView(subtitle);

        trailing = new TextView(c);
        trailing.setTextSize(12);
        trailing.setTextColor(Ui.accent(c));
        trailing.setSingleLine(true);
        trailing.setGravity(Gravity.CENTER_VERTICAL);
        trailing.setVisibility(View.GONE);
        row.addView(trailing, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT));

        divider = new View(c);
        divider.setBackgroundColor(Ui.divider(c));
        addView(divider, new LayoutParams(LayoutParams.MATCH_PARENT, 1));

        row.setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                if (rowClickListener != null) rowClickListener.onClick(YumiListRow.this);
            }
        });
    }

    public YumiListRow setTitle(CharSequence s) {
        title.setText(s);
        return this;
    }

    public YumiListRow setSubtitle(CharSequence s) {
        subtitle.setText(s);
        subtitle.setVisibility(s != null && s.length() > 0 ? View.VISIBLE : View.GONE);
        return this;
    }

    public YumiListRow setTrailing(CharSequence s) {
        trailing.setText(s);
        trailing.setVisibility(s != null && s.length() > 0 ? View.VISIBLE : View.GONE);
        return this;
    }

    public YumiListRow setCover(Bitmap bmp) {
        if (bmp != null) {
            cover.setImageDrawable(new BitmapDrawable(getResources(), bmp));
        } else {
            cover.setImageDrawable(null);
        }
        return this;
    }

    public YumiListRow setCoverColor(int color) {
        cover.setImageDrawable(null);
        cover.setBackgroundDrawable(Ui.shape(getContext(), color, 0, 0, 12));
        return this;
    }

    public YumiListRow setShowDivider(boolean show) {
        divider.setVisibility(show ? View.VISIBLE : View.GONE);
        return this;
    }

    public YumiListRow setRowClickListener(OnClickListener l) {
        rowClickListener = l;
        return this;
    }

    public YumiListRow setRowSelected(boolean selected) {
        row.setBackgroundDrawable(Ui.shape(getContext(),
                selected ? Ui.alpha(Ui.accent(getContext()), 0x22) : Color.TRANSPARENT,
                0, 0, 12));
        return this;
    }
}
