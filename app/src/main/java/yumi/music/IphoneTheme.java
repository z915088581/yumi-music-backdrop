package yumi.music;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.TextView;

/**
 * iPhone / iOS 浅色整套：UI 14、播放页 9、封面 10、小房子 7、字体 13、启动图 8、系统蓝。
 * 视觉对标 iOS 18 音乐：浅色渐变壁纸、白色半透明卡片、SF 蓝、圆角封面、锁屏式启动图。
 */
public final class IphoneTheme {

    public static final int UI_INDEX = 14;
    public static final int PLAY_INDEX = 9;
    public static final int COVER_INDEX = 10;
    public static final int HOME_INDEX = 7;
    public static final int FONT_INDEX = 13;
    public static final int SPLASH_INDEX = 8;
    public static final int COLOR = 0xFF007AFF;

    /** 主题商店 UI 14 的布局参数；CloudUiConfig 会忽略不认识的 iphone 字段，不影响旧版。 */
    public static final String CONFIG = "{\"iphone\":true,\"grid\":{\"columns\":4,\"cover\":142,"
            + "\"hspace\":18,\"vspace\":16,\"titleSize\":26},"
            + "\"background\":\"custom\",\"header\":{\"color\":\"#F2FFFFFF\",\"border\":\"#16000000\"},"
            + "\"panel\":{\"color\":\"#F7FFFFFF\",\"border\":\"#16000000\"},"
            + "\"dock\":{\"color\":\"#F7FFFFFF\",\"border\":\"#1A000000\"}}";

    private static final String TAG_WALLPAPER = "iphoneWallpaper";
    private static final String TAG_STATUS = "iphoneStatus";
    private static final String TAG_SEARCH_BG = "iphoneSearchBg";

    private IphoneTheme() { }

    public static boolean isIphone(Context c) {
        try {
            return new yumi.music.store.UiStyleStore(c).get() == UI_INDEX;
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean isApplied(Context c) {
        try {
            yumi.music.store.SkinStore ss = new yumi.music.store.SkinStore(c);
            yumi.music.store.BrandFontStore bs = new yumi.music.store.BrandFontStore(c);
            yumi.music.store.HomeIconStore hs = new yumi.music.store.HomeIconStore(c);
            return new yumi.music.store.UiStyleStore(c).get() == UI_INDEX
                    && ss.getPlayStyle() == PLAY_INDEX
                    && ss.getCoverStyle() == COVER_INDEX
                    && hs.get() == HOME_INDEX
                    && hs.customFile(c) == null
                    && bs.get() == FONT_INDEX
                    && bs.customFile(c) == null
                    && !yumi.music.store.GlobalFontStore.has(c)
                    && new yumi.music.store.SplashStyleStore(c).get() == SPLASH_INDEX
                    && ss.getAccent() == COLOR
                    && !ss.isCustomBg()
                    && ss.getGlassBg() == 0;
        } catch (Throwable t) {
            return false;
        }
    }

    /** 一键落库：浅色皮肤 + iOS 蓝 + iPhone 专用索引。 */
    public static void applyPreset(Context c) {
        yumi.music.store.SkinStore skin = new yumi.music.store.SkinStore(c);
        skin.setSkinId(4);                 // 皓月白作为浅色底
        skin.setAccent(COLOR);
        skin.setFixedBg(0);
        skin.setCustomBg(false);
        skin.setGlassBg(0);
        skin.setPlayStyle(PLAY_INDEX);
        skin.setCoverStyle(COVER_INDEX);
        skin.setCoverSpin(false);          // iOS 音乐封面保持静止
        new yumi.music.store.UiStyleStore(c).set(UI_INDEX, CONFIG);
        yumi.music.store.BrandFontStore bs = new yumi.music.store.BrandFontStore(c);
        bs.clearCustom(c);
        bs.set(FONT_INDEX);
        yumi.music.store.HomeIconStore hs = new yumi.music.store.HomeIconStore(c);
        hs.clearCustom(c);
        hs.set(HOME_INDEX);
        new yumi.music.store.SplashStyleStore(c).set(SPLASH_INDEX);
        yumi.music.store.GlobalFontStore.clear(c);
        yumi.music.store.SkinPackManager.markDirty();
    }

    /**
     * 主界面浅色 Chrome：整屏浅色渐变壁纸、白色半透明标题栏/内容面板/播放条、
     * 顶部 iOS 状态栏、圆角搜索框，并把白字统一转成 iOS 深灰。
     */
    public static void applyChrome(Activity a, View root, int uiStyle) {
        if (a == null || root == null) return;
        if (uiStyle != UI_INDEX) {
            clearChrome(a, root);
            return;
        }
        try {
            View main = root.findViewById(R.id.mainRoot);
            if (main == null) return;
            ViewGroup mainGroup = main instanceof ViewGroup ? (ViewGroup) main : null;

            ImageView wallpaper = (ImageView) findTag(root, TAG_WALLPAPER);
            if (wallpaper == null && mainGroup != null) {
                wallpaper = new ImageView(a);
                wallpaper.setTag(TAG_WALLPAPER);
                wallpaper.setScaleType(ImageView.ScaleType.CENTER_CROP);
                wallpaper.setImageResource(R.drawable.iphone_wallpaper);
                wallpaper.setClickable(false);
                wallpaper.setFocusable(false);
                mainGroup.addView(wallpaper, 0, matchParent());
            } else if (wallpaper != null) {
                wallpaper.setImageResource(R.drawable.iphone_wallpaper);
            }

            View header = root.findViewById(R.id.headerBar);
            if (header != null) {
                header.setBackgroundDrawable(panel(0xF2FFFFFF, 0x16000000, 20));
                header.setPadding(dp(a, 20), dp(a, 30), dp(a, 20), dp(a, 10));
                paintHeaderText(header, 0xFF1C1C1E, COLOR);
            }
            TextView brand = (TextView) root.findViewById(R.id.tvBrand);
            if (brand != null) {
                brand.setTextColor(0xFF1C1C1E);
                brand.setShadowLayer(0f, 0f, 0f, 0);
            }

            View status = findTag(root, TAG_STATUS);
            if (status == null && mainGroup != null) {
                status = new IphoneStatusBarView(a);
                status.setTag(TAG_STATUS);
                RelativeLayout.LayoutParams slp = new RelativeLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 28));
                slp.addRule(RelativeLayout.ALIGN_PARENT_TOP);
                if (mainGroup instanceof RelativeLayout) {
                    ((RelativeLayout) mainGroup).addView(status, slp);
                } else {
                    mainGroup.addView(status, new ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 28)));
                }
            }

            View search = root.findViewById(R.id.btnSearch);
            if (search != null) {
                search.setTag(TAG_SEARCH_BG);
                search.setBackgroundDrawable(panel(0xD9FFFFFF, 0x33FFFFFF, 21));
                paintSearchText(search, 0xFF3C3C43);
            }

            View content = root.findViewById(R.id.mainContent);
            if (content != null) {
                content.setBackgroundDrawable(panel(0xF7FFFFFF, 0x16000000, 24));
            }
            View mine = root.findViewById(R.id.minePanel);
            if (mine != null) mine.setBackgroundDrawable(panel(0xF7FFFFFF, 0x16000000, 24));
            View settings = root.findViewById(R.id.settingsContentScroll);
            if (settings != null) settings.setBackgroundDrawable(panel(0xF7FFFFFF, 0x16000000, 24));
            View railScroll = root.findViewById(R.id.settingsRailScroll);
            if (railScroll != null && railScroll.getParent() instanceof View) {
                ((View) railScroll.getParent()).setBackgroundDrawable(panel(0xF2FFFFFF, 0x16000000, 0));
            }
            View searchOverlay = root.findViewById(R.id.layout_search_overlay);
            if (searchOverlay != null) searchOverlay.setBackgroundColor(0xFFF7F7FA);
            View playlist = root.findViewById(R.id.layout_playlist);
            if (playlist != null) playlist.setBackgroundColor(0xFFF7F7FA);
            View playlistPanel = root.findViewById(R.id.layoutPlaylistPanel);
            if (playlistPanel != null) playlistPanel.setBackgroundDrawable(panel(0xF7FFFFFF, 0x16000000, 20));
            View dock = root.findViewById(R.id.layout_play_control);
            if (dock != null) dock.setBackgroundDrawable(panel(0xF7FFFFFF, 0x1A000000, 22));

            // 白色卡片上的白字 → iOS 深灰/灰，保留主题色和深色底白字。
            paintIosContent(a, root);
            if (a instanceof MainActivity) ((MainActivity) a).refreshSettingsNavColors();
        } catch (Throwable ignored) { }
    }

    /** 离开 iPhone 时清掉壁纸/状态栏并恢复深色面板；若目标是 MAC，让 MAC 自己重绘文字。 */
    public static void clearChrome(Activity a, View root) {
        if (a == null || root == null) return;
        try {
            View wallpaper = findTag(root, TAG_WALLPAPER);
            if (wallpaper != null && wallpaper.getParent() instanceof ViewGroup) {
                ((ViewGroup) wallpaper.getParent()).removeView(wallpaper);
            }
            View status = findTag(root, TAG_STATUS);
            if (status != null && status.getParent() instanceof ViewGroup) {
                ((ViewGroup) status.getParent()).removeView(status);
            }
            View header = root.findViewById(R.id.headerBar);
            if (header != null) {
                header.setBackgroundDrawable(null);
                header.setPadding(dp(a, 20), dp(a, 10), dp(a, 20), dp(a, 10));
            }
            View content = root.findViewById(R.id.mainContent);
            if (content != null) content.setBackgroundDrawable(null);
            View mine = root.findViewById(R.id.minePanel);
            if (mine != null) mine.setBackgroundDrawable(null);
            View dock = root.findViewById(R.id.layout_play_control);
            if (dock != null) dock.setBackgroundResource(R.drawable.bg_glass_card);
            View search = root.findViewById(R.id.btnSearch);
            if (search != null) search.setBackgroundResource(R.drawable.bg_pill);
            View searchOverlay = root.findViewById(R.id.layout_search_overlay);
            if (searchOverlay != null) searchOverlay.setBackgroundResource(R.drawable.bg_main_grad);
            View playlist = root.findViewById(R.id.layout_playlist);
            if (playlist != null) playlist.setBackgroundResource(R.drawable.bg_main_grad);
            View playlistPanel = root.findViewById(R.id.layoutPlaylistPanel);
            if (playlistPanel != null) playlistPanel.setBackgroundResource(R.drawable.bg_glass_card);
            if (!MacTheme.isMac(a)) {
                int nowAccent = COLOR;
                try { nowAccent = new yumi.music.store.SkinStore(a).getAccent(); } catch (Throwable ignored) { }
                paintHeaderText(root.findViewById(R.id.headerBar), 0xFFFFFFFF, nowAccent);
            }
            if (!MacTheme.isMac(a)) {
                View settings = root.findViewById(R.id.settingsContentScroll);
                if (settings != null) settings.setBackgroundResource(R.drawable.bg_settings_panel);
                View railScroll = root.findViewById(R.id.settingsRailScroll);
                if (railScroll != null && railScroll.getParent() instanceof View) {
                    ((View) railScroll.getParent()).setBackgroundResource(R.drawable.bg_settings_rail);
                }
                MacTheme.paintDarkContent(a, root);
            }
        } catch (Throwable ignored) { }
    }

    /** 大播放页：iOS 音乐白色面板 + 浅色歌词，只对播放页样式 9 生效。 */
    public static void applyPlayChrome(Activity a, View overlay, boolean iphone) {
        if (a == null || overlay == null) return;
        try {
            if (!iphone) {
                if ("iphonePlay".equals(String.valueOf(overlay.getTag()))) {
                    overlay.setBackgroundResource(R.drawable.bg_main_grad);
                    overlay.setTag(null);
                    View body = overlay.findViewById(R.id.ovBody);
                    if (body != null) body.setBackgroundDrawable(null);
                }
                return;
            }
            overlay.setTag("iphonePlay");
            overlay.setBackgroundDrawable(panel(0xFFF7F7FA, 0x14000000, 0));
            View body = overlay.findViewById(R.id.ovBody);
            if (body != null) body.setBackgroundDrawable(panel(0x00FFFFFF, 0, 0));
            TextView title = (TextView) overlay.findViewById(R.id.tvOverlayTitle);
            if (title != null) {
                title.setTextColor(0xFF1C1C1E);
                title.setShadowLayer(0f, 0f, 0f, 0);
            }
            TextView artist = (TextView) overlay.findViewById(R.id.tvOverlayArtist);
            if (artist != null) artist.setTextColor(0xFF6E6E73);
            TextView cur = (TextView) overlay.findViewById(R.id.tvOvLyricCurrent);
            if (cur != null) cur.setTextColor(0xFF1C1C1E);
            // 播放页底部的提示和时间在 XML 里是白色/浅灰，浅色面板上几乎看不见。
            TextView hint = (TextView) overlay.findViewById(R.id.tvOvLyricHint);
            if (hint != null) hint.setTextColor(0xFF6E6E73);
            TextView time = (TextView) overlay.findViewById(R.id.tvOverlayTime);
            if (time != null) time.setTextColor(0xFF6E6E73);
            int[] next = {R.id.tvOvLyricNext1, R.id.tvOvLyricNext2, R.id.tvOvLyricNext3,
                    R.id.tvOvLyricNext4, R.id.tvOvLyricNext5};
            for (int id : next) {
                TextView t = (TextView) overlay.findViewById(id);
                if (t != null) t.setTextColor(0xFF8E8E93);
            }
            View queue = overlay.findViewById(R.id.ovQueuePanel);
            if (queue != null) queue.setBackgroundDrawable(panel(0xF2FFFFFF, 0x14000000, 18));
        } catch (Throwable ignored) { }
    }

    /** 手机版外壳（浅色）：主壳、标题栏、底栏、迷你播放条一起换，不只换内容区。 */
    public static void stylePhoneShell(Activity a, View shell) {
        if (shell == null) return;
        boolean ios = isIphone(a);
        try {
            shell.setBackgroundColor(ios ? 0xFFF2F2F7 : 0xFF0B1016);
            View appbar = findTag(shell, "phoneAppBar");
            if (appbar != null) {
                appbar.setBackgroundColor(ios ? 0xF7FFFFFF : 0x00000000);
                paintPhoneAppBar(appbar, ios);
            }
            View line = findTag(shell, "phoneLine");
            if (line != null) line.setBackgroundColor(ios ? 0x14000000 : 0x14FFFFFF);
            View nav = findTag(shell, "phoneBottomNav");
            if (nav != null) nav.setBackgroundColor(ios ? 0xFFF6F6F8 : 0xFF0F151C);
            View dock = findTag(shell, "phoneDock");
            if (dock != null) {
                GradientDrawable g = new GradientDrawable();
                g.setColor(ios ? 0xF7FFFFFF : 0xF0161C24);
                g.setCornerRadius(dp(a, 22));
                g.setStroke(dp(a, 1), ios ? 0x14000000 : 0x1FFFFFFF);
                dock.setBackgroundDrawable(g);
            }
        } catch (Throwable ignored) { }
    }

    private static void paintPhoneAppBar(View v, boolean ios) {
        if (v instanceof TextView) {
            TextView t = (TextView) v;
            int c = t.getCurrentTextColor();
            if (AccentSkin.isThemeAccentColor(c)) return;
            t.setTextColor(ios ? 0xFF1C1C1E : 0xFFFFFFFF);
            return;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) paintPhoneAppBar(g.getChildAt(i), ios);
        }
    }

    /** 手机竖屏壳不走 applyChrome，仍要把浅色面板里的白字统一转成 iOS 深灰。 */
    public static void paintPhoneContent(Activity a, View root) {
        if (a == null || root == null || !isIphone(a)) return;
        try {
            paintIosContent(a, root);
            // 手机播放页的歌手、提示、时长是半透明白，递归转换后统一成 iOS 次级灰。
            TextView artist = (TextView) root.findViewById(R.id.tvOverlayArtist);
            if (artist != null) artist.setTextColor(0xFF6E6E73);
            TextView hint = (TextView) root.findViewById(R.id.tvOvLyricHint);
            if (hint != null) hint.setTextColor(0xFF6E6E73);
            TextView time = (TextView) root.findViewById(R.id.tvOverlayTime);
            if (time != null) time.setTextColor(0xFF6E6E73);
        } catch (Throwable ignored) { }
    }

    private static void paintIosContent(Activity a, View root) {
        int[] ids = {R.id.mainContent, R.id.minePanel, R.id.layout_play_control,
                R.id.settingsContentScroll, R.id.settingsRailScroll,
                R.id.containerAppearance, R.id.containerDisplay,
                R.id.containerQuality, R.id.containerSrc, R.id.containerSound,
                R.id.containerPlay, R.id.containerSleep,
                R.id.layout_search_overlay, R.id.layout_playlist,
                R.id.layoutPlaylistPanel, R.id.layoutLeftPlayer, R.id.layout_play_overlay};
        for (int id : ids) {
            View v = root.findViewById(id);
            if (v != null) MacTheme.paintLightTreeForce(v);
        }
    }

    private static void paintHeaderText(View v, int color, int accent) {
        if (v instanceof TextView) {
            TextView t = (TextView) v;
            int cur = t.getCurrentTextColor();
            if (t.isSelected() || AccentSkin.isThemeAccentColor(cur)) t.setTextColor(accent);
            else t.setTextColor(color);
            return;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) paintHeaderText(g.getChildAt(i), color, accent);
        }
    }

    private static void paintSearchText(View v, int color) {
        if (v instanceof TextView) {
            TextView t = (TextView) v;
            if (!AccentSkin.isThemeAccentColor(t.getCurrentTextColor())) t.setTextColor(color);
            return;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) paintSearchText(g.getChildAt(i), color);
        }
    }

    private static View findTag(View root, String tag) {
        if (root == null || tag == null) return null;
        View hit = root.findViewWithTag(tag);
        return hit;
    }

    private static GradientDrawable panel(int color, int border, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        if (radiusDp > 0) g.setCornerRadius(radiusDp);
        if (border != 0) g.setStroke(1, border);
        return g;
    }

    private static ViewGroup.LayoutParams matchParent() {
        return new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT);
    }

    private static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    /** 顶部 iOS 状态栏：9:41 / 信号 / Wi-Fi / 电池，纯 Canvas 自绘。 */
    private static class IphoneStatusBarView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float d;

        private final Runnable clockTick = new Runnable() {
            @Override public void run() {
                invalidate();
                postDelayed(this, 60_000L);
            }
        };

        IphoneStatusBarView(Context c) {
            super(c);
            d = c.getResources().getDisplayMetrics().density;
            setClickable(false);
            setFocusable(false);
            setContentDescription("iOS 状态栏");
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            removeCallbacks(clockTick);
            post(clockTick);
        }

        @Override protected void onDetachedFromWindow() {
            removeCallbacks(clockTick);
            super.onDetachedFromWindow();
        }

        @Override
        protected void onDraw(Canvas c) {
            super.onDraw(c);
            float w = getWidth(), h = getHeight();
            float base = h * 0.58f;
            p.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
            p.setTextSize(Math.max(10f * d, h * 0.34f));
            p.setColor(0xFF1C1C1E);
            p.setTextAlign(Paint.Align.LEFT);
            String clockText;
            try {
                clockText = android.text.format.DateFormat.getTimeFormat(getContext())
                        .format(new java.util.Date());
            } catch (Throwable t) {
                clockText = "9:41";
            }
            c.drawText(clockText, 20f * d, base, p);

            float right = w - 20f * d;
            // 电池：细描边 + 留边内部填充 + 电池帽；v405 填充右侧再留宽一点。
            float bw = 21f * d, bh = 10f * d;
            float bx = right - bw, by = h * 0.28f;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.0f * d);
            p.setColor(0xFF1C1C1E);
            c.drawRoundRect(new RectF(bx, by, bx + bw, by + bh), 3f * d, 3f * d, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFF1C1C1E);
            c.drawRoundRect(new RectF(bx + 3.0f * d, by + 3f * d,
                    bx + bw - 4.8f * d, by + bh - 3f * d), 1.5f * d, 1.5f * d, p);
            c.drawRoundRect(new RectF(bx + bw + 1f * d, by + 3.2f * d, bx + bw + 2.4f * d,
                    by + bh - 3.2f * d), 0.8f * d, 0.8f * d, p);
            // Wi-Fi：三段弧 + 底部中心点，外框高度压到 10dp，和信号柱/电池同高。
            float wcx = bx - 21.4f * d, wcy = by + 4.6f * d;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.4f * d);
            p.setColor(0xFF1C1C1E);
            for (int i = 0; i < 3; i++) {
                float rx = (3.0f + i * 2.2f) * d;
                float ry = (1.7f + i * 1.2f) * d;
                c.drawArc(new RectF(wcx - rx, wcy - ry, wcx + rx, wcy + ry),
                        205f, 130f, false, p);
            }
            p.setStyle(Paint.Style.FILL);
            c.drawCircle(wcx, by + 9.1f * d, 1.0f * d, p);
            // 信号：v405 柱宽 3.2dp、间距 4.2dp、第一根 4.6dp，四根都是柱。
            float sx = wcx - 41f * d;
            for (int i = 0; i < 4; i++) {
                float bh2 = (4.6f + i * 1.8f) * d;
                c.drawRoundRect(new RectF(sx + i * 4.2f * d, by + bh - bh2,
                        sx + i * 4.2f * d + 3.2f * d, by + bh), 0.7f * d, 0.7f * d, p);
            }
        }
    }
}
