package yumi.music.store;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.File;

/** 主页图标：默认 p0_0 为 Apple 标，其余为精选 SVG（assets/icons/home/p0_*.svg，运行时解析绘制） */
public class HomeIconStore {
    private SharedPreferences sp;
    public HomeIconStore(Context c) {
        sp = c.getSharedPreferences("yumi_home_icon", Context.MODE_PRIVATE);
    }
    /** v227 起图标收敛为一个精选包 p0_*，该方法恒返回 0 */
    public int getPack() {
        return 0;
    }

    public void setPack(int p) {
        sp.edit().putInt("pack", 0).apply();
    }

    public int get() {
        int v = sp.getInt("variant", 0);
        return (v < 0 || v > 7) ? 0 : v;
    }
    public void set(int v) {
        if (v < 0 || v > 7) v = 0;
        sp.edit().putInt("variant", v).apply();
    }

    /** 商店下载的自定义小房子；为空则用内置 SVG */
    public File customFile(Context c) {
        File f = new File(c.getFilesDir(), "custom_home_icon.png");
        return (f.exists() && f.length() > 0) ? f : null;
    }

    public void setCustomFile(File src, Context c) {
        try {
            File dst = new File(c.getFilesDir(), "custom_home_icon.png");
            copy(src, dst);
        } catch (Throwable ignored) { }
    }

    public void clearCustom(Context c) {
        try { new File(c.getFilesDir(), "custom_home_icon.png").delete(); } catch (Throwable ignored) { }
    }

    private static void copy(File src, File dst) throws java.io.IOException {
        java.io.FileInputStream in = new java.io.FileInputStream(src);
        java.io.FileOutputStream out = new java.io.FileOutputStream(dst);
        byte[] b = new byte[8192];
        int n;
        while ((n = in.read(b)) > 0) out.write(b, 0, n);
        in.close();
        out.close();
    }


    /** v412 一次性迁移：MAC/旧版可能停在别的房子款，统一落到第 1 款 Apple 标。 */
    public void ensureV412Apple() {
        if (sp.getBoolean("mig_v412_apple", false)) return;
        sp.edit().putInt("variant", 0).putBoolean("mig_v412_apple", true).apply();
    }

    /** v227 一次性迁移：清掉旧的 pack 值，固定读 p0_* */
    public void ensureV227() {
        if (sp.getBoolean("mig_v227", false)) return;
        sp.edit().putInt("pack", 0).putBoolean("mig_v227", true).apply();
    }

    /** v225 一次性迁移：用户定稿用第 1 款「经典坡顶」，升级后强制落到 0 号 */
    public void ensureV225Default() {
        if (sp.getBoolean("mig_v225", false)) return;
        sp.edit().putInt("variant", 0).putBoolean("mig_v225", true).apply();
    }
}
