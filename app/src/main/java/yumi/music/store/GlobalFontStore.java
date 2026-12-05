package yumi.music.store;

import android.content.Context;
import android.graphics.Typeface;

import java.io.File;

/** 全局字体：商店下载的 ttf 放在 files/global_font.ttf，重启或回主界面后统一应用。 */
public class GlobalFontStore {
    private static Typeface cache;
    private static long cacheTime;

    public static File file(Context c) {
        return new File(c.getFilesDir(), "global_font.ttf");
    }

    public static boolean has(Context c) {
        File f = file(c);
        return f.exists() && f.length() > 0;
    }

    public static void clear(Context c) {
        try { file(c).delete(); } catch (Throwable ignored) { }
        cache = null;
        cacheTime = 0;
    }

    public static Typeface typeface(Context c) {
        File f = file(c);
        if (!f.exists() || f.length() <= 0) return null;
        long t = f.lastModified();
        if (cache != null && cacheTime == t) return cache;
        try {
            Typeface tf = Typeface.createFromFile(f);
            if (tf != null) {
                cache = tf;
                cacheTime = t;
            }
            return tf;
        } catch (Throwable e) {
            return null;
        }
    }
}
