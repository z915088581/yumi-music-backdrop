package yumi.music.adapter;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import yumi.music.R;
import yumi.music.store.SkinStore;

/** 皮肤选择适配器：渐变预览色卡 + 名称 + 选中强调色边框 */
public class SkinAdapter extends BaseAdapter {

    private int selected = 0;
    private int accent = 0xFF00E5D6;

    public SkinAdapter(int accentColor) {
        accent = accentColor;
    }

    public void setAccent(int accentColor) {
        if (accent == accentColor) return;
        accent = accentColor;
        notifyDataSetChanged();
    }

    public void setSelected(int i) {
        if (selected == i) return;
        selected = i;
        notifyDataSetChanged();
    }

    public int getCount() {
        return SkinStore.SKINS.length;
    }

    public Object getItem(int position) {
        return SkinStore.SKINS[position];
    }

    public long getItemId(int position) {
        return position;
    }

    public View getView(int position, View convertView, ViewGroup parent) {
        SkinStore.Skin skin = SkinStore.SKINS[position];
        boolean active = position == selected;

        LinearLayout box = new LinearLayout(parent.getContext());
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        int pad = (int) (8 * parent.getContext().getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad, pad, pad);

        // 渐变预览块
        FrameLayout preview = new FrameLayout(parent.getContext());
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{skin.bgStart, skin.bgEnd});
        g.setCornerRadius(10 * parent.getContext().getResources().getDisplayMetrics().density);
        if (active) {
            g.setStroke((int) (3 * parent.getContext().getResources().getDisplayMetrics().density),
                    accent);
        } else {
            g.setStroke(1, Color.parseColor("#33FFFFFF"));
        }
        int size = (int) (96 * parent.getContext().getResources().getDisplayMetrics().density);
        preview.setBackgroundDrawable(g);
        box.addView(preview, new LinearLayout.LayoutParams(size, size));

        // 名称
        TextView tv = new TextView(parent.getContext());
        tv.setText(skin.name);
        tv.setTextSize(12);
        tv.setTextColor(active ? accent : (skin.light ? Color.parseColor("#FF6B7078") : Color.parseColor("#B3FFFFFF")));
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(0, (int) (6 * parent.getContext().getResources().getDisplayMetrics().density), 0, 0);
        box.addView(tv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        return box;
    }
}
