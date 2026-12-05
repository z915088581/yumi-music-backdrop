package yumi.music.store;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;

/**
 * v355：用 activity-alias 真正切换桌面图标。
 * SplashActivity 本身不再挂 LAUNCHER；四个 alias 里只有一个 enabled，
 * 主题商店选图标时只改 alias 开关，返回桌面就能看到新图标。
 */
public class LauncherIconManager {
    public static final String[] ALIASES = {
            ".IconDefault", ".IconAmber", ".IconMint", ".IconViolet",
            ".IconIce", ".IconCoral", ".IconGold", ".IconSilver"
    };
    public static final int[] ICON_RES = {
            yumi.music.R.drawable.icon_style_brand,
            yumi.music.R.drawable.icon_style_amber,
            yumi.music.R.drawable.icon_style_mint,
            yumi.music.R.drawable.icon_style_violet,
            yumi.music.R.drawable.icon_style_ice,
            yumi.music.R.drawable.icon_style_coral,
            yumi.music.R.drawable.icon_style_gold,
            yumi.music.R.drawable.icon_style_silver
    };
    private static final String PREFS = "yumi_launcher_icon";
    private static final String KEY = "index";

    public static void apply(Context c, int index) {
        if (c == null) return;
        if (index < 0 || index >= ALIASES.length) index = 0;
        PackageManager pm = c.getPackageManager();
        String pkg = c.getPackageName();
        for (int i = 0; i < ALIASES.length; i++) {
            try {
                ComponentName cn = new ComponentName(pkg, pkg + ALIASES[i]);
                pm.setComponentEnabledSetting(cn,
                        i == index ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                                : PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP);
            } catch (Throwable ignored) { }
        }
        try {
            c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                    .putInt(KEY, index).apply();
        } catch (Throwable ignored) { }
    }

    public static int get(Context c) {
        try {
            return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY, 0);
        } catch (Throwable t) {
            return 0;
        }
    }
}
