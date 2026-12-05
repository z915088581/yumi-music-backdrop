package yumi.music.adapter;
import yumi.music.IconFactory;
import yumi.music.R;
import yumi.music.model.Song;

import android.graphics.Color;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 歌曲列表适配器：当前播放行高亮。v364：View/Drawable 复用，滚动不再每行重建背景。 */
public class SongAdapter extends BaseAdapter {

    private List<Song> data;
    private int playingIndex = -1;

    private int accent = 0xFF00E5D6;
    private int curBg = 0x2600E5D6;
    private boolean light = false;
    private boolean tapeMode = false;

    /** v268：行内爱心（收藏）/ 加号（添加到歌单）/ 分享回调 */
    public interface Listener {
        void onFav(Song song, int position);

        void onAdd(Song song, int position);

        void onShare(Song song, int position);
    }

    private Listener listener;
    private ArtistListener artistListener;
    private final Set<Long> favIds = new HashSet<Long>();

    /** v354：歌曲行里的歌手名可点，进入歌手页 */
    public interface ArtistListener {
        void onArtist(Song song, String artistName, int position);
    }

    public void setListener(Listener l) {
        listener = l;
    }

    public void setArtistListener(ArtistListener l) {
        artistListener = l;
    }

    /** 同步收藏状态，驱动实心/空心爱心 */
    public void setFavorites(Set<Long> ids) {
        favIds.clear();
        if (ids != null) favIds.addAll(ids);
        notifyDataSetChanged();
    }

    public SongAdapter(List<Song> data) {
        this.data = data;
    }

    public void setAccent(int c) {
        if (accent == c) return; // 主题刷新时 accent 没变就不重建列表
        accent = c;
        curBg = 0x26000000 | (c & 0xFFFFFF);
        notifyDataSetChanged();
    }

    /** 浅色皮肤：深色文字 */
    public void setLightBg(boolean l) {
        if (light == l) return; // 文字明暗没变就不重建整张列表
        light = l;
        notifyDataSetChanged();
    }

    /** v353：磁带舱列表用米白磁带标签行，和歌单/磁带卡统一。 */
    public void setTapeMode(boolean on) {
        if (tapeMode == on) return;
        tapeMode = on;
        notifyDataSetChanged();
    }

    private int textColor() {
        if (tapeMode) return 0xFF1C1916;
        return light ? 0xFF222326 : 0xFFFFFFFF;
    }

    private int weakColor() {
        if (tapeMode) return 0xFF6B5F50;
        return light ? 0xFF9AA0A8 : 0x4CFFFFFF;
    }

    private static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
    }

    private int dimColor() {
        if (tapeMode) return 0xFF6B5F50;
        return light ? 0xFF6B7078 : 0xB3FFFFFF;
    }

    public void setData(List<Song> d) {
        data = d;
        playingIndex = -1;
        notifyDataSetChanged();
    }

    public List<Song> getData() {
        return data;
    }

    /** v391：列表定位按钮用。按歌曲 id 找，id 缺失时退回歌名+歌手。 */
    public int indexOfSong(Song song) {
        if (song == null || data == null) return -1;
        for (int i = 0; i < data.size(); i++) {
            Song s = data.get(i);
            if (s == null) continue;
            if (song.id > 0 && s.id == song.id) return i;
            if (song.id <= 0 && s.id <= 0
                    && safe(s.name).equalsIgnoreCase(safe(song.name))
                    && safe(s.artist).equalsIgnoreCase(safe(song.artist))) return i;
        }
        return -1;
    }

    public int getPlayingIndex() {
        return playingIndex;
    }

    private static String safe(String s) {
        return s == null ? "" : s.trim();
    }

    public void setPlayingIndex(int i) {
        if (playingIndex == i) return;
        playingIndex = i;
        notifyDataSetChanged();
    }

    public int getCount() {
        return data == null ? 0 : data.size();
    }

    public Object getItem(int position) {
        return data.get(position);
    }

    public long getItemId(int position) {
        return position;
    }

    /** 行背景按下态跟随主题色（替代纯色 setBackgroundColor，按下不再无反馈） */
    private StateListDrawable rowBg(int baseColor, float density, float radiusDp) {
        float r = radiusDp * density;
        GradientDrawable n = new GradientDrawable();
        n.setShape(GradientDrawable.RECTANGLE);
        n.setCornerRadius(r);
        n.setColor(baseColor);
        GradientDrawable p = new GradientDrawable();
        p.setShape(GradientDrawable.RECTANGLE);
        p.setCornerRadius(r);
        p.setColor((accent & 0xFFFFFF) | 0x3D000000);
        p.setStroke(Math.max(1, (int) density), (accent & 0xFFFFFF) | 0x99000000);
        StateListDrawable st = new StateListDrawable();
        st.addState(new int[]{android.R.attr.state_pressed}, p);
        st.addState(new int[]{}, n);
        return st;
    }

    private GradientDrawable iconCircleBg() {
        GradientDrawable n = new GradientDrawable();
        n.setShape(GradientDrawable.OVAL);
        n.setColor((accent & 0xFFFFFF) | 0x14000000);
        n.setStroke(1, (accent & 0xFFFFFF) | 0x40000000);
        return n;
    }

    private static android.graphics.drawable.Drawable tapeInset(StateListDrawable src, float density) {
        int gap = (int) (3f * density + 0.5f);
        // InsetDrawable 只是包一层，不改变状态；每个 Holder 独占，不会串按。
        return new InsetDrawable(src, 0, gap, 0, gap);
    }

    private final View.OnClickListener favClick = new View.OnClickListener() {
        public void onClick(View v) {
            Holder h = (Holder) v.getTag();
            if (h != null && h.song != null && listener != null) {
                listener.onFav(h.song, h.pos);
            }
        }
    };

    private final View.OnClickListener addClick = new View.OnClickListener() {
        public void onClick(View v) {
            Holder h = (Holder) v.getTag();
            if (h != null && h.song != null && listener != null) {
                listener.onAdd(h.song, h.pos);
            }
        }
    };

    private final View.OnClickListener shareClick = new View.OnClickListener() {
        public void onClick(View v) {
            Holder h = (Holder) v.getTag();
            if (h != null && h.song != null && listener != null) {
                listener.onShare(h.song, h.pos);
            }
        }
    };

    private StateListDrawable artistChipBg(int dp) {
        GradientDrawable normal = new GradientDrawable();
        normal.setShape(GradientDrawable.RECTANGLE);
        normal.setCornerRadius(11 * dp);
        normal.setColor((accent & 0xFFFFFF) | 0x1F000000);
        normal.setStroke(dp, (accent & 0xFFFFFF) | 0x66000000);
        GradientDrawable pressed = new GradientDrawable();
        pressed.setShape(GradientDrawable.RECTANGLE);
        pressed.setCornerRadius(11 * dp);
        pressed.setColor((accent & 0xFFFFFF) | 0x55000000);
        pressed.setStroke(dp, (accent & 0xFFFFFF) | 0xCC000000);
        StateListDrawable st = new StateListDrawable();
        st.addState(new int[]{android.R.attr.state_pressed}, pressed);
        st.addState(new int[]{}, normal);
        return st;
    }

    public View getView(int position, View convertView, ViewGroup parent) {
        View v = convertView;
        Holder h;
        if (v == null) {
            v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_song, parent, false);
            h = new Holder();
            h.tvIndex = (TextView) v.findViewById(R.id.itemIndex);
            h.tvName = (TextView) v.findViewById(R.id.itemName);
            h.tvArtist = (TextView) v.findViewById(R.id.itemArtist);
            h.tvArtistGo = (TextView) v.findViewById(R.id.itemArtistGo);
            h.tvDur = (TextView) v.findViewById(R.id.itemDur);
            h.ivFav = (ImageView) v.findViewById(R.id.itemFav);
            h.ivAdd = (ImageView) v.findViewById(R.id.itemAdd);
            h.ivShare = (ImageView) v.findViewById(R.id.itemShare);
            v.setTag(h);
            if (h.ivFav != null) { h.ivFav.setTag(h); h.ivFav.setOnClickListener(favClick); }
            if (h.ivAdd != null) { h.ivAdd.setTag(h); h.ivAdd.setOnClickListener(addClick); }
            if (h.ivShare != null) { h.ivShare.setTag(h); h.ivShare.setOnClickListener(shareClick); }
            // v392：歌手名改为轻量文字，多歌手逐个可点，不再整串一个胶囊。
            if (h.tvArtist != null) {
                h.tvArtist.setTag(h);
                ArtistSpans.attach(h.tvArtist);
            }
            if (h.tvArtistGo != null) h.tvArtistGo.setVisibility(View.GONE);
        } else {
            h = (Holder) v.getTag();
        }

        Song s = data.get(position);
        h.song = s;
        h.pos = position;
        boolean cur = position == playingIndex;
        h.tvIndex.setText(cur ? "\u25B6" : String.valueOf(position + 1));
        if (s.source != null && s.source.length() > 0 && !"netease".equals(s.source)) {
            SpannableStringBuilder title = new SpannableStringBuilder(s.name == null ? "" : s.name);
            int st = title.length();
            title.append("  ").append(s.sourceName());
            title.setSpan(new RelativeSizeSpan(0.62f), st, title.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            title.setSpan(new ForegroundColorSpan((accent & 0x00FFFFFF) | 0x99000000),
                    st, title.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            h.tvName.setText(title, TextView.BufferType.SPANNABLE);
        } else {
            h.tvName.setText(s.name);
        }
        String artistText = s.artist == null ? "" : s.artist.trim();
        boolean showArtist = artistText.length() > 0;
        boolean artistOpenable = showArtist
                && !artistText.contains("未知") && !artistText.contains("Various");
        h.tvArtist.setVisibility(showArtist ? View.VISIBLE : View.GONE);
        h.tvArtist.setClickable(false);
        h.tvArtist.setOnClickListener(null);
        h.tvArtist.setBackgroundDrawable(null);
        h.tvArtist.setCompoundDrawables(null, null, null, null);
        if (artistOpenable) {
            final Holder fh = h;
            CharSequence links = ArtistSpans.build(artistText, withAlpha(accent, 0xCC),
                    new ArtistSpans.OnArtistClick() {
                        public void onArtist(String name) {
                            if (artistListener != null && fh.song != null) {
                                artistListener.onArtist(fh.song, name, fh.pos);
                            }
                        }
                    });
            h.tvArtist.setText(links, TextView.BufferType.SPANNABLE);
        } else {
            h.tvArtist.setText(artistText);
        }
        if (h.tvArtistGo != null) h.tvArtistGo.setVisibility(View.GONE);
        h.tvDur.setText(s.durationText());

        int nameColor = cur ? accent : textColor();
        int indexColor = cur ? accent : weakColor();
        int artistColor = dimColor();
        int durColor = cur ? accent : dimColor();
        if (h.nameColor != nameColor) { h.nameColor = nameColor; h.tvName.setTextColor(nameColor); }
        if (h.indexColor != indexColor) { h.indexColor = indexColor; h.tvIndex.setTextColor(indexColor); }
        if (h.artistColor != artistColor) { h.artistColor = artistColor; h.tvArtist.setTextColor(artistColor); }
        if (h.durColor != durColor) { h.durColor = durColor; h.tvDur.setTextColor(durColor); }
        if (h.highlightAccent != accent) {
            h.highlightAccent = accent;
            int hl = (accent & 0xFFFFFF) | 0x33000000;
            h.tvName.setHighlightColor(hl);
            h.tvIndex.setHighlightColor(hl);
            h.tvArtist.setHighlightColor(hl);
            h.tvDur.setHighlightColor(hl);
        }

        float d = v.getResources().getDisplayMetrics().density;
        boolean bgThemeChanged = h.rowBgAccent != accent
                || h.rowBgTape != tapeMode || h.rowBgDensity != d;
        if (bgThemeChanged) {
            h.rowBgAccent = accent;
            h.rowBgTape = tapeMode;
            h.rowBgDensity = d;
            h.rowBgNormal = null;
            h.rowBgPlaying = null;
            h.iconBgFav = h.iconBgAdd = h.iconBgShare = null;
            h.iconAccent = accent;
            h.iconDensity = d;
            h.favState = -1;
        }
        if (h.rowBgNormal == null) {
            if (tapeMode) {
                h.rowBgNormal = tapeInset(rowBg(0xFFE8DFCD, d, 8f), d);
                h.rowBgPlaying = tapeInset(rowBg(0x33B95726, d, 8f), d);
            } else {
                h.rowBgNormal = rowBg(Color.TRANSPARENT, d, 14f);
                h.rowBgPlaying = rowBg(curBg, d, 14f);
            }
        }
        boolean bgChanged = bgThemeChanged || h.bgPlayingState != cur
                || (h.rowBgPlaying == null);
        if (bgChanged) {
            v.setBackgroundDrawable(cur ? h.rowBgPlaying : h.rowBgNormal);
            h.bgPlayingState = cur;
        }

        boolean fav = favIds.contains(Long.valueOf(s.id));
        boolean themeChanged = h.iconBgFav == null || h.iconAccent != accent
                || h.iconDensity != d;
        if (themeChanged) {
            h.iconAccent = accent;
            h.iconDensity = d;
            h.favState = -1;
            if (h.iconBgFav == null) {
                h.iconBgFav = iconCircleBg();
                h.iconBgAdd = iconCircleBg();
                h.iconBgShare = iconCircleBg();
            }
            if (h.ivFav != null) h.ivFav.setBackgroundDrawable(h.iconBgFav);
            if (h.ivAdd != null) {
                h.ivAdd.setBackgroundDrawable(h.iconBgAdd);
                h.ivAdd.setImageBitmap(yumi.music.IconFactory.icon(
                        yumi.music.IconFactory.PLUS, accent, (int) (19 * d + 0.5f)));
            }
            if (h.ivShare != null) {
                h.ivShare.setBackgroundDrawable(h.iconBgShare);
                h.ivShare.setImageBitmap(yumi.music.IconFactory.share(accent, (int) (19 * d + 0.5f)));
            }
        }
        if (h.ivFav != null) {
            int favState = fav ? 1 : 0;
            if (h.favState != favState) {
                h.favState = favState;
                int heartColor = fav ? accent : ((accent & 0xFFFFFF) | 0x5A000000);
                h.ivFav.setImageBitmap(yumi.music.IconFactory.heart(
                        heartColor, (int) (20 * d + 0.5f), fav));
            }
        }
        return v;
    }

    static class Holder {
        TextView tvIndex, tvName, tvArtist, tvArtistGo, tvDur;
        ImageView ivFav, ivAdd, ivShare;
        Song song;
        int pos;
        int rowBgAccent = -1;
        boolean rowBgTape;
        float rowBgDensity = -1f;
        android.graphics.drawable.Drawable rowBgNormal, rowBgPlaying;
        GradientDrawable iconBgFav, iconBgAdd, iconBgShare;
        int iconAccent = -1;
        float iconDensity = -1f;
        int favState = -1;
        boolean bgPlayingState;
        int nameColor = -1, indexColor = -1, artistColor = -1, durColor = -1;
        int highlightAccent = -1;
    }
}
