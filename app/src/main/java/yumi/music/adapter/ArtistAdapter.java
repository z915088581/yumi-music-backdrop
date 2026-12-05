package yumi.music.adapter;

import android.content.Context;
import android.graphics.Bitmap;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

import yumi.music.CoverCache;
import yumi.music.R;
import yumi.music.model.ArtistItem;

/** 歌手列表适配器：圆头像 + 姓名 + 作品数 */
public class ArtistAdapter extends BaseAdapter {

    private List<ArtistItem> data;
    private boolean light = false;

    public ArtistAdapter(List<ArtistItem> list) {
        data = list;
    }

    public void setData(List<ArtistItem> list) {
        data = list;
        notifyDataSetChanged();
    }

    /** 浅色皮肤：深色文字 */
    public void setLightBg(boolean l) {
        if (light == l) return;
        light = l;
        notifyDataSetChanged();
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
        return data == null ? null : data.get(position);
    }

    public long getItemId(int position) {
        return position;
    }

    public View getView(int position, View convertView, ViewGroup parent) {
        View v = convertView;
        if (v == null) {
            v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_artist, parent, false);
        }
        ArtistItem a = data.get(position);

        final ImageView iv = (ImageView) v.findViewById(R.id.artistPic);
        TextView tvName = (TextView) v.findViewById(R.id.artistName);
        TextView tvInfo = (TextView) v.findViewById(R.id.artistInfo);

        Bitmap hit = CoverCache.get(a.picUrl);
        if (hit != null) {
            iv.setImageBitmap(CoverCache.circle(hit));
        } else {
            iv.setImageResource(R.drawable.bg_cover);
            final String url = a.picUrl;
            CoverCache.load(url, new CoverCache.Callback() {
                public void onResult(Bitmap bmp) {
                    if (bmp != null) {
                        iv.setImageBitmap(CoverCache.circle(bmp));
                    }
                }
            });
        }
        tvName.setText(a.name);
        tvName.setTextColor(textColor());
        tvInfo.setText("专辑 " + a.albumSize + " 张 · " + a.musicSize + " 首");
        tvInfo.setTextColor(dimColor());
        return v;
    }
}
