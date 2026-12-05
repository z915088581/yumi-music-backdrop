package yumi.music.adapter;
import yumi.music.R;
import yumi.music.model.Lyric;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;

import java.util.List;

/** 歌词列表适配器：当前行橙色高亮放大 */
public class LyricAdapter extends BaseAdapter {

    private List<Lyric> data;
    private int current = -1;

    private int accent = 0xFF00E5D6;
    /** 普通歌词行也带主题色（强调色 40% 透明），-1 表示未设置 */
    private int accentDim = -1;
    private boolean light = false;
    /** 普通行文字色（跟随全局文字主题，-1 用内置） */
    private int toneColor = -1;

    public LyricAdapter(List<Lyric> data) {
        this.data = data;
    }

    public void setAccent(int c) {
        if (accent == c) return;
        accent = c;
        accentDim = 0x8C000000 | (c & 0xFFFFFF);
        notifyDataSetChanged();
    }

    /** 普通行文字色跟随文字主题 */
    public void setToneColor(int c) {
        if (toneColor == c) return;
        toneColor = c;
        notifyDataSetChanged();
    }

    /** 浅色皮肤：深色歌词文字 */
    public void setLightBg(boolean l) {
        if (light == l) return;
        light = l;
        notifyDataSetChanged();
    }

    private int dimColor() {
        if (toneColor >= 0) return toneColor;
        return light ? 0xFF4A4E55 : 0xB3FFFFFF;
    }

    public void setData(List<Lyric> d) {
        data = d;
        current = -1;
        notifyDataSetChanged();
    }

    public void setCurrent(int i) {
        if (current == i) return;
        current = i;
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

    public View getView(int position, View convertView, ViewGroup parent) {
        TextView tv;
        if (convertView == null) {
            tv = (TextView) LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_lyric, parent, false);
        } else {
            tv = (TextView) convertView;
        }
        Lyric L = data.get(position);
        String txt = L.text;
        if (L.trans != null && L.trans.length() > 0) {
            txt = txt + "\n" + L.trans;
        }
        tv.setText(txt);
        boolean cur = position == current;
        // 普通行也带主题色（强调色半透明），高亮行为强调色
        int normalColor = accentDim >= 0 ? accentDim : dimColor();
        tv.setTextColor(cur ? accent : normalColor);
        // v274：点击/按压歌词不再出现系统默认黄色高亮
        tv.setHighlightColor((accent & 0x00FFFFFF) | 0x33000000);
        tv.setTextSize(cur ? 24 : 19);
        tv.setAlpha(cur ? 1.0f : 0.8f);
        return tv;
    }
}
