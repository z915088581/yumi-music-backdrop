package yumi.music.store;

import android.content.Context;
import android.content.SharedPreferences;

/** 手机竖屏版开关 + 手机版专属布局参数 */
public class PhoneModeStore {
    public static final int DRAWER_LEFT = 0;
    public static final int DRAWER_RIGHT = 1;

    private SharedPreferences sp;

    public PhoneModeStore(Context c) {
        sp = c.getSharedPreferences("yumi_phone", Context.MODE_PRIVATE);
    }

    public boolean isOn() {
        return sp.getBoolean("phone_mode", false);
    }

    public void set(boolean on) {
        sp.edit().putBoolean("phone_mode", on).apply();
    }

    /** 侧滑栏位置：左 / 右，二选一 */
    public int getDrawerSide() {
        return sp.getInt("drawer_side", DRAWER_LEFT);
    }

    public void setDrawerSide(int side) {
        sp.edit().putInt("drawer_side", side == DRAWER_RIGHT ? DRAWER_RIGHT : DRAWER_LEFT).apply();
    }

    public boolean isLeftDrawer() {
        return getDrawerSide() == DRAWER_LEFT;
    }

    public boolean isRightDrawer() {
        return getDrawerSide() == DRAWER_RIGHT;
    }

    /** 头像序号（个人资料里的默认头像） */
    public int getAvatar() {
        return sp.getInt("avatar", 0);
    }

    public void setAvatar(int idx) {
        sp.edit().putInt("avatar", idx).apply();
    }
}
