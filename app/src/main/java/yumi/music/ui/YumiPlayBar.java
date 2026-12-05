package yumi.music.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import yumi.music.IconFactory;

/** 统一播放条：封面 / 歌曲信息 / 播放暂停 / 下一首 / 进度条。 */
public class YumiPlayBar extends LinearLayout {

    private final ImageView cover;
    private final TextView title;
    private final TextView subtitle;
    private final YumiIconButton play;
    private final YumiIconButton next;
    private final ProgressBar progress;
    private boolean playing = false;
    private OnClickListener playListener;
    private OnClickListener nextListener;

    public YumiPlayBar(Context c) {
        super(c);
        setOrientation(VERTICAL);
        Ui.padding(this, 12, 10, 12, 10);
        setBackgroundDrawable(Ui.shape(c, Ui.surfaceAlt(c), Ui.divider(c), 1, 18));

        LinearLayout row = new LinearLayout(c);
        row.setOrientation(HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        addView(row, new LayoutParams(LayoutParams.MATCH_PARENT, Ui.dp(c, 56)));

        cover = new ImageView(c);
        cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        cover.setBackgroundDrawable(Ui.shape(c, Ui.alpha(Ui.accent(c), 0x33), 0, 0, 12));
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            try {
                cover.setClipToOutline(true);
            } catch (Throwable t) {
            }
        }
        row.addView(cover, new LayoutParams(Ui.dp(c, 46), Ui.dp(c, 46)));

        LinearLayout words = new LinearLayout(c);
        words.setOrientation(VERTICAL);
        words.setGravity(Gravity.CENTER_VERTICAL);
        LayoutParams wlp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        wlp.leftMargin = Ui.dp(c, 10);
        row.addView(words, wlp);

        title = new TextView(c);
        title.setTextSize(15);
        title.setTextColor(Ui.textMain(c));
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        title.setText("未播放");
        words.addView(title);

        subtitle = new TextView(c);
        subtitle.setTextSize(11);
        subtitle.setTextColor(Ui.textDim(c));
        subtitle.setSingleLine(true);
        subtitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        subtitle.setText("选择一首歌开始");
        words.addView(subtitle);

        play = new YumiIconButton(c).setFilled(true).setIconType(IconFactory.PLAY);
        row.addView(play, new LayoutParams(Ui.dp(c, 42), Ui.dp(c, 42)));
        play.setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                if (playListener != null) playListener.onClick(YumiPlayBar.this);
            }
        });

        next = new YumiIconButton(c).setFilled(false).setIconType(IconFactory.NEXT);
        row.addView(next, new LayoutParams(Ui.dp(c, 40), Ui.dp(c, 40)));
        next.setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                if (nextListener != null) nextListener.onClick(YumiPlayBar.this);
            }
        });

        progress = new ProgressBar(c, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setProgress(0);
        LayoutParams plp = new LayoutParams(LayoutParams.MATCH_PARENT, Ui.dp(c, 4));
        plp.topMargin = Ui.dp(c, 8);
        addView(progress, plp);
        progress.setProgressDrawable(makeProgressDrawable(c));
    }

    private Drawable makeProgressDrawable(Context c) {
        Drawable bg = Ui.shape(c, Ui.track(c), 0, 0, 2);
        Drawable fill = new ClipDrawable(Ui.shape(c, Ui.accent(c), 0, 0, 2),
                Gravity.LEFT, ClipDrawable.HORIZONTAL);
        LayerDrawable layers = new LayerDrawable(new Drawable[]{bg, fill});
        layers.setId(0, android.R.id.background);
        layers.setId(1, android.R.id.progress);
        return layers;
    }

    public YumiPlayBar setSong(CharSequence song, CharSequence artist, Bitmap coverBmp) {
        title.setText(song == null ? "未播放" : song);
        subtitle.setText(artist == null ? "选择一首歌开始" : artist);
        if (coverBmp != null) {
            cover.setImageDrawable(new BitmapDrawable(getResources(), coverBmp));
        } else {
            cover.setImageDrawable(null);
            cover.setBackgroundDrawable(Ui.shape(getContext(),
                    Ui.alpha(Ui.accent(getContext()), 0x33), 0, 0, 12));
        }
        return this;
    }

    public YumiPlayBar setPlaying(boolean value) {
        playing = value;
        play.setIconType(playing ? IconFactory.PAUSE : IconFactory.PLAY);
        return this;
    }

    public boolean isPlaying() {
        return playing;
    }

    public YumiPlayBar setProgress(int percent) {
        if (percent < 0) percent = 0;
        if (percent > 100) percent = 100;
        progress.setProgress(percent);
        return this;
    }

    public YumiPlayBar setOnPlay(OnClickListener l) {
        playListener = l;
        return this;
    }

    public YumiPlayBar setOnNext(OnClickListener l) {
        nextListener = l;
        return this;
    }
}
