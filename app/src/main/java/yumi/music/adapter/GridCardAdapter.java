package yumi.music.adapter;

import yumi.music.CoverCache;
import yumi.music.IconFactory;
import yumi.music.R;
import yumi.music.model.ArtistItem;
import yumi.music.model.CatalogItem;
import yumi.music.model.Song;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** QQ 音乐车载风：2 列大卡片墙（推荐/歌单/电台/歌手） */
public class GridCardAdapter extends BaseAdapter {
    /** v334：歌手卡片在部分 ROM 上被 GridView 的 itemClick 吞掉，直接给卡片挂点击回调。 */
    public interface OnCardClickListener {
        void onCardClick(int position);
    }

    /** 歌单卡片右下角爱心：由页面提供收藏状态和切换动作。 */
    public interface OnCatalogFavListener {
        boolean isFav(CatalogItem item);
        void onToggleFav(CatalogItem item);
    }

    private OnCardClickListener cardClickListener;
    private OnCatalogFavListener catalogFavListener;
    private boolean stagger = false;
    private boolean horizontal = false;
    private int coverDp = 170;
    private boolean tapeMode = false;


    public static final int TYPE_CATALOG = 0;   // 歌单/电台
    public static final int TYPE_ARTIST = 1;    // 歌手
    public static final int TYPE_SONG = 2;      // v334 磁带舱：推荐页四张磁带卡（歌曲）

    private List<Object> data = new ArrayList<Object>();
    private int type = TYPE_CATALOG;
    private int accent = 0xFF2FC6C6;
    private boolean lightBg = false;

    public void setLightBg(boolean light) {
        if (lightBg == light) return;
        lightBg = light;
        notifyDataSetChanged();
    }

    public void setCatalogs(List<CatalogItem> list) {
        type = TYPE_CATALOG;
        data.clear();
        if (list != null) data.addAll(list);
        notifyDataSetChanged();
    }

    public void setArtists(List<ArtistItem> list) {
        type = TYPE_ARTIST;
        data.clear();
        if (list != null) data.addAll(list);
        notifyDataSetChanged();
    }

    /** v334：磁带舱推荐页的歌曲卡。 */
    public void setSongs(List<Song> list) {
        type = TYPE_SONG;
        data.clear();
        if (list != null) data.addAll(list);
        notifyDataSetChanged();
    }

    public void setAccent(int c) {
        if (accent == c) return; // 避免主题刷新重复绑定
        accent = c;
        notifyDataSetChanged();
    }

    public void setOnCardClickListener(OnCardClickListener l) {
        cardClickListener = l;
    }

    public void setOnCatalogFavListener(OnCatalogFavListener l) {
        catalogFavListener = l;
        notifyDataSetChanged();
    }

    /** 磁贴模式：按位置做不等高（错落网格） */
    public void setStagger(boolean st) {
        if (stagger == st) return;
        stagger = st;
        notifyDataSetChanged();
    }

    /** 列表模式：改用横向条目（左图右文） */
    public void setHorizontal(boolean h) {
        if (horizontal == h) return;
        horizontal = h;
        notifyDataSetChanged();
    }

    /** 卡片封面高度（按界面风格切换） */
    /** 磁带舱：卡片改成米白磁带标签底，文字转深色。 */
    public void setTapeMode(boolean on) {
        if (tapeMode == on) return;
        tapeMode = on;
        notifyDataSetChanged();
    }

    public void setCoverHeight(int dpValue) {
        int v = dpValue <= 0 ? 170 : dpValue;
        if (v == coverDp) return;
        coverDp = v;
        notifyDataSetChanged();
    }

    public int getCount() {
        return data.size();
    }

    public Object getItem(int position) {
        return data.get(position);
    }

    public long getItemId(int position) {
        return position;
    }

    /** v199：卡片按下态（主题色微光 + 圆角），替代无反馈 */
    private StateListDrawable pressBg(float density) {
        float r = 14f * density;
        GradientDrawable n = new GradientDrawable();
        n.setShape(GradientDrawable.RECTANGLE);
        n.setCornerRadius(r);
        n.setColor(Color.TRANSPARENT);
        GradientDrawable p = new GradientDrawable();
        p.setShape(GradientDrawable.RECTANGLE);
        p.setCornerRadius(r);
        p.setColor((accent & 0xFFFFFF) | 0x3A000000);
        p.setStroke(Math.max(1, (int) density), (accent & 0xFFFFFF) | 0x99000000);
        StateListDrawable st = new StateListDrawable();
        st.addState(new int[]{android.R.attr.state_pressed}, p);
        st.addState(new int[]{}, n);
        return st;
    }

    /** 磁带标签卡：米白底 + 细描边 + 按下态。 */
    private StateListDrawable tapeCardBg(float density) {
        GradientDrawable n = new GradientDrawable();
        n.setCornerRadius(14f * density);
        n.setColor(0xFFE8DFCD);
        n.setStroke(Math.max(1, (int) density), 0xFFB9AA91);
        GradientDrawable p = new GradientDrawable();
        p.setCornerRadius(14f * density);
        p.setColor(0xFFF2EBDD);
        p.setStroke(Math.max(1, (int) (1.2f * density + 0.5f)), accent);
        StateListDrawable st = new StateListDrawable();
        st.addState(new int[]{android.R.attr.state_pressed}, p);
        st.addState(new int[]{}, n);
        return st;
    }

    /** v297：卡片右下播放圆底按当前 accent 重建，不能再用 XML 里写死的旧青绿 */
    private GradientDrawable playCircle(float density) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor((accent & 0x00FFFFFF) | 0x33000000);
        g.setStroke(Math.max(1, (int) (1.5f * density + 0.5f)), accent);
        return g;
    }

    public View getView(int position, View convertView, ViewGroup parent) {
        View v;
        Holder h;
        if (convertView == null || (((Holder) convertView.getTag()).row != horizontal)) {
            if (horizontal) {
                v = LayoutInflater.from(parent.getContext())
                        .inflate(R.layout.item_catalog, parent, false);
                h = new Holder();
                h.row = true;
                h.img = (ImageView) v.findViewById(R.id.itemPic);
                h.play = (ImageView) v.findViewById(R.id.itemPlayBadge);
                h.name = (TextView) v.findViewById(R.id.itemName);
                h.sub = (TextView) v.findViewById(R.id.itemDesc);
                h.fav = (ImageView) v.findViewById(R.id.itemFav);
            } else {
                v = LayoutInflater.from(parent.getContext())
                        .inflate(R.layout.item_grid_card, parent, false);
                h = new Holder();
                h.row = false;
                h.pic = (FrameLayout) v.findViewById(R.id.gridCardPicBox);
                h.img = (ImageView) v.findViewById(R.id.gridCardPic);
                h.play = (ImageView) v.findViewById(R.id.gridCardPlay);
                h.name = (TextView) v.findViewById(R.id.gridCardName);
                h.sub = (TextView) v.findViewById(R.id.gridCardSub);
                h.badge = (TextView) v.findViewById(R.id.gridCardBadge);
                h.fav = (ImageView) v.findViewById(R.id.gridCardFav);
            }
            v.setTag(h);
        } else {
            v = convertView;
            h = (Holder) v.getTag();
        }

        float density = v.getResources().getDisplayMetrics().density;
        if (h.bgAccent != accent || h.bgTape != tapeMode || h.bgDensity != density) {
            h.bgAccent = accent;
            h.bgTape = tapeMode;
            h.bgDensity = density;
            h.normalBg = null;
            h.playBg = null;
            h.badgeBg = null;
        }
        if (!horizontal) {
            if (h.normalBg == null) {
                h.normalBg = tapeMode ? tapeCardBg(density) : pressBg(density);
            }
            v.setBackgroundDrawable(h.normalBg);
        }
        Object o = data.get(position);
        CatalogItem catalog = null;
        String name = "", sub = "", pic = "";
        if (type == TYPE_CATALOG && o instanceof CatalogItem) {
            CatalogItem it = (CatalogItem) o;
            catalog = it;
            name = it.name == null ? "" : it.name;
            sub = it.desc == null ? "" : it.desc;
            pic = it.picUrl == null ? "" : it.picUrl;
        } else if (type == TYPE_ARTIST && o instanceof ArtistItem) {
            ArtistItem it = (ArtistItem) o;
            name = it.name == null ? "" : it.name;
            sub = "作品 " + it.musicSize + " 首";
            pic = it.picUrl == null ? "" : it.picUrl;
        } else if (type == TYPE_SONG && o instanceof Song) {
            Song it = (Song) o;
            name = it.name == null ? "" : it.name;
            String artist = (it.artist == null || it.artist.length() == 0) ? "未知歌手" : it.artist;
            sub = artist + " · " + it.durationText();
            pic = it.picUrl == null ? "" : it.picUrl;
        }

        float dens = parent.getContext().getResources().getDisplayMetrics().density;
        int hDp = coverDp;
        if (stagger && !h.row) hDp = (position % 3 == 0) ? 248 : 112;
        int coverPxH = (int) (hDp * dens + 0.5f);
        if (!h.row) {
            ViewGroup.LayoutParams ilp = h.img.getLayoutParams();
            if (ilp != null && ilp.height != coverPxH) {
                ilp.height = coverPxH;
                h.img.setLayoutParams(ilp);
            }
            h.name.setTextSize(hDp >= 220 ? 16 : (hDp <= 140 ? 12 : 14));
            h.sub.setTextSize(hDp >= 220 ? 12 : 11);
        }
        if (h.badge != null) {
            if (tapeMode && !h.row) {
                if (h.badgeBg == null) {
                    int bd = (int) (dens * 3 + 0.5f);
                    GradientDrawable bg = new GradientDrawable();
                    bg.setColor(0xFF1C1916);
                    bg.setCornerRadius(bd);
                    h.badgeBg = bg;
                }
                h.badge.setBackgroundDrawable(h.badgeBg);
                if (type == TYPE_SONG) h.badge.setText("A" + (position + 1));
                else if (type == TYPE_ARTIST) h.badge.setText("ART " + (position + 1));
                else h.badge.setText("SIDE " + (position + 1));
                h.badge.setTextColor(0xFFE8DFCD);
                h.badge.setVisibility(View.VISIBLE);
            } else {
                h.badge.setVisibility(View.GONE);
            }
        }
        if (tapeMode && !h.row) {
            h.name.setTextColor(0xFF1C1916);
            h.sub.setTextColor(0xFF6B5F50);
        } else {
            h.name.setTextColor(lightBg ? 0xFF222326 : 0xFFFFFFFF);
            h.sub.setTextColor(lightBg ? 0xFF6B7078 : 0xB3FFFFFF);
        }
        h.name.setText(name);
        h.sub.setText(sub);
        if (h.fav != null) {
            if (catalog != null && catalog.type == 1 && catalogFavListener != null) {
                h.fav.setVisibility(View.VISIBLE);
                if (h.favBg == null) {
                    GradientDrawable fg = new GradientDrawable();
                    fg.setShape(GradientDrawable.OVAL);
                    fg.setColor(0x66000000);
                    fg.setStroke(Math.max(1, (int) (dens * 0.8f)), 0x44FFFFFF);
                    h.favBg = fg;
                }
                h.fav.setBackgroundDrawable(h.favBg);
                boolean on = catalogFavListener.isFav(catalog);
                h.fav.setImageBitmap(IconFactory.starRound(on ? accent : 0xFFFFFFFF,
                        (int) (20 * dens + 0.5f), on));
                final CatalogItem favItem = catalog;
                h.fav.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View view) {
                        if (catalogFavListener != null) {
                            catalogFavListener.onToggleFav(favItem);
                            notifyDataSetChanged();
                        }
                    }
                });
            } else {
                h.fav.setVisibility(View.GONE);
                h.fav.setOnClickListener(null);
            }
        }
        try {
            if (!h.row) {
                if (h.playBg == null) h.playBg = playCircle(dens);
                h.play.setBackgroundDrawable(h.playBg);
            }
            int ph = h.play.getLayoutParams() != null ? h.play.getLayoutParams().height : 0;
            if (ph <= 0) ph = 56;
            if (h.playAccent != accent || h.playPx != ph) {
                h.playAccent = accent;
                h.playPx = ph;
                h.play.setImageBitmap(IconFactory.iconRound(IconFactory.PLAY, accent, ph));
            }
        } catch (Exception e) {
        }

        final String key = name;
        final ImageView iv = h.img;
        final android.content.Context ctx = iv.getContext();
        final int coverPx = (int) (hDp * ctx.getResources().getDisplayMetrics().density + 0.5f);
        if (pic.length() > 0) {
            Bitmap cached = CoverCache.get(pic);
            if (cached != null) {
                iv.setImageBitmap(CoverCache.rounded(cached, 14));
            } else {
                CoverCache.load(pic, new CoverCache.Callback() {
                    public void onResult(Bitmap bmp) {
                        if (iv == null) return;
                        if (bmp == null) bmp = yumi.music.DefaultCover.get(ctx, key, coverPx);
                        if (bmp != null) iv.setImageBitmap(CoverCache.rounded(bmp, 14));
                    }
                });
            }
        } else {
            Bitmap def = yumi.music.DefaultCover.get(ctx, key, coverPx);
            if (def != null) {
                iv.setImageBitmap(CoverCache.rounded(def, 14));
            } else {
                iv.setImageDrawable(null);
                iv.setBackgroundColor(Color.parseColor("#FF3A3F46"));
            }
        }
        // v334：歌手卡片直接消费点击，绕开 GridView itemClick 被复用子 View/ROM 吞掉的问题。
        if (type == TYPE_ARTIST || type == TYPE_SONG) {
            final int pos = position;
            v.setClickable(true);
            v.setOnClickListener(new View.OnClickListener() {
                public void onClick(View view) {
                    if (cardClickListener != null) cardClickListener.onCardClick(pos);
                }
            });
        } else {
            v.setOnClickListener(null);
            v.setClickable(false);
        }
        return v;
    }

    static class Holder {
        boolean row;
        FrameLayout pic;
        ImageView img, play, fav;
        TextView name, sub, badge;
        int bgAccent = -1;
        boolean bgTape;
        float bgDensity = -1f;
        StateListDrawable normalBg;
        GradientDrawable playBg, badgeBg, favBg;
        int playAccent = -1;
        int playPx = -1;
    }
}
