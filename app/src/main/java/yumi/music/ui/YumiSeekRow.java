package yumi.music.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

/** 设置滑杆行：标签 / 当前值 / 滑杆。 */
public class YumiSeekRow extends LinearLayout {

    public interface OnProgressChanged {
        void onChanged(YumiSeekRow row, int progress);
    }

    private final TextView label;
    private final TextView value;
    private final SeekBar seek;

    public YumiSeekRow(Context c) {
        super(c);
        setOrientation(VERTICAL);
        Ui.padding(this, 14, 10, 14, 10);

        LinearLayout head = new LinearLayout(c);
        head.setOrientation(HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        addView(head, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        label = new TextView(c);
        label.setTextSize(14);
        label.setTextColor(Ui.textMain(c));
        label.setSingleLine(true);
        head.addView(label, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        value = new TextView(c);
        value.setTextSize(12);
        value.setTextColor(Ui.accent(c));
        value.setSingleLine(true);
        head.addView(value);

        seek = new SeekBar(c);
        seek.setMax(100);
        seek.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        LayoutParams slp = new LayoutParams(LayoutParams.MATCH_PARENT, Ui.dp(c, 30));
        slp.topMargin = Ui.dp(c, 4);
        addView(seek, slp);
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            try {
                seek.setProgressTintList(ColorStateList.valueOf(Ui.accent(c)));
                seek.setThumbTintList(ColorStateList.valueOf(Ui.accent(c)));
            } catch (Throwable t) {
            }
        }
        seek.setProgress(40);
        updateValue(40);
    }

    public YumiSeekRow setLabel(CharSequence s) {
        label.setText(s);
        return this;
    }

    public YumiSeekRow setOnProgressChanged(final OnProgressChanged l) {
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                updateValue(progress);
                if (l != null) l.onChanged(YumiSeekRow.this, progress);
            }

            public void onStartTrackingTouch(SeekBar sb) {
            }

            public void onStopTrackingTouch(SeekBar sb) {
            }
        });
        return this;
    }

    public YumiSeekRow setProgress(int progress) {
        seek.setProgress(progress);
        updateValue(progress);
        return this;
    }

    public int getProgress() {
        return seek.getProgress();
    }

    public YumiSeekRow setShowDivider(boolean show) {
        return this;
    }

    private void updateValue(int progress) {
        value.setText(progress + "%");
    }
}
