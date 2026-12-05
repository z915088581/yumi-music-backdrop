package yumi.music.store;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;

import java.io.File;

/**
 * v188 品牌字样（YUMI）字体：内置 5 套真字体（assets/fonts，已做拉丁子集，单个 4~7KB）
 * 0 默认系统粗 / 1 Bebas Neue 超窄 / 2 Orbitron 科技 / 3 Audiowide 复古 /
 * 4 Rajdhani 仪表 / 5 Cinzel 古典衬线
 */
public class BrandFontStore {

    public static final int COUNT = 14;

    private static final String[] FILES = {
            null, "fonts/bebas.ttf", "fonts/orbitron.ttf",
            "fonts/audiowide.ttf", "fonts/rajdhani.ttf", "fonts/cinzel.ttf",
            "fonts/montserrat.ttf", "fonts/poppins.ttf",
            "fonts/montserrat_it.ttf", "fonts/poppins_it.ttf",
            "fonts/bebas_it.ttf", "fonts/orbitron_it.ttf", "fonts/inter_mac.ttf",
            "fonts/inter_mac.ttf"
    };
    private static final String[] LABELS = {
            "默认", "超窄", "科技", "复古", "仪表", "古典", "几何", "圆润",
            "几何斜", "圆润斜", "超窄斜", "科技斜", "MAC SF", "iPhone SF"
    };
    private static final Typeface[] CACHE = new Typeface[COUNT];

    private final SharedPreferences sp;

    public BrandFontStore(Context c) {
        sp = c.getSharedPreferences("yumi_brand", Context.MODE_PRIVATE);
    }

    public int get() {
        int v = sp.getInt("font", 0);
        return (v < 0 || v >= COUNT) ? 0 : v;
    }

    public void set(int v) {
        if (v < 0 || v >= COUNT) v = 0;
        sp.edit().putInt("font", v).apply();
    }

    /** 商店下载的 YUMI 字体；存在时优先于内置字体 */
    public File customFile(Context c) {
        File f = new File(c.getFilesDir(), "yumi_font.ttf");
        return (f.exists() && f.length() > 0) ? f : null;
    }

    public void setCustomFile(File src, Context c) {
        try {
            File dst = new File(c.getFilesDir(), "yumi_font.ttf");
            java.io.FileInputStream in = new java.io.FileInputStream(src);
            java.io.FileOutputStream out = new java.io.FileOutputStream(dst);
            byte[] b = new byte[8192];
            int n;
            while ((n = in.read(b)) > 0) out.write(b, 0, n);
            in.close();
            out.close();
        } catch (Throwable ignored) { }
    }

    public void clearCustom(Context c) {
        try { new File(c.getFilesDir(), "yumi_font.ttf").delete(); } catch (Throwable ignored) { }
    }

    public Typeface customTypeface(Context c) {
        File f = customFile(c);
        if (f == null) return null;
        try { return Typeface.createFromFile(f); } catch (Throwable t) { return null; }
    }

    public static String name(int i) {
        return (i >= 0 && i < COUNT) ? LABELS[i] : LABELS[0];
    }

    /** 取字体（带缓存；资源缺失/系统不支持时回退到默认粗体，绝不崩） */
    public static synchronized Typeface typeface(Context c, int i) {
        if (i < 0 || i >= COUNT) i = 0;
        if (CACHE[i] != null) return CACHE[i];
        Typeface tf = null;
        if (i == 0) {
            tf = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD);
        } else if (c != null) {
            try {
                tf = Typeface.createFromAsset(c.getAssets(), FILES[i]);
            } catch (Throwable t) {
                tf = null;
            }
        }
        if (tf == null) tf = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD);
        CACHE[i] = tf;
        return tf;
    }

    /** 品牌字样只用于纯拉丁的短标题（含中文的文案继续用系统字体，避免缺字方块） */
    public static boolean isBrandText(CharSequence cs) {
        if (cs == null) return false;
        String s = cs.toString().trim();
        if (!s.startsWith("YUMI")) return false;
        if (s.length() > 14) return false;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch > 127 && ch != '\u00B7') return false;   // 允许中点
        }
        return true;
    }
}
