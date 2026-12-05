package yumi.music;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;

/**
 * v421：崩溃恢复后的历史版本下载页。
 *
 * 这个页面同样运行在 :crash 进程，所有列表数据内置，下载/安装全部独立完成，
 * 不依赖主程序的播放器、账号、皮肤或下载队列。低版本 APK 在发布时统一提升
 * versionCode，所以可以覆盖安装，不需要卸载当前版本。
 */
public class CrashHistoryActivity extends Activity {

    private static final int BG = 0xFFF3F4F7;
    private static final int CARD = 0xFFFFFFFF;
    private static final int TEXT = 0xFF1C1C1E;
    private static final int SUB = 0xFF6E6E73;
    private static final int BLUE = 0xFF0A84FF;
    private static final int GREEN = 0xFF34C759;
    private static final int BORDER = 0xFFE5E5EA;

    private final Handler ui = new Handler(Looper.getMainLooper());

    /** 历史版本清单：发布后只改这里或云端目录，不需要重新理解主程序。 */
    private static final Release[] RELEASES = {
            new Release("v420", "test_0.0.0.420",
                    "https://aka.doubaocdn.com/s/cJyGV08IoY", 28451195L,
                    "4afae999e8b5888f1dcffaf7a4bc849a",
                    "MAC 外观选择弹窗重做，侧栏底部搜索/账户/设置整理。"),
            new Release("v419", "test_0.0.0.419",
                    "https://aka.doubaocdn.com/s/F32bz0sKO2", 28364739L,
                    "7a7b4df93b8db71c7653be78dcd4f5f2",
                    "MAC 白色侧栏、内容窗和 Dock 底板生效。"),
            new Release("v418", "test_0.0.0.418",
                    "https://aka.doubaocdn.com/s/rgP6Azz9f9", 28364726L,
                    "7255dcd6618b3a2b121f3ef5c80c016c",
                    "继续修正 MAC 内容窗重铺顺序。"),
            new Release("v417", "test_0.0.0.417",
                    "https://aka.doubaocdn.com/s/ZVnBFmE3cn", 28262945L,
                    "70371436a0bcc3cfc27148afadd5d133",
                    "MAC 四外观切换与侧栏外观入口。"),
            new Release("v416", "test_0.0.0.416",
                    "https://aka.doubaocdn.com/s/y6ruYQtsVv", 28258736L,
                    "8797719963d55ff0817d79618d61ba03",
                    "MAC 首个结构改造版。"),
            new Release("v394", "test_0.0.0.394",
                    "https://aka.doubaocdn.com/s/3WLYnIU6at", 27863446L,
                    "ab7e73e224866dfdc95c2e1abac9417e",
                    "回滚版本，恢复稳定启动与播放。"),
            new Release("v393", "test_0.0.0.393",
                    "https://aka.doubaocdn.com/s/OONxu396Qk", 27825683L,
                    "80b0f9b20d3edbedf33e122c43b4df3f",
                    "MAC 整套主题上架与云端资源下载。"),
            new Release("v392", "test_0.0.0.392",
                    "https://aka.doubaocdn.com/s/tas3NIWNBn", 27626670L,
                    "68c7ab93a7b4d86c3b8f38501181e1e9",
                    "稳定版，歌手页与播放页细节修复。"),
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            applyWindow();
            setContentView(buildRoot());
        } catch (Throwable t) {
            try {
                TextView tv = new TextView(this);
                tv.setText("历史版本页加载失败\n\n请重新打开 YUMI，或到下载目录安装已下载的 APK。");
                tv.setTextSize(17);
                tv.setTextColor(TEXT);
                tv.setGravity(Gravity.CENTER);
                tv.setPadding(dp(24), dp(30), dp(24), dp(30));
                setContentView(tv);
            } catch (Throwable ignored) {
            }
        }
    }

    private void applyWindow() {
        try {
            Window w = getWindow();
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(BG));
            if (Build.VERSION.SDK_INT >= 21) {
                w.setStatusBarColor(BG);
                w.setNavigationBarColor(BG);
            }
            if (Build.VERSION.SDK_INT >= 23) {
                w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
            }
        } catch (Throwable ignored) {
        }
    }

    private View buildRoot() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(24), dp(22), dp(24), dp(26));
        scroll.addView(root, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 返回 + 标题
        TextView back = new TextView(this);
        back.setText("‹  返回修复");
        back.setTextSize(13);
        back.setTextColor(BLUE);
        back.setPadding(0, dp(8), dp(10), dp(8));
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                finish();
            }
        });
        root.addView(back, lp(-2, -2, 0, 8));

        TextView title = new TextView(this);
        title.setText("历史版本");
        title.setTextSize(26);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(TEXT);
        root.addView(title, lp(-2, -2, 0, 4));

        TextView sub = new TextView(this);
        sub.setText("下载并覆盖安装一个旧版本。这里的包已统一处理版本号，可直接覆盖当前版本，不需要卸载。");
        sub.setTextSize(13.5f);
        sub.setLineSpacing(dp(2), 1.0f);
        sub.setTextColor(SUB);
        root.addView(sub, lp(-2, -2, 0, 18));

        // 安全提示卡
        LinearLayout tip = new LinearLayout(this);
        tip.setOrientation(LinearLayout.VERTICAL);
        tip.setPadding(dp(16), dp(14), dp(16), dp(14));
        TextView tipTitle = new TextView(this);
        tipTitle.setText("恢复说明");
        tipTitle.setTextSize(13);
        tipTitle.setTypeface(Typeface.DEFAULT_BOLD);
        tipTitle.setTextColor(TEXT);
        tip.addView(tipTitle, lp(-2, -2, 0, 5));
        TextView tipBody = new TextView(this);
        tipBody.setText("下载完成后会调起系统安装器；安装会结束当前恢复页，这是正常现象。安装包保存在应用专属目录，可在文件管理里找到备份。");
        tipBody.setTextSize(12);
        tipBody.setLineSpacing(dp(2), 1.0f);
        tipBody.setTextColor(SUB);
        tip.addView(tipBody);
        GradientDrawable tipBg = new GradientDrawable();
        tipBg.setColor(0xFFEAF3FF);
        tipBg.setCornerRadius(dp(14));
        tip.setBackgroundDrawable(tipBg);
        root.addView(tip, lp(-1, -2, 0, 18));

        for (int i = 0; i < RELEASES.length; i++) {
            try {
                root.addView(buildRow(RELEASES[i]), lp(-1, -2, 0, 10));
            } catch (Throwable t) {
                // 单行失败不影响其他版本继续显示。
            }
        }

        TextView footer = new TextView(this);
        footer.setText("历史版本页与主程序隔离运行 · 下载使用独立连接");
        footer.setTextSize(10.5f);
        footer.setTextColor(0xFF9A9AA0);
        footer.setGravity(Gravity.CENTER);
        root.addView(footer, lp(-1, -2, 12, 0));

        return scroll;
    }

    private View buildRow(final Release rel) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(15), dp(16), dp(15));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);

        TextView ver = new TextView(this);
        ver.setText(rel.label);
        ver.setTextSize(17);
        ver.setTypeface(Typeface.DEFAULT_BOLD);
        ver.setTextColor(TEXT);
        head.addView(ver, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView size = new TextView(this);
        size.setText("  " + sizeText(rel.size));
        size.setTextSize(11);
        size.setTextColor(SUB);
        head.addView(size, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView spacer = new TextView(this);
        head.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1.0f));

        Button action = new Button(this);
        action.setText("下载");
        action.setTextSize(12);
        action.setAllCaps(false);
        action.setTextColor(Color.WHITE);
        GradientDrawable btnBg = new GradientDrawable();
        btnBg.setColor(BLUE);
        btnBg.setCornerRadius(dp(9));
        action.setBackgroundDrawable(btnBg);
        try {
            File cached = apkFile(rel);
            if (cached.exists() && cached.length() > 0) {
                action.setText("安装");
                GradientDrawable g = new GradientDrawable();
                g.setColor(GREEN);
                g.setCornerRadius(dp(9));
                action.setBackgroundDrawable(g);
            }
        } catch (Throwable ignored) {
        }
        action.setMinWidth(dp(72));
        action.setHeight(dp(34));
        head.addView(action, new LinearLayout.LayoutParams(dp(76), dp(34)));
        card.addView(head);

        TextView note = new TextView(this);
        note.setText(rel.notes);
        note.setTextSize(12);
        note.setLineSpacing(dp(1), 1.0f);
        note.setTextColor(SUB);
        note.setPadding(0, dp(7), 0, 0);
        card.addView(note);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(CARD);
        bg.setCornerRadius(dp(14));
        bg.setStroke(dp(1), BORDER);
        card.setBackgroundDrawable(bg);

        final Button button = action;
        button.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                File file = apkFile(rel);
                if (file.exists() && file.length() > 0) {
                    install(rel, file);
                } else {
                    download(rel, button);
                }
            }
        });
        return card;
    }

    private void download(final Release rel, final Button button) {
        button.setEnabled(false);
        button.setText("连接中");
        new Thread(new Runnable() {
            public void run() {
                HttpURLConnection conn = null;
                InputStream in = null;
                FileOutputStream out = null;
                File target = null;
                try {
                    target = apkFile(rel);
                    File dir = target.getParentFile();
                    if (dir != null && !dir.exists()) dir.mkdirs();
                    final File temp = new File(target.getAbsolutePath() + ".part");
                    URL url = new URL(rel.url);
                    conn = (HttpURLConnection) url.openConnection();
                    conn.setConnectTimeout(12000);
                    conn.setReadTimeout(20000);
                    conn.setInstanceFollowRedirects(true);
                    conn.setRequestProperty("User-Agent", "YUMI-MUSIC-CrashRescue");
                    int code = conn.getResponseCode();
                    if (code < 200 || code >= 300) {
                        throw new Exception("HTTP " + code);
                    }
                    long total = conn.getContentLength();
                    in = conn.getInputStream();
                    out = new FileOutputStream(temp);
                    byte[] buf = new byte[8192];
                    long done = 0;
                    int n;
                    long lastUi = 0;
                    while ((n = in.read(buf)) > 0) {
                        out.write(buf, 0, n);
                        done += n;
                        long now = System.currentTimeMillis();
                        if (now - lastUi > 220) {
                            lastUi = now;
                            final int pct = total > 0 ? (int) (done * 100 / total) : -1;
                            ui.post(new Runnable() {
                                public void run() {
                                    button.setText(pct >= 0 ? ("下载 " + pct + "%") : "下载中");
                                }
                            });
                        }
                    }
                    out.flush();
                    out.close();
                    out = null;
                    in.close();
                    in = null;
                    if (total > 0 && done != total) throw new Exception("下载不完整");
                    if (rel.md5 != null && rel.md5.length() == 32 && !rel.md5.equalsIgnoreCase(md5(temp))) {
                        throw new Exception("MD5 校验失败");
                    }
                    if (target.exists()) target.delete();
                    if (!temp.renameTo(target)) throw new Exception("无法写入安装包");
                    ui.post(new Runnable() {
                        public void run() {
                            button.setEnabled(true);
                            button.setText("安装");
                            GradientDrawable g = new GradientDrawable();
                            g.setColor(GREEN);
                            g.setCornerRadius(dp(9));
                            button.setBackgroundDrawable(g);
                            toast("下载完成，点「安装」继续");
                        }
                    });
                } catch (final Throwable t) {
                    if (target != null) {
                        try {
                            File temp = new File(target.getAbsolutePath() + ".part");
                            if (temp.exists()) temp.delete();
                        } catch (Throwable ignored) {
                        }
                    }
                    ui.post(new Runnable() {
                        public void run() {
                            button.setEnabled(true);
                            button.setText("重试");
                            toast("下载失败：" + safeMessage(t));
                        }
                    });
                } finally {
                    try {
                        if (out != null) out.close();
                    } catch (Throwable ignored) {
                    }
                    try {
                        if (in != null) in.close();
                    } catch (Throwable ignored) {
                    }
                    try {
                        if (conn != null) conn.disconnect();
                    } catch (Throwable ignored) {
                    }
                }
            }
        }, "yumi-history-download").start();
    }

    private void install(Release rel, File file) {
        try {
            String err = UpdateManager.install(this, file);
            if (err == null) {
                toast("已调起系统安装器");
            } else {
                showInstallHelp(rel, err);
            }
        } catch (Throwable t) {
            showInstallHelp(rel, safeMessage(t));
        }
    }

    private void showInstallHelp(final Release rel, String err) {
        try {
            AlertDialog.Builder b = new AlertDialog.Builder(this);
            b.setTitle("安装没有完成");
            b.setMessage("系统安装器返回：" + err + "\n\n如果提示版本过低，说明当前安装器仍在校验旧版本号。可以先卸载当前 YUMI，再点「安装」。");
            b.setPositiveButton("重新调起安装器", new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int which) {
                    install(rel, apkFile(rel));
                }
            });
            b.setNegativeButton("关闭", null);
            b.show();
        } catch (Throwable ignored) {
        }
    }

    private File apkFile(Release rel) {
        // ApkProvider 只枚举应用专属根目录下的 APK，这里必须放在根目录，
        // 不能放 history 子目录，否则系统安装器查不到文件。
        File dir = getExternalFilesDir(null);
        if (dir == null) dir = getFilesDir();
        if (!dir.exists()) dir.mkdirs();
        return new File(dir, "YUMI_" + rel.versionName + ".apk");
    }

    private String md5(File file) throws Exception {
        MessageDigest md = MessageDigest.getInstance("MD5");
        java.io.FileInputStream in = new java.io.FileInputStream(file);
        try {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
        } finally {
            in.close();
        }
        byte[] d = md.digest();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < d.length; i++) sb.append(String.format("%02x", d[i]));
        return sb.toString();
    }

    private String sizeText(long bytes) {
        if (bytes <= 0) return "";
        if (bytes >= 1024 * 1024) return String.format(java.util.Locale.US, "%.1f MB", bytes / 1048576f);
        return String.format(java.util.Locale.US, "%d KB", bytes / 1024);
    }

    private String safeMessage(Throwable t) {
        if (t == null) return "未知错误";
        String m = t.getMessage();
        if (m == null || m.length() == 0) m = t.getClass().getSimpleName();
        return m.length() > 160 ? m.substring(0, 160) : m;
    }

    private void toast(String s) {
        try {
            Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
        } catch (Throwable ignored) {
        }
    }

    private LinearLayout.LayoutParams lp(int width, int height, int top, int bottom) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(width, height);
        p.topMargin = top;
        p.bottomMargin = bottom;
        return p;
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    /** 内置历史版本数据，不读取主程序的 UpdateManager.RELEASES。 */
    private static final class Release {
        final String label;
        final String versionName;
        final String url;
        final long size;
        final String md5;
        final String notes;

        Release(String label, String versionName, String url, long size, String md5, String notes) {
            this.label = label;
            this.versionName = versionName;
            this.url = url;
            this.size = size;
            this.md5 = md5;
            this.notes = notes;
        }
    }
}
