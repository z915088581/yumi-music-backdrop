package yumi.music.store;

import android.content.Context;
import android.content.SharedPreferences;

/** 界面风格持久化：0..10 内置结构风格，11 磁带舱 */
public class UiStyleStore {

    private static final String NAME = "yumi_ui_style";
    private static final String KEY = "style";
    private static final String KEY_CONFIG = "cloud_ui_config";

    private final SharedPreferences sp;

    public UiStyleStore(Context ctx) {
        sp = ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    public int get() {
        return sp.getInt(KEY, 0);
    }

    public void set(int style) {
        sp.edit().putInt(KEY, style).remove(KEY_CONFIG).commit();
    }

    public void set(int style, String config) {
        android.content.SharedPreferences.Editor e = sp.edit().putInt(KEY, style);
        if (config == null || config.trim().length() == 0) e.remove(KEY_CONFIG);
        else e.putString(KEY_CONFIG, config);
        e.commit();
    }

    /** 云端 UI 参数 JSON；为空表示普通内置风格。 */
    public String getConfig() {
        return sp.getString(KEY_CONFIG, "");
    }
}
