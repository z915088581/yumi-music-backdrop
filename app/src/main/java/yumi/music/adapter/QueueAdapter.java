package yumi.music.adapter;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import yumi.music.IconFactory;
import yumi.music.R;
import yumi.music.model.Song;

/** 右侧播放队列：序号 + 歌名/歌手 + 时长，当前播放行主题色高亮 */
public class QueueAdapter extends BaseAdapter {
    private final Context context;
    private final LayoutInflater inflater;
    private final List<Song> data = new ArrayList<Song>();
    private int playingIndex = -1;
    private int accent = 0xFF2FC6C6;

    /** v354：队列里的歌手名也可点进歌手页 */
    public interface OnArtistClickListener {
        void onArtist(String artist);
    }

    private OnArtistClickListener artistClickListener;

    public void setArtistClickListener(OnArtistClickListener l) {
        artistClickListener = l;
    }

    public QueueAdapter(Context context) {
        this.context = context;
        this.inflater = LayoutInflater.from(context);
    }

    public void setAccent(int accent) {
        if (this.accent == accent) return; // 避免主题刷新重复绑定
        this.accent = accent;
        notifyDataSetChanged();
    }

    public void setData(List<Song> list, int playing) {
        data.clear();
        if (list != null) data.addAll(list);
        playingIndex = playing;
        notifyDataSetChanged();
    }

    public void setPlayingIndex(int index) {
        if (playingIndex == index) return;
        playingIndex = index;
        notifyDataSetChanged();
    }

    @Override
    public int getCount() {
        return data.size();
    }

    @Override
    public Song getItem(int position) {
        return position >= 0 && position < data.size() ? data.get(position) : null;
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        Holder h;
        if (convertView == null) {
            convertView = inflater.inflate(R.layout.item_queue, parent, false);
            h = new Holder();
            h.index = (TextView) convertView.findViewById(R.id.itemQueueIndex);
            h.eq = convertView.findViewById(R.id.itemQueueEq);
            h.eq1 = convertView.findViewById(R.id.itemQueueEq1);
            h.eq2 = convertView.findViewById(R.id.itemQueueEq2);
            h.eq3 = convertView.findViewById(R.id.itemQueueEq3);
            h.name = (TextView) convertView.findViewById(R.id.itemQueueName);
            h.artist = (TextView) convertView.findViewById(R.id.itemQueueArtist);
            h.artistGo = (TextView) convertView.findViewById(R.id.itemQueueArtistGo);
            h.dur = (TextView) convertView.findViewById(R.id.itemQueueDur);
            // v392：合作歌手逐个可点，歌手名回退成轻量小字，不再整串胶囊。
            h.artist.setTag(h);
            ArtistSpans.attach(h.artist);
            if (h.artistGo != null) h.artistGo.setVisibility(View.GONE);
            convertView.setTag(h);
        } else {
            h = (Holder) convertView.getTag();
        }

        Song s = getItem(position);
        boolean on = position == playingIndex;
        h.index.setText(String.valueOf(position + 1));
        h.name.setText(s == null ? "" : s.name);
        String artistText = s == null || s.artist == null ? "" : s.artist.trim();
        h.artistName = artistText;
        boolean showArtist = artistText.length() > 0;
        boolean artistOpenable = showArtist
                && !artistText.contains("未知") && !artistText.contains("Various");
        h.artist.setVisibility(showArtist ? View.VISIBLE : View.GONE);
        h.artist.setClickable(false);
        h.artist.setOnClickListener(null);
        h.artist.setBackgroundDrawable(null);
        h.artist.setCompoundDrawables(null, null, null, null);
        if (artistOpenable) {
            final String currentArtist = artistText;
            CharSequence links = ArtistSpans.build(currentArtist, withAlpha(accent, 0xCC),
                    new ArtistSpans.OnArtistClick() {
                        public void onArtist(String name) {
                            if (artistClickListener != null) artistClickListener.onArtist(name);
                        }
                    });
            h.artist.setText(links, TextView.BufferType.SPANNABLE);
        } else {
            h.artist.setText(artistText);
        }
        if (h.artistGo != null) h.artistGo.setVisibility(View.GONE);
        h.dur.setText(s == null ? "" : s.durationText());

        if (on) {
            h.index.setVisibility(View.GONE);
            h.eq.setVisibility(View.VISIBLE);
            h.eq1.setBackgroundColor(accent);
            h.eq2.setBackgroundColor(accent);
            h.eq3.setBackgroundColor(accent);
            if (h.selBg == null || h.selAccent != accent) {
                h.selAccent = accent;
                h.selBg = new GradientDrawable();
                h.selBg.setColor(withAlpha(accent, 0x2E));
                h.selBg.setCornerRadius(dp(8));
            }
            convertView.setBackgroundDrawable(h.selBg);
            h.index.setTextColor(accent);
            h.name.setTextColor(accent);
            h.artist.setTextColor(0x99FFFFFF);
        } else {
            h.index.setVisibility(View.VISIBLE);
            h.eq.setVisibility(View.GONE);
            if (h.normalBg == null) {
                h.normalBg = context.getResources().getDrawable(R.drawable.bg_list_selector);
            }
            convertView.setBackgroundDrawable(h.normalBg);
            h.index.setTextColor(0x66FFFFFF);
            h.name.setTextColor(0xFFF0F1F4);
            h.artist.setTextColor(0x99FFFFFF);
        }
        return convertView;
    }

    private int dp(int v) {
        return (int) (v * context.getResources().getDisplayMetrics().density + 0.5f);
    }

    private static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
    }

    private static class Holder {
        TextView index, name, artist, artistGo, dur;
        android.view.View eq, eq1, eq2, eq3;
        String artistName = "";
        android.graphics.drawable.Drawable normalBg;
        GradientDrawable selBg;
        int selAccent = -1;
        int chipAccent = -1;
    }
}
