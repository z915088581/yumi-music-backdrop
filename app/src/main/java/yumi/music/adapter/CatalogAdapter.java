package yumi.music.adapter;
import yumi.music.CoverCache;
import yumi.music.IconFactory;
import yumi.music.R;
import yumi.music.model.CatalogItem;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.List;

/** 歌单 / 电台卡片适配器：封面异步加载（缓存） */
public class CatalogAdapter extends BaseAdapter {

    private List<CatalogItem> data;
    private boolean light = false;

    public CatalogAdapter(List<CatalogItem> data) {
        this.data = data;
    }

    public void setData(List<CatalogItem> d) {
        data = d;
        notifyDataSetChanged();
    }

    /** 浅色皮肤：深色文字 */
    public void setLightBg(boolean l) {
        if (light == l) return;
        light = l;
        notifyDataSetChanged();
    }

    private static float density = 0f;

    private int dp2(int d) {
        if (density <= 0f) {
            density = android.content.res.Resources.getSystem().getDisplayMetrics().density;
        }
        return Math.round(density * d);
    }

    private int textColor() {
        return light ? 0xFF222326 : 0xFFFFFFFF;
    }

    private int dimColor() {
        return light ? 0xFF6B7078 : 0xB3FFFFFF;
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

    private static Bitmap sPlayBadge;
    private static int sPlayBadgePx = -1;

    public View getView(final int position, View convertView, ViewGroup parent) {
        View v = convertView;
        final Holder h;
        if (v == null) {
            v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_catalog, parent, false);
            h = new Holder();
            h.name = (TextView) v.findViewById(R.id.itemName);
            h.desc = (TextView) v.findViewById(R.id.itemDesc);
            h.pic = (ImageView) v.findViewById(R.id.itemPic);
            h.badge = (ImageView) v.findViewById(R.id.itemPlayBadge);
            v.setTag(h);
            if (h.pic != null) {
                h.pic.setBackgroundColor(Color.parseColor("#333436"));
            }
        } else {
            h = (Holder) v.getTag();
        }
        final CatalogItem item = data.get(position);
        TextView tvName = h.name;
        TextView tvDesc = h.desc;
        final ImageView iv = h.pic;
        ImageView badge = h.badge;
        int badgePx = dp2(18);
        if (badge != null && (sPlayBadge == null || sPlayBadgePx != badgePx)) {
            sPlayBadge = IconFactory.icon(IconFactory.PLAY,
                    Color.parseColor("#E6FFFFFF"), badgePx);
            sPlayBadgePx = badgePx;
        }
        if (badge != null) badge.setImageBitmap(sPlayBadge);

        tvName.setText(item.name);
        tvName.setTextColor(textColor());
        tvDesc.setText(item.desc);
        tvDesc.setTextColor(dimColor());
        iv.setImageDrawable(null);

        if (item.picUrl != null && item.picUrl.length() > 0) {
            final String url = item.picUrl;
            iv.setTag(url);
            final int radius = (int) (8 * parent.getContext().getResources().getDisplayMetrics().density);
            Bitmap hit = CoverCache.get(url);
            if (hit != null) {
                iv.setImageBitmap(CoverCache.rounded(hit, radius));
            } else {
                CoverCache.load(url, new CoverCache.Callback() {
                    public void onResult(Bitmap bmp) {
                        if (bmp != null && url.equals(iv.getTag())) {
                            iv.setImageBitmap(CoverCache.rounded(bmp, radius));
                        }
                    }
                });
            }
        }
        return v;
    }

    static class Holder {
        TextView name, desc;
        ImageView pic, badge;
    }
}
