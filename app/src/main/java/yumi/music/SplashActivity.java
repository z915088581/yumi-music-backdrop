package yumi.music;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.widget.ImageView;

/** v184 启动画面：淡入 + 呼吸 + 细进度条，1.6 秒后淡出进入主界面 */
public class SplashActivity extends Activity {

    private boolean launched = false;
    private boolean hydrogenLaunch = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // v421：崩溃恢复入口必须在启动第一行安装，覆盖整个主进程生命周期。
        CrashHandler.install(this);
        // v422：每日使用统计，后台低优先级线程；失败静默，不阻塞启动。
        StatsReporter.report(this);
        ImmersiveUtil.apply(this);
        // v281：氢桌面绑定画中画时会直接拉起 Launcher（这个启动页）。
        // 启动页本身不承载播放界面，必须在第一时间交给 MainActivity，
        // 否则氢桌面刚绑定就把桌面切回来，只会看到启动页或全屏。
        hydrogenLaunch = isHydrogenLaunch();
        if (hydrogenLaunch) {
            go();
            return;
        }
        // v268：启动图方向跟随「手机版」开关——手机版竖屏，车机版保持横屏；v400 平板改为跟随系统方向
        boolean phone = false;
        try {
            phone = new yumi.music.store.PhoneModeStore(this).isOn();
        } catch (Throwable ignored) {
        }
        // v400：平板不再强制横屏。竖着拿平板时启动图也跟着竖过来，和主界面一致；
        // 车机/手机保持原有横屏/手机竖屏逻辑，避免车机被系统转成竖屏。
        boolean tablet = false;
        try {
            tablet = getResources().getConfiguration().smallestScreenWidthDp >= 600;
        } catch (Throwable ignored) {
        }
        try {
            if (phone) {
                setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
            } else if (tablet) {
                setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_USER);
            } else {
                setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
            }
        } catch (Throwable ignored) {
        }
        setContentView(R.layout.layout_splash);

        final View root = findViewById(R.id.splashRoot);
        int style = new yumi.music.store.SplashStyleStore(this).get();
        SplashArtView art = (SplashArtView) findViewById(R.id.splashArt);
        View progBox = findViewById(R.id.splashProgressBox);
        View brand = findViewById(R.id.tvSplashBrand);
        View sub = findViewById(R.id.tvSplashSub);
        if (sub instanceof android.widget.TextView) {
            ((android.widget.TextView) sub).setText(phone
                    ? "M U S I C   ·   手机竖屏"
                    : (tablet ? "M U S I C   ·   平板自适应" : "M U S I C   ·   车载横屏"));
        }
        if (brand instanceof android.widget.TextView) {
            ((android.widget.TextView) brand).setTextSize(
                    style == 3 ? 56 : (style >= 4 ? 30 : 34));
            ((android.widget.TextView) brand).setTypeface(
                    yumi.music.store.BrandFontStore.typeface(this,
                            new yumi.music.store.BrandFontStore(this).get()));
        }
        if (art != null) {
            if (style == 1) {
                art.setVisibility(View.VISIBLE);
                art.setMode(SplashArtView.MODE_WAVE);
                art.getLayoutParams().width = dp(260);
                art.getLayoutParams().height = dp(112);
            } else if (style == 2) {
                art.setVisibility(View.VISIBLE);
                art.setMode(SplashArtView.MODE_DISC);
                art.getLayoutParams().width = dp(196);
                art.getLayoutParams().height = dp(196);
            } else if (style == 4) {
                art.setVisibility(View.VISIBLE);
                art.setMode(SplashArtView.MODE_ORBIT);
                art.getLayoutParams().width = dp(216);
                art.getLayoutParams().height = dp(216);
            } else if (style == 5) {
                art.setVisibility(View.VISIBLE);
                art.setMode(SplashArtView.MODE_RADIAL);
                art.getLayoutParams().width = dp(220);
                art.getLayoutParams().height = dp(220);
            } else if (style == 7) {
                // v394：MAC 启动图改整屏铺满，不再是一张 300×172 的小窗口。
                // 外部的 YUMI / 副标 / 进度条全部隐藏，品牌与声波改由画布自己画。
                art.setVisibility(View.VISIBLE);
                art.setMode(SplashArtView.MODE_MAC);
                android.view.ViewGroup.LayoutParams alp = art.getLayoutParams();
                alp.width = android.view.ViewGroup.LayoutParams.MATCH_PARENT;
                alp.height = android.view.ViewGroup.LayoutParams.MATCH_PARENT;
                art.setLayoutParams(alp);
                View center = findViewById(R.id.splashCenter);
                if (center != null) {
                    android.widget.FrameLayout.LayoutParams clp =
                            new android.widget.FrameLayout.LayoutParams(
                                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                                    android.view.ViewGroup.LayoutParams.MATCH_PARENT);
                    clp.gravity = android.view.Gravity.CENTER;
                    center.setLayoutParams(clp);
                }
                if (brand != null) brand.setVisibility(View.GONE);
                if (sub != null) sub.setVisibility(View.GONE);
                if (progBox != null) progBox.setVisibility(View.GONE);
                View tip7 = findViewById(R.id.tvSplashTip);
                if (tip7 != null) tip7.setVisibility(View.GONE);
                if (root != null) root.setBackgroundColor(0xFFF7F9FC);
            } else if (style == 8) {
                // v395：iPhone 套装启动图，纯黑锁屏铺满，白 YUMI + 系统蓝 MUSIC + home bar。
                art.setVisibility(View.VISIBLE);
                art.setMode(SplashArtView.MODE_IPHONE);
                android.view.ViewGroup.LayoutParams alp = art.getLayoutParams();
                alp.width = android.view.ViewGroup.LayoutParams.MATCH_PARENT;
                alp.height = android.view.ViewGroup.LayoutParams.MATCH_PARENT;
                art.setLayoutParams(alp);
                View center = findViewById(R.id.splashCenter);
                if (center != null) {
                    android.widget.FrameLayout.LayoutParams clp =
                            new android.widget.FrameLayout.LayoutParams(
                                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                                    android.view.ViewGroup.LayoutParams.MATCH_PARENT);
                    clp.gravity = android.view.Gravity.CENTER;
                    center.setLayoutParams(clp);
                }
                if (brand != null) brand.setVisibility(View.GONE);
                if (sub != null) sub.setVisibility(View.GONE);
                if (progBox != null) progBox.setVisibility(View.GONE);
                View tip8 = findViewById(R.id.tvSplashTip);
                if (tip8 != null) tip8.setVisibility(View.GONE);
                if (root != null) root.setBackgroundColor(0xFF000000);
            } else if (style == 6) {
                art.setVisibility(View.VISIBLE);
                art.setMode(SplashArtView.MODE_TAPE);
                art.getLayoutParams().width = dp(280);
                art.getLayoutParams().height = dp(140);
            } else {
                art.setVisibility(View.GONE);
            }
            art.start();
        }
        if (progBox != null) progBox.setVisibility((style == 3 || style == 7 || style == 8) ? View.GONE : View.VISIBLE);

        // 只有「呼吸环」用中间的圆环节点；声波/唱片/极简/新启动图都由 SplashArtView 独占，
        // 否则同一帧会同时叠出旧圆环和当前样式（v361 修复）。
        final View logoBox = findViewById(R.id.splashLogoBox);
        final boolean showLogo = style == 0;
        if (logoBox != null) logoBox.setVisibility(showLogo ? View.VISIBLE : View.GONE);
        final View progress = findViewById(R.id.vSplashProgress);
        final View tip = findViewById(R.id.tvSplashTip);
        ImageView iv = (ImageView) findViewById(R.id.ivSplashNote);
        if (iv != null) {
            int px = (int) (86 * getResources().getDisplayMetrics().density + 0.5f);
            iv.setImageBitmap(IconFactory.icon(IconFactory.NOTE, Color.parseColor("#2FC6C6"), px));
        }

        try {
            // Logo：淡入 + 轻微放大
            if (logoBox != null && showLogo) {
                logoBox.setAlpha(0f);
                logoBox.setScaleX(0.88f);
                logoBox.setScaleY(0.88f);
                logoBox.animate().alpha(1f).scaleX(1f).scaleY(1f)
                        .setDuration(520).setInterpolator(new DecelerateInterpolator()).start();
                // 呼吸：淡入结束后小幅往复
                new Handler().postDelayed(new Runnable() {
                    public void run() {
                        if (logoBox == null || isFinishing()) return;
                        android.animation.ObjectAnimator a =
                                android.animation.ObjectAnimator.ofFloat(logoBox, "scaleX", 1f, 1.04f);
                        android.animation.ObjectAnimator b =
                                android.animation.ObjectAnimator.ofFloat(logoBox, "scaleY", 1f, 1.04f);
                        a.setRepeatCount(android.animation.ValueAnimator.INFINITE);
                        a.setRepeatMode(android.animation.ValueAnimator.REVERSE);
                        b.setRepeatCount(android.animation.ValueAnimator.INFINITE);
                        b.setRepeatMode(android.animation.ValueAnimator.REVERSE);
                        a.setDuration(900);
                        b.setDuration(900);
                        a.setInterpolator(new AccelerateDecelerateInterpolator());
                        b.setInterpolator(new AccelerateDecelerateInterpolator());
                        a.start();
                        b.start();
                    }
                }, 560);
            }
            // 进度条：左端为轴，0 → 100%
            if (progress != null) {
                if (style == 3) {
                    // 极简风格：不用生长动画，改成一条 64dp 扫光在轨道上往返
                    android.view.ViewGroup.LayoutParams lp = progress.getLayoutParams();
                    lp.width = dp(64);
                    progress.setLayoutParams(lp);
                    progress.setAlpha(0.9f);
                    android.animation.ObjectAnimator scan = android.animation.ObjectAnimator
                            .ofFloat(progress, "translationX", 0f, dp(220 - 64));
                    scan.setDuration(1150);
                    scan.setRepeatCount(android.animation.ValueAnimator.INFINITE);
                    scan.setRepeatMode(android.animation.ValueAnimator.REVERSE);
                    scan.setInterpolator(new AccelerateDecelerateInterpolator());
                    scan.start();
                } else {
                    progress.setPivotX(0f);
                    progress.setPivotY(progress.getHeight() * 0.5f);
                    progress.setScaleX(0f);
                    progress.animate().scaleX(1f).setDuration(1560)
                            .setInterpolator(new LinearInterpolator()).start();
                }
            }
            if (tip != null) {
                tip.setAlpha(0f);
                tip.animate().alpha(1f).setDuration(600).setStartDelay(320).start();
            }
        } catch (Throwable t) {
            YLog.log("splash anim: " + t);
        }

        new Handler().postDelayed(new Runnable() {
            public void run() {
                if (launched) return;
                launched = true;
                try {
                    if (root != null) {
                        root.animate().alpha(0f).setDuration(260).start();
                    }
                } catch (Throwable ignored) {
                }
                new Handler().postDelayed(new Runnable() {
                    public void run() { go(); }
                }, 240);
            }
        }, 1640);
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void go() {
        try {
            Intent i = new Intent(SplashActivity.this, MainActivity.class);
            i.putExtra("yumi_hydrogen", hydrogenLaunch);
            startActivity(i);
        } catch (Throwable t) {
            YLog.log("splash start: " + t);
        }
        finish();
    }

    /** v281：是否由氢桌面（com.mcar.auto）拉起 */
    private boolean isHydrogenLaunch() {
        try {
            Intent home = new Intent(Intent.ACTION_MAIN);
            home.addCategory(Intent.CATEGORY_HOME);
            android.content.pm.ResolveInfo ri = getPackageManager().resolveActivity(
                    home, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
            if (ri != null && ri.activityInfo != null) {
                String p = ri.activityInfo.packageName;
                if (p != null && (p.equals("com.mcar.auto") || p.contains("mcar"))) {
                    return true;
                }
            }
        } catch (Throwable t) {
        }
        try {
            if (android.os.Build.VERSION.SDK_INT >= 22) {
                android.net.Uri ref = getReferrer();
                if (ref != null && ref.toString().contains("mcar")) return true;
            }
        } catch (Throwable t) {
        }
        try {
            Intent it = getIntent();
            if (it != null) {
                String pkg = it.getPackage();
                if (pkg != null && pkg.contains("mcar")) return true;
                String data = it.getDataString();
                if (data != null && data.contains("mcar")) return true;
            }
        } catch (Throwable t) {
        }
        return false;
    }

    @Override
    public void onBackPressed() {
        if (launched) return;
        launched = true;
        go();
    }
}
