package yumi.music.store;

import android.content.Context;
import android.content.SharedPreferences;

/** 启动图风格：0 呼吸环 / 1 声波 / 2 唱片 / 3 极简文字 / 4 轨道 / 5 环形频谱 / 6 磁带卡座 / 7 MAC 窗口 */
public class SplashStyleStore {
    private SharedPreferences sp;
    public SplashStyleStore(Context c) {
        sp = c.getSharedPreferences("yumi_splash", Context.MODE_PRIVATE);
    }
    public int get() {
        int v = sp.getInt("style", 0);
        return (v < 0 || v > 8) ? 0 : v;
    }
    public void set(int v) {
        if (v < 0 || v > 8) v = 0;
        sp.edit().putInt("style", v).apply();
    }
}
