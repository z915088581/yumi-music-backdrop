package yumi.music.store;

import android.content.Context;

import java.io.File;

/** 商店图标包：保存到 files/app_icon.png，用于最近任务/应用内品牌图标。 */
public class AppIconStore {
    public static File file(Context c) {
        return new File(c.getFilesDir(), "app_icon.png");
    }

    public static boolean has(Context c) {
        File f = file(c);
        return f.exists() && f.length() > 0;
    }

    public static void clear(Context c) {
        try { file(c).delete(); } catch (Throwable ignored) { }
    }
}
