package yumi.music.adapter;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.List;

import yumi.music.CoverCache;
import yumi.music.R;
import yumi.music.model.MiyoUser;

/** v435：站内用户搜索结果行。 */
public class UserAdapter extends BaseAdapter {

    private List<MiyoUser> data;
    private boolean light;
    private final List<String> following;

    public UserAdapter(List<MiyoUser> list, List<String> followingIds) {
        data = list;
        following = followingIds;
    }

    public void setData(List<MiyoUser> list) {
        data = list;
        notifyDataSetChanged();
    }

    public void setLightBg(boolean l) {
        if (light == l) return;
        light = l;
        notifyDataSetChanged();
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
                    .inflate(R.layout.item_user, parent, false);
        }
        MiyoUser u = data.get(position);
        TextView av = (TextView) v.findViewById(R.id.userAvatar);
        TextView name = (TextView) v.findViewById(R.id.userName);
        TextView meta = (TextView) v.findViewById(R.id.userMeta);
        TextView bio = (TextView) v.findViewById(R.id.userBio);
        TextView action = (TextView) v.findViewById(R.id.userAction);
        av.setText(u.nick.length() > 0 ? u.nick.substring(0, 1) : "Y");
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        int[] colors = {0xFF2E8BFF, 0xFF6E5DFF, 0xFF14A88E, 0xFFD06BFF, 0xFFFF7A45};
        int colorIdx = (u.id.hashCode() & 0x7fffffff) % colors.length;
        g.setColor(colors[colorIdx]);
        av.setBackgroundDrawable(g);
        name.setText(u.nick);
        name.setTextColor(light ? 0xFF20242A : 0xFFFFFFFF);
        meta.setText("ID " + u.id + (u.bot ? " · 音乐同好" : "")
                + (u.prefs.length() > 0 ? " · " + u.prefs : ""));
        meta.setTextColor(light ? 0xFF6B7078 : 0xB3FFFFFF);
        bio.setText(u.bio.length() == 0 ? "他还没有写签名" : u.bio);
        bio.setTextColor(light ? 0x99555B63 : 0x88FFFFFF);
        boolean followed = following != null && following.contains(u.id);
        action.setText(followed ? "已关注" : "关注");
        action.setTextColor(followed ? (light ? 0xFF7A828C : 0x99FFFFFF) : 0xFF2E8BFF);
        return v;
    }
}
