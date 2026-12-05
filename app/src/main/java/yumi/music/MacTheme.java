package yumi.music;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * v393：整套 MAC 风格。
 *
 * 视觉方向：macOS Sonoma 浅色桌面 + Apple Music 深色播放页 + 系统蓝 #0A84FF。
 * - 主界面：左侧竖导航、顶部红黄绿窗口按钮、浅色玻璃面板、浅色壁纸
 * - 播放页：深色音乐面板、蓝色进度/选中态、圆角封面
 * - 唱片：圆角玻璃方卡（cover_9）
 * - 小房子：Apple 标（默认第 1 款）
 * - YUMI 字体：Inter 700（font_12，近似 SF 的可用开源替代）
 * - 启动图：mac 窗口 + 声波（splash_7）
 * - 配色：系统蓝（color_8）
 *
 * 这些索引都避开已有 0..12，避免旧主题串味。
 */
public final class MacTheme {

    public static final int UI_INDEX = 13;
    public static final int PLAY_INDEX = 8;
    public static final int COVER_INDEX = 9;
    public static final int HOME_INDEX = 0;
    public static final int FONT_INDEX = 12;
    public static final int SPLASH_INDEX = 7;
    public static final int COLOR = 0xFF0A84FF;

    /** v417：同一个 MAC 主题下四套可选外观。 */
    public static final int VARIANT_LIGHT = 0;
    public static final int VARIANT_DARK = 1;
    public static final int VARIANT_GLASS = 2;
    public static final int VARIANT_STUDIO = 3;
    private static final String PREFS = "yumi_mac_theme";
    private static final String KEY_VARIANT = "variant";
    public static final String[] VARIANT_NAMES = {
            "浅色 Finder", "深色 Sonoma", "玻璃透景", "极简 Studio"
    };
    public static final String[] VARIANT_NOTES = {
            "白色内容窗 + Finder 侧栏，最稳、最像原生 macOS",
            "深灰菜单栏 + 暗色内容区，夜间和车机上更耐看",
            "壁纸透进侧栏和内容窗，大屏观感最强",
            "96dp 图标栏，内容区最大化，最清爽"
    };

    public static final String CONFIG =
            "{\"mac\":true,\"grid\":{\"columns\":3,\"cover\":150,\"hspace\":16,\"vspace\":16,\"titleSize\":24},"
            + "\"background\":\"custom\",\"header\":{\"color\":\"#F2F2F7\",\"border\":\"#22000000\"},"
            + "\"panel\":{\"color\":\"#F7FFFFFF\",\"border\":\"#22000000\"},"
            + "\"dock\":{\"color\":\"#F2FFFFFF\",\"border\":\"#33000000\"}}";

    private MacTheme() { }

    /** 主题商店「MAC 整套」一键应用：UI/播放页/唱片/字体/小房子/启动图/配色一起落库。 */
    public static void applyPreset(Context c) {
        if (c == null) return;
        try {
            int variant = variant(c);
            yumi.music.store.SkinStore skin = new yumi.music.store.SkinStore(c);
            // v417：深色 Sonoma 用暗夜黑作为底，其余三套用皓月白。
            skin.setSkinId(variant == VARIANT_DARK ? 1 : 4);
            skin.setAccent(COLOR);
            skin.setFixedBg(0);
            skin.setCustomBg(false);
            skin.setGlassBg(0);
            skin.setPlayStyle(PLAY_INDEX);
            skin.setCoverStyle(COVER_INDEX);
            skin.setCoverSpin(false);

            new yumi.music.store.UiStyleStore(c).set(UI_INDEX, CONFIG);
            new yumi.music.store.BrandFontStore(c).clearCustom(c);
            new yumi.music.store.BrandFontStore(c).set(FONT_INDEX);
            yumi.music.store.HomeIconStore home = new yumi.music.store.HomeIconStore(c);
            home.clearCustom(c);
            home.set(HOME_INDEX);
            new yumi.music.store.SplashStyleStore(c).set(SPLASH_INDEX);

            yumi.music.store.SkinPackManager.markDirty();
        } catch (Throwable ignored) { }
    }

    public static int variant(Context c) {
        try {
            int v = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .getInt(KEY_VARIANT, VARIANT_LIGHT);
            return v >= 0 && v <= VARIANT_STUDIO ? v : VARIANT_LIGHT;
        } catch (Throwable t) {
            return VARIANT_LIGHT;
        }
    }

    public static void setVariant(Context c, int v) {
        if (c == null) return;
        if (v < 0 || v > VARIANT_STUDIO) v = VARIANT_LIGHT;
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putInt(KEY_VARIANT, v).apply();
    }

    /** 切换外观：同一 MAC 主题内换皮，不新增主题条目。 */
    public static void chooseVariant(Activity a, int v) {
        if (a == null) return;
        setVariant(a, v);
        try {
            yumi.music.store.SkinStore skin = new yumi.music.store.SkinStore(a);
            skin.setSkinId(v == VARIANT_DARK ? 1 : 4);
        } catch (Throwable ignored) { }
        if (a instanceof MainActivity) ((MainActivity) a).applyMacVariant();
    }

    /** 侧栏里的外观入口：同一主题四种选择。 */
    public static void showVariantDialog(final Activity a) {
        if (a == null || a.isFinishing()) return;
        final int current = variant(a);

        final Dialog dialog = new Dialog(a, android.R.style.Theme_Translucent_NoTitleBar);
        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(a, 22), dp(a, 18), dp(a, 22), dp(a, 16));
        root.setBackgroundDrawable(panel(0xFFF7F7FA, 0x33000000, 18));

        // macOS 标题条：红黄绿 + 居中标题 + 关闭
        LinearLayout titleRow = new LinearLayout(a);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        titleRow.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 30)));
        LinearLayout dots = new LinearLayout(a);
        dots.setOrientation(LinearLayout.HORIZONTAL);
        dots.setGravity(Gravity.CENTER_VERTICAL);
        int[] dotColors = {0xFFFF5F57, 0xFFFEBC2E, 0xFF28C840};
        for (int i = 0; i < 3; i++) {
            View dot = new View(a);
            GradientDrawable dg = new GradientDrawable();
            dg.setColor(dotColors[i]);
            dg.setCornerRadius(dp(a, 5));
            dot.setBackgroundDrawable(dg);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(a, 10), dp(a, 10));
            dlp.rightMargin = dp(a, 7);
            dots.addView(dot, dlp);
        }
        titleRow.addView(dots, new LinearLayout.LayoutParams(dp(a, 51), dp(a, 30)));
        TextView title = new TextView(a);
        title.setText("外观");
        title.setTextSize(15);
        title.setTextColor(0xFF1D1D1F);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        title.setGravity(Gravity.CENTER);
        titleRow.addView(title, new LinearLayout.LayoutParams(0, dp(a, 30), 1f));
        TextView close = new TextView(a);
        close.setText("×");
        close.setTextSize(21);
        close.setTextColor(0xFF86868B);
        close.setGravity(Gravity.CENTER);
        close.setClickable(true);
        close.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { dialog.dismiss(); }
        });
        titleRow.addView(close, new LinearLayout.LayoutParams(dp(a, 30), dp(a, 30)));
        root.addView(titleRow);

        TextView sub = new TextView(a);
        sub.setText("同一套 MAC 主题，四种外观随时切换");
        sub.setTextSize(11);
        sub.setTextColor(0xFF86868B);
        sub.setGravity(Gravity.LEFT);
        sub.setPadding(dp(a, 2), dp(a, 8), 0, dp(a, 14));
        root.addView(sub);

        final Bitmap[] thumbs = new Bitmap[4];
        final int[] thumbRes = {R.drawable.mac_variant_light, R.drawable.mac_variant_dark,
                R.drawable.mac_variant_glass, R.drawable.mac_variant_studio};
        for (int i = 0; i < 4; i++) {
            try {
                thumbs[i] = BitmapFactory.decodeResource(a.getResources(), thumbRes[i]);
            } catch (Throwable ignored) {
            }
        }

        LinearLayout grid = new LinearLayout(a);
        grid.setOrientation(LinearLayout.VERTICAL);
        for (int rowIndex = 0; rowIndex < 2; rowIndex++) {
            LinearLayout row = new LinearLayout(a);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int col = 0; col < 2; col++) {
                final int idx = rowIndex * 2 + col;
                final boolean selected = idx == current;

                LinearLayout tile = new LinearLayout(a);
                tile.setOrientation(LinearLayout.VERTICAL);
                tile.setPadding(dp(a, 8), dp(a, 8), dp(a, 8), dp(a, 9));
                tile.setBackgroundDrawable(panel(
                        selected ? 0x140A84FF : 0xFFFFFFFF,
                        selected ? 0xFF0A84FF : 0x22000000, 12));
                tile.setClickable(true);
                tile.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        dialog.dismiss();
                        chooseVariant(a, idx);
                    }
                });

                FrameLayout imageBox = new FrameLayout(a);
                GradientDrawable ib = new GradientDrawable();
                ib.setColor(0xFF1C1C1E);
                ib.setCornerRadius(dp(a, 8));
                imageBox.setBackgroundDrawable(ib);
                VariantThumb thumb = new VariantThumb(a, thumbs[idx]);
                imageBox.addView(thumb, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT));
                if (selected) {
                    TextView check = new TextView(a);
                    check.setText("✓");
                    check.setTextSize(11);
                    check.setTextColor(0xFFFFFFFF);
                    check.setGravity(Gravity.CENTER);
                    GradientDrawable cg = new GradientDrawable();
                    cg.setColor(0xFF0A84FF);
                    cg.setCornerRadius(dp(a, 9));
                    check.setBackgroundDrawable(cg);
                    FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                            dp(a, 18), dp(a, 18));
                    clp.gravity = Gravity.TOP | Gravity.RIGHT;
                    clp.topMargin = dp(a, 6);
                    clp.rightMargin = dp(a, 6);
                    imageBox.addView(check, clp);
                }
                tile.addView(imageBox, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 132)));

                LinearLayout nameRow = new LinearLayout(a);
                nameRow.setOrientation(LinearLayout.HORIZONTAL);
                nameRow.setGravity(Gravity.CENTER_VERTICAL);
                nameRow.setPadding(0, dp(a, 8), 0, 0);
                TextView name = new TextView(a);
                name.setText((char) ('A' + idx) + "  " + VARIANT_NAMES[idx]);
                name.setTextSize(12);
                name.setTextColor(0xFF1D1D1F);
                name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
                name.setSingleLine(true);
                name.setEllipsize(android.text.TextUtils.TruncateAt.END);
                nameRow.addView(name, new LinearLayout.LayoutParams(0, dp(a, 18), 1f));
                if (selected) {
                    TextView cur = new TextView(a);
                    cur.setText("当前");
                    cur.setTextSize(9);
                    cur.setTextColor(0xFF0A84FF);
                    cur.setGravity(Gravity.CENTER);
                    cur.setPadding(dp(a, 6), dp(a, 1), dp(a, 6), dp(a, 1));
                    cur.setBackgroundDrawable(panel(0x140A84FF, 0x00000000, 5));
                    nameRow.addView(cur);
                }
                tile.addView(nameRow);

                TextView note = new TextView(a);
                note.setText(VARIANT_NOTES[idx]);
                note.setTextSize(9);
                note.setTextColor(0xFF86868B);
                note.setMaxLines(2);
                note.setPadding(0, dp(a, 3), 0, 0);
                tile.addView(note);

                LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                if (col == 0) tlp.rightMargin = dp(a, 6);
                else tlp.leftMargin = dp(a, 6);
                row.addView(tile, tlp);
            }
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (rowIndex == 1) rlp.topMargin = dp(a, 10);
            grid.addView(row, rlp);
        }
        root.addView(grid);

        LinearLayout footer = new LinearLayout(a);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setGravity(Gravity.CENTER_VERTICAL);
        footer.setPadding(0, dp(a, 12), 0, 0);
        TextView hint = new TextView(a);
        hint.setText("点选后立即切换");
        hint.setTextSize(9);
        hint.setTextColor(0xFF86868B);
        footer.addView(hint, new LinearLayout.LayoutParams(0, dp(a, 26), 1f));
        TextView cancel = new TextView(a);
        cancel.setText("取消");
        cancel.setTextSize(13);
        cancel.setTextColor(0xFF0A84FF);
        cancel.setGravity(Gravity.CENTER);
        cancel.setPadding(dp(a, 14), 0, dp(a, 14), 0);
        cancel.setBackgroundDrawable(panel(0x00000000, 0x00000000, 6));
        cancel.setClickable(true);
        cancel.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { dialog.dismiss(); }
        });
        footer.addView(cancel, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(a, 30)));
        root.addView(footer);

        dialog.setContentView(root);
        dialog.setCanceledOnTouchOutside(true);
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            public void onDismiss(DialogInterface d) {
                for (Bitmap b : thumbs) {
                    try { if (b != null && !b.isRecycled()) b.recycle(); } catch (Throwable ignored) { }
                }
            }
        });
        dialog.show();
        try {
            Window win = dialog.getWindow();
            if (win != null) {
                win.setBackgroundDrawable(new ColorDrawable(0x00000000));
                win.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
                win.setDimAmount(0.52f);
                DisplayMetrics dm = a.getResources().getDisplayMetrics();
                int w = Math.min(dp(a, 680), dm.widthPixels - dp(a, 40));
                win.setLayout(w, ViewGroup.LayoutParams.WRAP_CONTENT);
                win.setGravity(Gravity.CENTER);
            }
        } catch (Throwable ignored) { }
    }

    /** 外观选择里的真实预览缩略图：用 BitmapShader 画圆角，避免 4.4 上 clipPath 失效。 */
    private static class VariantThumb extends View {
        private final Bitmap bmp;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final BitmapShader shader;
        private final Matrix matrix = new Matrix();
        private final float radius;

        VariantThumb(Context c, Bitmap b) {
            super(c);
            bmp = b;
            radius = dp(c, 8);
            shader = b == null ? null : new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            if (shader != null) paint.setShader(shader);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            if (w <= 0 || h <= 0) return;
            RectF rect = new RectF(0, 0, w, h);
            if (bmp == null || bmp.isRecycled() || shader == null) {
                paint.setShader(null);
                paint.setColor(0x33FFFFFF);
                canvas.drawRoundRect(rect, radius, radius, paint);
                return;
            }
            float scale = Math.max(w / bmp.getWidth(), h / bmp.getHeight());
            matrix.setScale(scale, scale);
            matrix.postTranslate((w - bmp.getWidth() * scale) / 2f,
                    (h - bmp.getHeight() * scale) / 2f);
            shader.setLocalMatrix(matrix);
            canvas.drawRoundRect(rect, radius, radius, paint);
        }
    }

    /**
     * 主界面 MAC 窗口层。只在 uiStyle==13 时加；切走时把本层删掉，
     * 其他风格的背景/面板由它们自己的 applyUiStyle 负责恢复。
     */
    public static void applyChrome(Activity a, View root, int uiStyle) {
        if (a == null || root == null) return;
        if (uiStyle != UI_INDEX) {
            clearChrome(a, root, uiStyle);
            return;
        }
        try {
            int v = variant(a);
            boolean dark = v == VARIANT_DARK;
            boolean glass = v == VARIANT_GLASS;
            boolean studio = v == VARIANT_STUDIO;

            int primary = dark ? 0xFFF5F5F7 : 0xFF1D1D1F;
            int secondary = dark ? 0xFFA1A1A6 : 0xFF5F6368;
            int muted = dark ? 0xFF8E8E93 : 0xFF86868B;
            int accent = COLOR;
            int headerBg = dark ? 0xF21C1C1E : (glass ? 0xC2F4F4F6 : 0xF3F4F4F6);
            int headerBorder = dark ? 0x33FFFFFF : (glass ? 0x66FFFFFF : 0x1F000000);
            int contentBg = dark ? 0xF218181B : (glass ? 0xCCFFFFFF : 0xFCFFFFFF);
            int contentBorder = dark ? 0x33FFFFFF : (glass ? 0x66FFFFFF : 0x1F000000);
            int dockBg = dark ? 0xF21C1C1E : (glass ? 0xCCFFFFFF : 0xFCFFFFFF);
            int dockBorder = dark ? 0x33FFFFFF : (glass ? 0x66FFFFFF : 0x22000000);

            int sidebarW = dp(a, studio ? 96 : 204);
            RelativeLayout main = (RelativeLayout) root.findViewById(R.id.mainRoot);
            if (main != null) {
                View old = main.findViewWithTag("macWallpaper");
                if (old == null) {
                    ImageView iv = new ImageView(a);
                    iv.setTag("macWallpaper");
                    iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    iv.setClickable(false);
                    iv.setFocusable(false);
                    iv.setImageResource(R.drawable.mac_wallpaper);
                    main.addView(iv, 0, new RelativeLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
                }
                View shade = main.findViewWithTag("macWallShade");
                if (shade == null) {
                    shade = new View(a);
                    shade.setTag("macWallShade");
                    shade.setClickable(false);
                    shade.setFocusable(false);
                    RelativeLayout.LayoutParams slp = new RelativeLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT);
                    main.addView(shade, 1, slp);
                }
                shade.setBackgroundColor(dark ? 0x66000000
                        : (studio ? 0x33000000 : (glass ? 0x16000000 : 0x00000000)));
            }

            // 屏幕最上方的 macOS 菜单栏，独立于窗口，形成真正的桌面层级。
            if (main != null) {
                View desk = main.findViewWithTag("macDesktopBar");
                if (desk == null || !(desk instanceof MacMenuBarView)
                        || ((MacMenuBarView) desk).variant != v) {
                    if (desk != null && desk.getParent() instanceof ViewGroup)
                        ((ViewGroup) desk.getParent()).removeView(desk);
                    desk = new MacMenuBarView(a, v);
                    desk.setTag("macDesktopBar");
                    RelativeLayout.LayoutParams lp = new RelativeLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 26));
                    lp.addRule(RelativeLayout.ALIGN_PARENT_TOP);
                    main.addView(desk, lp);
                } else {
                    desk.bringToFront();
                }
            }

            LinearLayout header = (LinearLayout) root.findViewById(R.id.headerBar);
            if (header != null) {
                RelativeLayout.LayoutParams hlp = (RelativeLayout.LayoutParams) header.getLayoutParams();
                hlp.width = sidebarW;
                hlp.height = ViewGroup.LayoutParams.MATCH_PARENT;
                hlp.addRule(RelativeLayout.ALIGN_PARENT_LEFT);
                header.setLayoutParams(hlp);
                header.setOrientation(LinearLayout.VERTICAL);
                header.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
                header.setBackgroundDrawable(panel(headerBg, headerBorder, 0));
                header.setPadding(dp(a, studio ? 8 : 10), dp(a, 38), dp(a, studio ? 8 : 10), dp(a, 10));
                if (Build.VERSION.SDK_INT >= 21) header.setElevation(dp(a, dark ? 4 : 8));
                View oldLabel = header.findViewWithTag("macFinderLabel");
                if (oldLabel != null) header.removeView(oldLabel);
                View bar = header.findViewWithTag("macTitleBar");
                if (bar == null || !(bar instanceof MacTitleBarView)) {
                    if (bar != null) header.removeView(bar);
                    bar = new MacTitleBarView(a, v);
                    bar.setTag("macTitleBar");
                    header.addView(bar, 0, new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 26)));
                } else {
                    ((MacTitleBarView) bar).setVariant(v);
                }
                paintHeaderText(header, primary, accent);
            }

            View content = root.findViewById(R.id.mainContent);
            if (content != null) {
                content.setBackgroundDrawable(panel(contentBg, contentBorder, 14));
                if (Build.VERSION.SDK_INT >= 21) content.setElevation(dp(a, 10));
                RelativeLayout.LayoutParams clp = (RelativeLayout.LayoutParams) content.getLayoutParams();
                clp.topMargin = dp(a, 36);
                clp.leftMargin = dp(a, 12);
                clp.bottomMargin = dp(a, 106);
                clp.width = ViewGroup.LayoutParams.MATCH_PARENT;
                content.setLayoutParams(clp);
                if (content instanceof LinearLayout) {
                    LinearLayout box = (LinearLayout) content;
                    View menu = box.findViewWithTag("macMenuBar");
                    if (menu != null) box.removeView(menu);
                }
            }
            View dock = root.findViewById(R.id.layout_play_control);
            if (dock != null) {
                dock.setBackgroundDrawable(panel(dockBg, dockBorder, 16));
                if (Build.VERSION.SDK_INT >= 21) dock.setElevation(dp(a, 10));
                if (dock.getLayoutParams() instanceof RelativeLayout.LayoutParams) {
                    RelativeLayout.LayoutParams dlp =
                            (RelativeLayout.LayoutParams) dock.getLayoutParams();
                    dlp.leftMargin = dp(a, studio ? 108 : 216);
                    dock.setLayoutParams(dlp);
                }
            }
            // v418：窗口底板独立成层。换肤、切栏目、重建列表都会重置 header/mainContent/dock
            // 自己的背景，底板不参与这些流程，保证白窗/侧栏/Dock 始终在壁纸之上。
            if (main != null) {
                if (header != null) {
                    RelativeLayout.LayoutParams slp = new RelativeLayout.LayoutParams(
                            sidebarW, ViewGroup.LayoutParams.MATCH_PARENT);
                    slp.addRule(RelativeLayout.ALIGN_PARENT_LEFT);
                    slp.addRule(RelativeLayout.ALIGN_PARENT_TOP);
                    ensureBackdrop(a, main, "macSidebarBg", header,
                            panel(headerBg, headerBorder, 0), slp, dark ? 4 : 8);
                }
                if (content != null && content.getLayoutParams() instanceof RelativeLayout.LayoutParams) {
                    RelativeLayout.LayoutParams cp = (RelativeLayout.LayoutParams) content.getLayoutParams();
                    RelativeLayout.LayoutParams blp = new RelativeLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
                    blp.topMargin = cp.topMargin;
                    blp.leftMargin = cp.leftMargin;
                    blp.rightMargin = cp.rightMargin;
                    blp.bottomMargin = cp.bottomMargin;
                    blp.addRule(RelativeLayout.ALIGN_PARENT_TOP);
                    blp.addRule(RelativeLayout.RIGHT_OF, R.id.headerBar);
                    ensureBackdrop(a, main, "macContentBg", content,
                            panel(contentBg, contentBorder, 14), blp, 8);
                }
                if (dock != null && dock.getLayoutParams() instanceof RelativeLayout.LayoutParams) {
                    RelativeLayout.LayoutParams dp0 = (RelativeLayout.LayoutParams) dock.getLayoutParams();
                    RelativeLayout.LayoutParams blp = new RelativeLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, dp0.height);
                    blp.leftMargin = dp0.leftMargin;
                    blp.rightMargin = dp0.rightMargin;
                    blp.bottomMargin = dp0.bottomMargin;
                    blp.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM);
                    ensureBackdrop(a, main, "macDockBg", dock,
                            panel(dockBg, dockBorder, 16), blp, 8);
                }
                // 视觉面板全部交给独立底板，本体透明。否则玻璃外观两层半透明白会叠成实心，
                // 换肤时本体背景又会被重置，窗口层就整块消失。
                if (header != null) header.setBackgroundDrawable(null);
                if (content != null) content.setBackgroundDrawable(null);
                if (dock != null) dock.setBackgroundDrawable(null);
            }
            View locate = root.findViewById(R.id.btnLocateMain);
            if (locate != null) locate.setVisibility(View.GONE);
            TextView brand = (TextView) root.findViewById(R.id.tvBrand);
            if (brand != null) {
                brand.setTextColor(primary);
                brand.setTypeface(yumi.music.store.BrandFontStore.typeface(
                        a, new yumi.music.store.BrandFontStore(a).get()));
            }
            styleSidebar(a, root, v, primary, secondary, muted, glass, studio);
            // 深色底需要白字；其余三套是浅色面板，把旧白色文字统一转深灰。
            if (dark) paintDarkContent(a, root);
            else paintLightContent(a, root);
            if (a instanceof MainActivity) ((MainActivity) a).refreshSettingsNavColors();
        } catch (Throwable ignored) { }
    }

    public static void clearChrome(Activity a, View root) {
        clearChrome(a, root, 0);
    }

    public static void clearChrome(Activity a, View root, int targetStyle) {
        if (root == null) return;
        try {
            View wall = root.findViewWithTag("macWallpaper");
            if (wall != null && wall.getParent() instanceof ViewGroup)
                ((ViewGroup) wall.getParent()).removeView(wall);
            View shade = root.findViewWithTag("macWallShade");
            if (shade != null && shade.getParent() instanceof ViewGroup)
                ((ViewGroup) shade.getParent()).removeView(shade);
            for (String t : new String[]{"macSidebarBg", "macContentBg", "macDockBg"}) {
                View bd = root.findViewWithTag(t);
                if (bd != null && bd.getParent() instanceof ViewGroup)
                    ((ViewGroup) bd.getParent()).removeView(bd);
            }
            View desk = root.findViewWithTag("macDesktopBar");
            if (desk != null && desk.getParent() instanceof ViewGroup)
                ((ViewGroup) desk.getParent()).removeView(desk);
            LinearLayout header = (LinearLayout) root.findViewById(R.id.headerBar);
            if (header != null) {
                View bar = header.findViewWithTag("macTitleBar");
                if (bar != null) header.removeView(bar);
                View finder = header.findViewWithTag("macFinderLabel");
                if (finder != null) header.removeView(finder);
                View section = header.findViewWithTag("macFinderSection");
                if (section != null && section.getParent() instanceof ViewGroup)
                    ((ViewGroup) section.getParent()).removeView(section);
                View section2 = root.findViewWithTag("macFinderSection");
                if (section2 != null && section2.getParent() instanceof ViewGroup)
                    ((ViewGroup) section2.getParent()).removeView(section2);
                View libSec = header.findViewWithTag("macSidebarSection");
                if (libSec != null && libSec.getParent() instanceof ViewGroup)
                    ((ViewGroup) libSec.getParent()).removeView(libSec);
                View libSec2 = root.findViewWithTag("macSidebarSection");
                if (libSec2 != null && libSec2.getParent() instanceof ViewGroup)
                    ((ViewGroup) libSec2.getParent()).removeView(libSec2);
                String[] rows = {"macSidebarRecent", "macSidebarLocal", "macSidebarFav", "macVariantRow"};
                for (String tag : rows) {
                    View row = header.findViewWithTag(tag);
                    if (row != null && row.getParent() instanceof ViewGroup)
                        ((ViewGroup) row.getParent()).removeView(row);
                }
                View variantRow = root.findViewWithTag("macVariantRow");
                if (variantRow != null && variantRow.getParent() instanceof ViewGroup)
                    ((ViewGroup) variantRow.getParent()).removeView(variantRow);
                View lib = header.findViewWithTag("macLibraryLabel");
                if (lib != null) header.removeView(lib);
                View div = header.findViewWithTag("macLibraryDivider");
                if (div != null) header.removeView(div);
                for (String t : new String[]{"macAccountLabel", "macAccountDivider"}) {
                    View old = header.findViewWithTag(t);
                    if (old != null && old.getParent() instanceof ViewGroup)
                        ((ViewGroup) old.getParent()).removeView(old);
                }
                TextView brandRestore = (TextView) root.findViewById(R.id.btnSkin);
                if (brandRestore != null) brandRestore.setVisibility(View.VISIBLE);
                ImageView homeRestore = (ImageView) root.findViewById(R.id.btnHome);
                if (homeRestore != null) {
                    LinearLayout.LayoutParams hlp = homeRestore.getLayoutParams() instanceof LinearLayout.LayoutParams
                            ? (LinearLayout.LayoutParams) homeRestore.getLayoutParams()
                            : new LinearLayout.LayoutParams(dp(a, 48), dp(a, 48));
                    hlp.width = dp(a, 48);
                    hlp.height = dp(a, 48);
                    hlp.rightMargin = dp(a, 6);
                    homeRestore.setPadding(dp(a, 8), dp(a, 8), dp(a, 8), dp(a, 8));
                    homeRestore.setLayoutParams(hlp);
                }
                View searchRestore = root.findViewById(R.id.btnSearch);
                if (searchRestore instanceof LinearLayout) {
                    LinearLayout sr = (LinearLayout) searchRestore;
                    for (int i = 0; i < sr.getChildCount(); i++) {
                        View ch = sr.getChildAt(i);
                        if (ch instanceof TextView) ch.setVisibility(View.VISIBLE);
                    }
                    sr.setGravity(Gravity.CENTER_VERTICAL);
                    sr.setPadding(dp(a, 10), 0, dp(a, 10), 0);
                }
                header.setBackgroundDrawable(null);
                header.setPadding(dp(a, 20), dp(a, 10), dp(a, 20), dp(a, 10));
                if (Build.VERSION.SDK_INT >= 21) header.setElevation(0);
                LinearLayout tabs = (LinearLayout) root.findViewById(R.id.tabsBox);
                if (tabs != null) {
                    tabs.setGravity(Gravity.CENTER);
                    tabs.setPadding(0, 0, 0, 0);
                    int[] ids = {R.id.tabRecommend, R.id.tabPlaylist, R.id.tabDj, R.id.tabArtist};
                    for (int id : ids) {
                        LinearLayout box = (LinearLayout) root.findViewById(id);
                        if (box == null) continue;
                        View icon = box.findViewWithTag("macTabIcon");
                        if (icon != null) box.removeView(icon);
                        TextView tv = null;
                        View ind = null;
                        for (int i = 0; i < box.getChildCount(); i++) {
                            View ch = box.getChildAt(i);
                            if (ch instanceof TextView) tv = (TextView) ch;
                            else ind = ch;
                        }
                        resetTab(a, box, tv, ind, targetStyle);
                    }
                }
            }
            View content = root.findViewById(R.id.mainContent);
            if (content != null) {
                if (content instanceof LinearLayout) {
                    View menu = content.findViewWithTag("macMenuBar");
                    if (menu != null) ((LinearLayout) content).removeView(menu);
                }
                content.setBackgroundDrawable(null);
                if (Build.VERSION.SDK_INT >= 21) content.setElevation(0);
                RelativeLayout.LayoutParams clp = (RelativeLayout.LayoutParams) content.getLayoutParams();
                clp.topMargin = dp(a, 10);
                clp.bottomMargin = dp(a, 6);
                content.setLayoutParams(clp);
            }
            View dock = root.findViewById(R.id.layout_play_control);
            if (dock != null) {
                dock.setBackgroundDrawable(null);
                if (Build.VERSION.SDK_INT >= 21) dock.setElevation(0);
            }
            // 切走 MAC 后把之前为浅色面板转深的文字还原，否则深色主题上会变成深字深底。
            paintDarkContent(a, root);
            if (a instanceof MainActivity) ((MainActivity) a).refreshSettingsNavColors();
        } catch (Throwable ignored) { }
    }

    private static void styleSidebar(Activity a, View root, int v, int primary,
                                     int secondary, int muted, boolean glass, boolean studio) {
        LinearLayout header = (LinearLayout) root.findViewById(R.id.headerBar);
        LinearLayout tabs = (LinearLayout) root.findViewById(R.id.tabsBox);
        if (header == null || tabs == null) return;

        // Finder 侧栏分组标题
        TextView section = (TextView) tabs.findViewWithTag("macFinderSection");
        if (section == null) {
            section = new TextView(a);
            section.setTag("macFinderSection");
            section.setText("个人收藏");
            section.setTextSize(10);
            if (Build.VERSION.SDK_INT >= 21) section.setLetterSpacing(0.08f);
            section.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
            section.setPadding(dp(a, 8), 0, 0, 0);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 22));
            lp.topMargin = dp(a, 3);
            tabs.addView(section, 0, lp);
        }
        section.setTextColor(muted);
        section.setVisibility(studio ? View.GONE : View.VISIBLE);
        tabs.setGravity(Gravity.TOP);
        tabs.setPadding(0, 0, 0, 0);

        int[] ids = {R.id.tabRecommend, R.id.tabPlaylist, R.id.tabDj, R.id.tabArtist};
        int current = a instanceof MainActivity ? ((MainActivity) a).currentTabIndex() : -1;
        for (int i = 0; i < ids.length; i++) {
            LinearLayout box = (LinearLayout) root.findViewById(ids[i]);
            if (box == null) continue;
            TextView tv = null;
            View ind = null;
            for (int j = 0; j < box.getChildCount(); j++) {
                View ch = box.getChildAt(j);
                if (ch instanceof TextView) tv = (TextView) ch;
                else if (!"macTabIcon".equals(ch.getTag())) ind = ch;
            }
            styleTab(a, box, tv, ind, current == i, v);
        }

        // Finder 侧栏「资料库」分组：三个真实入口，填充下半区并保持可点。
        TextView libSec = (TextView) tabs.findViewWithTag("macSidebarSection");
        if (libSec == null) {
            libSec = new TextView(a);
            libSec.setTag("macSidebarSection");
            libSec.setText("资料库");
            libSec.setTextSize(10);
            if (Build.VERSION.SDK_INT >= 21) libSec.setLetterSpacing(0.08f);
            libSec.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
            libSec.setPadding(dp(a, 8), 0, 0, 0);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 20));
            lp.topMargin = dp(a, 14);
            tabs.addView(libSec, lp);
        }
        libSec.setTextColor(muted);
        libSec.setVisibility(studio ? View.GONE : View.VISIBLE);
        if (!studio) {
            addSidebarRow(a, tabs, "macSidebarRecent", "最近播放", "icons/mac_clock.svg", 1,
                    secondary);
            addSidebarRow(a, tabs, "macSidebarLocal", "本地音乐", "icons/mac_folder.svg", 2,
                    secondary);
            addSidebarRow(a, tabs, "macSidebarFav", "我的收藏", "icons/mac_heart.svg", 0,
                    secondary);
        } else {
            String[] hide = {"macSidebarRecent", "macSidebarLocal", "macSidebarFav"};
            for (String tag : hide) {
                View row = tabs.findViewWithTag(tag);
                if (row != null) row.setVisibility(View.GONE);
            }
        }

        // 同一主题的外观入口，放在资料库下面。
        addVariantRow(a, tabs, studio, secondary);

        // 品牌行：Finder 工具栏的 Apple 标 + YUMI
        LinearLayout brandRow = (LinearLayout) root.findViewById(R.id.headerBrand);
        if (brandRow != null) {
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            blp.topMargin = dp(a, 2);
            brandRow.setLayoutParams(blp);
            brandRow.setGravity(studio ? Gravity.CENTER : (Gravity.LEFT | Gravity.CENTER_VERTICAL));
            ImageView home = (ImageView) root.findViewById(R.id.btnHome);
            if (home != null) {
                LinearLayout.LayoutParams lp = home.getLayoutParams() instanceof LinearLayout.LayoutParams
                        ? (LinearLayout.LayoutParams) home.getLayoutParams()
                        : new LinearLayout.LayoutParams(dp(a, 30), dp(a, 30));
                lp.width = dp(a, studio ? 34 : 30);
                lp.height = dp(a, studio ? 34 : 30);
                lp.leftMargin = 0;
                home.setLayoutParams(lp);
                home.setPadding(dp(a, 3), dp(a, 3), dp(a, 3), dp(a, 3));
            }
            TextView brand = (TextView) root.findViewById(R.id.btnSkin);
            if (brand != null) {
                brand.setVisibility(studio ? View.GONE : View.VISIBLE);
                brand.setTextSize(17);
                brand.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
                if (Build.VERSION.SDK_INT >= 21) brand.setLetterSpacing(0.04f);
                brand.setTextColor(primary);
                brand.setPadding(dp(a, 4), 0, 0, 0);
            }
        }

        // Finder 搜索胶囊：浅灰底 + 细图标 + 灰色提示
        LinearLayout search = (LinearLayout) root.findViewById(R.id.btnSearch);
        if (search != null) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    dp(a, studio ? 44 : 184), dp(a, 32));
            lp.topMargin = dp(a, 10);
            lp.gravity = Gravity.CENTER_HORIZONTAL;
            search.setLayoutParams(lp);
            search.setGravity(studio ? Gravity.CENTER : Gravity.CENTER_VERTICAL);
            search.setBackgroundDrawable(panel(
                    v == VARIANT_DARK ? 0x1AFFFFFF : (glass ? 0x40FFFFFF : 0xE9E9EE),
                    v == VARIANT_DARK ? 0x33FFFFFF : 0x14000000, 8));
            search.setPadding(dp(a, studio ? 0 : 8), 0, dp(a, studio ? 0 : 8), 0);
            ImageView icon = (ImageView) root.findViewById(R.id.ivSearchIcon);
            if (icon != null) {
                LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(a, 15), dp(a, 15));
                ilp.rightMargin = 0;
                icon.setLayoutParams(ilp);
                icon.setImageBitmap(SvgIcon.render(a, "icons/mac_search.svg",
                        v == VARIANT_DARK ? 0xFFA1A1A6 : 0xFF77777C, dp(a, 15)));
            }
            if (search.getChildCount() > 1 && search.getChildAt(1) instanceof TextView) {
                TextView hint = (TextView) search.getChildAt(1);
                hint.setTag("macSearchHint");
                hint.setVisibility(studio ? View.GONE : View.VISIBLE);
                hint.setTextSize(12);
                hint.setTextColor(v == VARIANT_DARK ? 0xFFA1A1A6 : 0xFF77777C);
                hint.setPadding(dp(a, 6), 0, 0, 0);
            }
        }

        // v420：Finder 侧栏底部收成固定页脚。搜索、账户、设置不再和资料库行挤在
        // 同一个垂直流里，避免截图里搜索图标悬空、账户/设置贴到窗口底边。
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        tlp.leftMargin = 0;
        tlp.rightMargin = 0;
        tabs.setLayoutParams(tlp);
        styleSidebarBottom(a, root, v, muted, studio, primary);
        paintHeaderText(header, primary, COLOR);
        // paintHeaderText 会把 tab 也刷成主文字色；重新套一次当前选中态
        for (int i = 0; i < ids.length; i++) {
            LinearLayout box = (LinearLayout) root.findViewById(ids[i]);
            if (box == null) continue;
            TextView tv = null;
            View ind = null;
            for (int j = 0; j < box.getChildCount(); j++) {
                View ch = box.getChildAt(j);
                if (ch instanceof TextView) tv = (TextView) ch;
                else if (!"macTabIcon".equals(ch.getTag())) ind = ch;
            }
            styleTab(a, box, tv, ind, current == i, v);
        }
    }

    private static void styleSidebarBottom(Activity a, View root, int v, int muted,
                                           boolean studio, int primary) {
        LinearLayout header = (LinearLayout) root.findViewById(R.id.headerBar);
        if (header == null) return;
        for (String t : new String[]{"macAccountLabel", "macAccountDivider"}) {
            View old = header.findViewWithTag(t);
            if (old != null && old.getParent() instanceof ViewGroup)
                ((ViewGroup) old.getParent()).removeView(old);
        }

        LinearLayout search = (LinearLayout) root.findViewById(R.id.btnSearch);
        if (search != null) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    studio ? dp(a, 44) : ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 32));
            lp.gravity = studio ? Gravity.CENTER_HORIZONTAL : Gravity.LEFT;
            lp.topMargin = dp(a, 8);
            search.setLayoutParams(lp);
            search.setGravity(studio ? Gravity.CENTER : Gravity.CENTER_VERTICAL);
            search.setPadding(dp(a, studio ? 0 : 8), 0, dp(a, studio ? 0 : 8), 0);
            search.setBackgroundDrawable(panel(
                    v == VARIANT_DARK ? 0x1AFFFFFF : (v == VARIANT_GLASS ? 0x40FFFFFF : 0xE9E9EE),
                    v == VARIANT_DARK ? 0x33FFFFFF : 0x14000000, 8));
            ImageView icon = (ImageView) root.findViewById(R.id.ivSearchIcon);
            if (icon != null) {
                LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(a, 15), dp(a, 15));
                icon.setLayoutParams(ilp);
                icon.setImageBitmap(SvgIcon.render(a, "icons/mac_search.svg",
                        v == VARIANT_DARK ? 0xFFA1A1A6 : 0xFF77777C, dp(a, 15)));
            }
            if (search.getChildCount() > 1 && search.getChildAt(1) instanceof TextView) {
                TextView hint = (TextView) search.getChildAt(1);
                hint.setTag("macSearchHint");
                hint.setVisibility(studio ? View.GONE : View.VISIBLE);
                hint.setText("搜索");
                hint.setTextSize(11);
                hint.setTextColor(v == VARIANT_DARK ? 0xFFA1A1A6 : 0xFF77777C);
                hint.setPadding(dp(a, 6), 0, 0, 0);
            }
        }

        View me = root.findViewById(R.id.btnMineEntry);
        View settings = root.findViewById(R.id.btnSettingsEntry);
        LinearLayout row = me != null && me.getParent() instanceof LinearLayout
                ? (LinearLayout) me.getParent() : null;
        if (row == null || row == header) {
            row = new LinearLayout(a);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER);
            row.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 34)));
            if (me != null) row.addView(me, new LinearLayout.LayoutParams(dp(a, 30), dp(a, 30)));
            if (settings != null) row.addView(settings, new LinearLayout.LayoutParams(dp(a, 30), dp(a, 30)));
            header.addView(row);
        }
        row.setGravity(studio ? Gravity.CENTER : (Gravity.LEFT | Gravity.CENTER_VERTICAL));
        row.setPadding(0, dp(a, 6), 0, 0);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 34));
        row.setLayoutParams(rowLp);

        if (!studio && row != header) {
            TextView label = new TextView(a);
            label.setTag("macAccountLabel");
            label.setText("账户");
            label.setTextSize(10);
            label.setTextColor(muted);
            if (Build.VERSION.SDK_INT >= 21) label.setLetterSpacing(0.08f);
            label.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
            label.setPadding(dp(a, 2), 0, 0, 0);
            int idx = header.indexOfChild(row);
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 20));
            llp.topMargin = dp(a, 8);
            header.addView(label, idx, llp);

            View line = new View(a);
            line.setTag("macAccountDivider");
            line.setBackgroundColor(v == VARIANT_DARK ? 0x22FFFFFF : 0x12000000);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 1));
            dlp.topMargin = dp(a, 6);
            dlp.bottomMargin = dp(a, 2);
            header.addView(line, idx + 1, dlp);
        }

        styleFooterIcon(root, R.id.btnMineEntry, studio);
        styleFooterIcon(root, R.id.btnSettingsEntry, studio);
    }

    private static void addSidebarRow(Activity a, LinearLayout tabs, String tag,
                                      String label, String asset, final int mode,
                                      int textColor) {
        LinearLayout row = (LinearLayout) tabs.findViewWithTag(tag);
        if (row == null) {
            row = new LinearLayout(a);
            row.setTag(tag);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(a, 8), 0, dp(a, 8), 0);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 38));
            lp.topMargin = dp(a, 1);
            row.setLayoutParams(lp);

            ImageView icon = new ImageView(a);
            icon.setTag("macSidebarIcon");
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(a, 16), dp(a, 16));
            ilp.rightMargin = dp(a, 9);
            icon.setLayoutParams(ilp);
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            row.addView(icon);

            TextView tv = new TextView(a);
            tv.setText(label);
            tv.setTag("macSidebarText");
            tv.setTextSize(12.5f);
            tv.setSingleLine(true);
            tv.setEllipsize(android.text.TextUtils.TruncateAt.END);
            row.addView(tv, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            row.setClickable(true);
            row.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    if (v.getContext() instanceof MainActivity)
                        ((MainActivity) v.getContext()).openMacLibrary(mode);
                }
            });
            tabs.addView(row);
        }
        row.setVisibility(View.VISIBLE);
        View icon = row.findViewWithTag("macSidebarIcon");
        if (icon instanceof ImageView) {
            ((ImageView) icon).setImageBitmap(SvgIcon.render(a, asset, textColor, dp(a, 16)));
        }
        View tv = row.findViewWithTag("macSidebarText");
        if (tv instanceof TextView) ((TextView) tv).setTextColor(textColor);
    }

    /** v417：侧栏外观入口，打开同一主题的四套外观选择。 */
    private static void addVariantRow(Activity a, LinearLayout tabs, boolean studio, int textColor) {
        LinearLayout row = (LinearLayout) tabs.findViewWithTag("macVariantRow");
        if (row == null) {
            row = new LinearLayout(a);
            row.setTag("macVariantRow");
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(a, 8), 0, dp(a, 8), 0);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 38));
            lp.topMargin = dp(a, 12);
            row.setLayoutParams(lp);

            ImageView icon = new ImageView(a);
            icon.setTag("macVariantIcon");
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(a, 16), dp(a, 16));
            ilp.rightMargin = dp(a, 9);
            icon.setLayoutParams(ilp);
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            row.addView(icon);

            TextView tv = new TextView(a);
            tv.setText("外观");
            tv.setTag("macVariantText");
            tv.setTextSize(12.5f);
            tv.setSingleLine(true);
            row.addView(tv, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.setClickable(true);
            row.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    if (v.getContext() instanceof Activity)
                        showVariantDialog((Activity) v.getContext());
                }
            });
            tabs.addView(row);
        }
        row.setVisibility(View.VISIBLE);
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) row.getLayoutParams();
        lp.height = dp(a, studio ? 44 : 38);
        lp.topMargin = dp(a, studio ? 8 : 12);
        row.setLayoutParams(lp);
        row.setPadding(dp(a, studio ? 0 : 8), 0, dp(a, studio ? 0 : 8), 0);
        row.setGravity(studio ? Gravity.CENTER : Gravity.CENTER_VERTICAL);
        View icon = row.findViewWithTag("macVariantIcon");
        if (icon instanceof ImageView) {
            ((ImageView) icon).setImageBitmap(SvgIcon.render(a, "icons/mac_palette.svg",
                    textColor, dp(a, 16)));
            LinearLayout.LayoutParams ilp = (LinearLayout.LayoutParams) icon.getLayoutParams();
            ilp.width = dp(a, studio ? 20 : 16);
            ilp.height = dp(a, studio ? 20 : 16);
            ilp.rightMargin = dp(a, studio ? 0 : 9);
            icon.setLayoutParams(ilp);
        }
        View tv = row.findViewWithTag("macVariantText");
        if (tv instanceof TextView) {
            ((TextView) tv).setTextColor(textColor);
            tv.setVisibility(studio ? View.GONE : View.VISIBLE);
        }
    }

    private static void styleFooterIcon(View root, int id, boolean studio) {
        View v = root.findViewById(id);
        if (v == null) return;
        LinearLayout.LayoutParams lp = v.getLayoutParams() instanceof LinearLayout.LayoutParams
                ? (LinearLayout.LayoutParams) v.getLayoutParams()
                : new LinearLayout.LayoutParams(dp(v.getContext(), 30), dp(v.getContext(), 30));
        lp.width = dp(v.getContext(), 30);
        lp.height = dp(v.getContext(), 30);
        lp.leftMargin = dp(v.getContext(), studio ? 0 : 3);
        lp.rightMargin = dp(v.getContext(), studio ? 0 : 0);
        v.setLayoutParams(lp);
        if (v instanceof ImageView) ((ImageView) v).setScaleType(ImageView.ScaleType.FIT_CENTER);
    }

    public static void styleTab(Context c, LinearLayout box, TextView tv, View ind, boolean active) {
        styleTab(c, box, tv, ind, active, variant(c));
    }

    private static void styleTab(Context c, LinearLayout box, TextView tv, View ind,
                                 boolean active, int v) {
        if (box == null || tv == null) return;
        boolean dark = v == VARIANT_DARK;
        boolean studio = v == VARIANT_STUDIO;
        int inactive = dark ? 0xFFA1A1A6 : (v == VARIANT_GLASS ? 0xFF42474F : 0xFF5F6368);
        int accent = COLOR;
        String iconPath = tabIconAsset(box.getId());
        ImageView icon = (ImageView) box.findViewWithTag("macTabIcon");
        if (icon == null && iconPath != null) {
            icon = new ImageView(c);
            icon.setTag("macTabIcon");
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            box.addView(icon, 0);
        }
        int iconSize = studio ? 20 : 17;
        if (icon != null) {
            LinearLayout.LayoutParams ilp = icon.getLayoutParams() instanceof LinearLayout.LayoutParams
                    ? (LinearLayout.LayoutParams) icon.getLayoutParams()
                    : new LinearLayout.LayoutParams(dp(c, iconSize), dp(c, iconSize));
            ilp.width = dp(c, iconSize);
            ilp.height = dp(c, iconSize);
            ilp.rightMargin = dp(c, studio ? 0 : 8);
            ilp.bottomMargin = dp(c, studio ? 4 : 0);
            icon.setLayoutParams(ilp);
            if (iconPath != null) icon.setImageBitmap(SvgIcon.render(c, iconPath,
                    active ? accent : inactive, dp(c, iconSize)));
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(c, studio ? 64 : 40));
        lp.topMargin = dp(c, 2);
        box.setLayoutParams(lp);
        box.setOrientation(studio ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        box.setGravity(studio ? Gravity.CENTER : Gravity.CENTER_VERTICAL);
        box.setPadding(dp(c, studio ? 0 : 8), 0, dp(c, studio ? 0 : 8), 0);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(c, studio ? 9 : 7));
        bg.setColor(active ? (dark ? 0x260A84FF : 0x1A0A84FF) : 0x00000000);
        box.setBackgroundDrawable(bg);
        if (ind != null) ind.setVisibility(View.GONE);
        tv.setTextColor(active ? accent : inactive);
        tv.setTextSize(studio ? 9 : 13);
        tv.setTypeface(active ? Typeface.create("sans-serif-medium", Typeface.NORMAL)
                : Typeface.create("sans-serif", Typeface.NORMAL));
        tv.setGravity(studio ? Gravity.CENTER : (Gravity.LEFT | Gravity.CENTER_VERTICAL));
        tv.setPadding(0, 0, 0, 0);
        tv.setSingleLine(true);
        tv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tlp = studio
                ? new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                : new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tv.setLayoutParams(tlp);
    }

    private static void resetTab(Context c, LinearLayout box, TextView tv, View ind, int targetStyle) {
        if (box == null) return;
        View icon = box.findViewWithTag("macTabIcon");
        if (icon != null) box.removeView(icon);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(0, 0, 0, 0);
        box.setBackgroundDrawable(null);
        LinearLayout.LayoutParams lp;
        if (targetStyle == 3) lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        else lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        box.setLayoutParams(lp);
        if (tv != null) {
            tv.setTextSize(19);
            tv.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
            tv.setGravity(Gravity.CENTER);
            tv.setPadding(dp(c, 18), dp(c, 6), dp(c, 18), dp(c, 4));
            tv.setSingleLine(false);
            tv.setEllipsize(null);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tv.setLayoutParams(tlp);
        }
        if (ind != null) ind.setVisibility(View.INVISIBLE);
    }

    private static String tabIconAsset(int id) {
        if (id == R.id.tabRecommend) return "icons/mac_house.svg";
        if (id == R.id.tabPlaylist) return "icons/mac_playlist.svg";
        if (id == R.id.tabDj) return "icons/mac_radio.svg";
        if (id == R.id.tabArtist) return "icons/mac_mic.svg";
        return null;
    }

    /** 离开 MAC 时撤销 paintLightTree 的三种深灰，只还原这三个精确色值，不碰主题色文字。 */
    public static void paintDarkContent(Activity a, View root) {
        if (a == null || root == null) return;
        int[] ids = {R.id.mainContent, R.id.minePanel, R.id.layout_play_control,
                R.id.settingsContentScroll, R.id.settingsRailScroll,
                R.id.containerAppearance, R.id.containerDisplay,
                R.id.containerQuality, R.id.containerSrc, R.id.containerSound,
                R.id.containerPlay, R.id.containerSleep};
        for (int id : ids) {
            View v = root.findViewById(id);
            if (v != null) paintDarkTree(v);
        }
    }

    private static void paintDarkTree(View v) {
        if (v == null) return;
        if (v instanceof TextView) {
            int c = ((TextView) v).getCurrentTextColor();
            if (c == 0xFF1D1D1F || c == 0xFF222326) ((TextView) v).setTextColor(0xFFFFFFFF);
            else if (c == 0xFF6E6E73 || c == 0xFF6B7078) ((TextView) v).setTextColor(0xB3FFFFFF);
            else if (c == 0xFF8E8E93 || c == 0xFF9AA0A8) ((TextView) v).setTextColor(0x66FFFFFF);
            else if (c == 0xFF7A7F87) ((TextView) v).setTextColor(0xB3FFFFFF);
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) paintDarkTree(g.getChildAt(i));
        }
    }

    /** 大播放页 MAC 音乐面板；只在 style==8 时加。 */
    public static void applyPlayChrome(Activity a, View overlay, boolean mac) {
        if (a == null || overlay == null) return;
        if (!mac) {
            if ("macPlay".equals(String.valueOf(overlay.getTag()))) {
                overlay.setBackgroundResource(R.drawable.bg_main_grad);
                overlay.setTag(null);
                View body = overlay.findViewById(R.id.ovBody);
                if (body != null) body.setBackgroundDrawable(null);
            }
            return;
        }
        try {
            overlay.setTag("macPlay");
            overlay.setBackgroundDrawable(panel(0xF21C1C1E, 0x33FFFFFF, 0));
            View body = overlay.findViewById(R.id.ovBody);
            if (body != null) {
                body.setBackgroundDrawable(panel(0x14FFFFFF, 0x22FFFFFF, 18));
                body.setPadding(dp(a, 12), dp(a, 10), dp(a, 12), dp(a, 10));
            }
            TextView title = (TextView) overlay.findViewById(R.id.tvOverlayTitle);
            if (title != null) {
                title.setTextColor(0xFFFFFFFF);
                title.setShadowLayer(0f, 0f, 0f, 0);
            }
            TextView artist = (TextView) overlay.findViewById(R.id.tvOverlayArtist);
            if (artist != null) {
                artist.setTextColor(0xFFB0B0B8);
                artist.setShadowLayer(0f, 0f, 0f, 0);
            }
            TextView cur = (TextView) overlay.findViewById(R.id.tvOvLyricCurrent);
            if (cur != null) cur.setTextColor(0xFFFFFFFF);
            int[] next = {R.id.tvOvLyricNext1, R.id.tvOvLyricNext2, R.id.tvOvLyricNext3,
                    R.id.tvOvLyricNext4, R.id.tvOvLyricNext5};
            for (int id : next) {
                TextView t = (TextView) overlay.findViewById(id);
                if (t != null) t.setTextColor(0xFF98989F);
            }
            View queue = overlay.findViewById(R.id.ovQueuePanel);
            if (queue != null) {
                queue.setBackgroundDrawable(panel(0x14FFFFFF, 0x22FFFFFF, 16));
            }
        } catch (Throwable ignored) { }
    }

    /** 当前是否 MAC 桌面（UI 13）。 */
    public static boolean isMac(Context c) {
        try {
            return new yumi.music.store.UiStyleStore(c).get() == UI_INDEX;
        } catch (Throwable t) {
            return false;
        }
    }

    /** MAC 浅色内容区：把面板里的白字整体转成深灰；主题色文字、蓝底按钮保持原样。 */
    public static void paintLightContent(Activity a, View root) {
        if (a == null || root == null || !isMac(a)) return;
        int[] ids = {R.id.mainContent, R.id.minePanel, R.id.layout_play_control,
                R.id.settingsContentScroll, R.id.settingsRailScroll,
                R.id.containerAppearance, R.id.containerDisplay,
                R.id.containerQuality, R.id.containerSrc, R.id.containerSound,
                R.id.containerPlay, R.id.containerSleep};
        for (int id : ids) {
            View v = root.findViewById(id);
            if (v != null) paintLightTree(a, v);
        }
    }

    public static void paintLightTree(Context c, View v) {
        if (c == null || v == null || !isMac(c)) return;
        paintLightTreeForce(v);
    }

    /** 同一套白字转深灰规则，给 iPhone 浅色面板复用；不检查当前 UI 是否为 MAC。 */
    public static void paintLightTreeForce(View v) {
        if (v == null) return;
        if (v instanceof TextView) {
            TextView t = (TextView) v;
            int cur = t.getCurrentTextColor();
            if (!isWhitish(cur)) {
                // 已经是深色/主题色，递归子级（TextView 一般没有子级）
            } else if (!keepLightText(t)) {
                int a = Color.alpha(cur);
                if (a >= 0xB0) t.setTextColor(0xFF1D1D1F);        // 主文字
                else if (a >= 0x50) t.setTextColor(0xFF5F6368);   // 次级/说明文字
                else t.setTextColor(0xFF7A7F84);                  // 极弱提示，仍要能看见
            }
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) paintLightTreeForce(g.getChildAt(i));
        }
    }

    private static boolean isWhitish(int c) {
        int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
        return Color.alpha(c) > 0 && r >= 190 && g >= 190 && b >= 190;
    }

    /** 蓝底按钮、深色玻璃上的白字保持白色；浅色卡片/透明底的白字转深。 */
    private static boolean keepLightText(TextView t) {
        Drawable d = t.getBackground();
        int bg = bgColor(d);
        if (bg == -1) return false; // 透明底：转深
        if (bg == -2) return t.isClickable(); // 状态不明：按钮先保守保留
        int a = Color.alpha(bg);
        if (a < 0x30) return false; // 几乎透明的描边/高光，按透明底处理
        if (AccentSkin.isThemeAccentColor(bg)) return true;
        return luminance(bg) < 0.48f;
    }

    private static float luminance(int c) {
        int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
        return (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f;
    }

    /** 取背景实色；-1 透明/无背景；-2 状态列表当前态未知。 */
    private static int bgColor(Drawable d) {
        if (d == null) return -1;
        if (d instanceof ColorDrawable) return ((ColorDrawable) d).getColor();
        if (d instanceof GradientDrawable) {
            try {
                java.lang.reflect.Method m = GradientDrawable.class.getMethod("getColor");
                Object o = m.invoke(d);
                if (o instanceof Integer) return (Integer) o;
            } catch (Throwable ignored) { }
            try {
                java.lang.reflect.Field f = GradientDrawable.class.getDeclaredField("mFillPaint");
                f.setAccessible(true);
                Object o = f.get(d);
                if (o instanceof android.graphics.Paint)
                    return ((android.graphics.Paint) o).getColor();
            } catch (Throwable ignored) { }
            return -2;
        }
        if (d instanceof LayerDrawable) {
            LayerDrawable l = (LayerDrawable) d;
            for (int i = 0; i < l.getNumberOfLayers(); i++) {
                int c = bgColor(l.getDrawable(i));
                if (c != -1 && c != -2 && Color.alpha(c) >= 0x30) return c;
            }
            return -1;
        }
        if (d instanceof StateListDrawable) {
            Drawable cur = ((StateListDrawable) d).getCurrent();
            if (cur != null) {
                int c = bgColor(cur);
                if (c != -1) return c;
            }
            return -2;
        }
        if (d instanceof InsetDrawable) return bgColor(((InsetDrawable) d).getDrawable());
        return -2;
    }

    private static void paintHeaderText(View v, int color, int accent) {
        if (v instanceof TextView) {
            TextView t = (TextView) v;
            if ("macFinderLabel".equals(String.valueOf(t.getTag()))
                    || "macFinderSection".equals(String.valueOf(t.getTag()))
                    || "macLibraryLabel".equals(String.valueOf(t.getTag()))
                    || "macSidebarSection".equals(String.valueOf(t.getTag()))
                    || "macSidebarText".equals(String.valueOf(t.getTag()))
                    || "macVariantText".equals(String.valueOf(t.getTag()))
                    || "macSearchHint".equals(String.valueOf(t.getTag()))) {
                t.setTextColor(0xFF86868B);
                return;
            }
            int cur = t.getCurrentTextColor();
            if (t.isSelected() || AccentSkin.isThemeAccentColor(cur)) {
                t.setTextColor(accent);
            } else {
                t.setTextColor(color);
            }
            return;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) paintHeaderText(g.getChildAt(i), color, accent);
        }
    }

    private static void ensureBackdrop(Activity a, RelativeLayout main, String tag, View target,
                                      Drawable bg, RelativeLayout.LayoutParams lp, float elevationDp) {
        View v = main.findViewWithTag(tag);
        if (v == null) {
            v = new View(a);
            v.setTag(tag);
            v.setClickable(false);
            v.setFocusable(false);
        } else {
            if (v.getParent() == main) main.removeView(v);
        }
        int index = target == null ? 0 : main.indexOfChild(target);
        if (index < 0) index = 0;
        main.addView(v, index, lp);
        v.setBackgroundDrawable(bg);
        if (Build.VERSION.SDK_INT >= 21) v.setElevation(dp(a, elevationDp));
    }

    private static GradientDrawable panel(int color, int border, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        if (radiusDp > 0) g.setCornerRadius(radiusDp);
        if (border != 0) g.setStroke(1, border);
        return g;
    }

    private static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    /** 顶部红黄绿窗口按钮 + 菜单文字，全部 Canvas 自绘，不依赖图片。 */
    private static class MacTitleBarView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float d;
        private int variant;

        MacTitleBarView(Context c, int variant) {
            super(c);
            d = c.getResources().getDisplayMetrics().density;
            this.variant = variant;
            setClickable(false);
            setFocusable(false);
            setContentDescription("MAC 窗口按钮");
        }

        void setVariant(int v) {
            if (variant != v) {
                variant = v;
                invalidate();
            }
        }

        @Override
        protected void onDraw(Canvas c) {
            super.onDraw(c);
            float h = getHeight(), w = getWidth();
            float y = h / 2f;
            float r = dp(5.0f);
            dot(c, dp(10), y, r, 0xFFFF5F57);
            dot(c, dp(25), y, r, 0xFFFEBC2E);
            dot(c, dp(40), y, r, 0xFF28C840);

            p.setColor(variant == VARIANT_DARK ? 0xFFF5F5F7 : 0xFF1D1D1F);
            p.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
            p.setTextSize(dp(9));
            // 极简 Studio 只有 96dp，标题放进会裁切；只保留红黄绿窗口点。
            if (variant != VARIANT_STUDIO && w >= dp(110)) {
                c.drawText("YUMI MUSIC", dp(54), y + dp(3), p);
            }

            // 168dp 的 MAC 竖栏标题条放不下右侧菜单，画出来只会压住标题；窄条只保留窗口点和品牌。
            if (w >= dp(300)) {
                p.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL));
                p.setColor(variant == VARIANT_DARK ? 0xFF8E8E93 : 0xFF6E6E73);
                p.setTextSize(dp(7.5f));
                float x = w - dp(8);
                p.setTextAlign(Paint.Align.RIGHT);
                c.drawText("播放    资料库    广播", x, y + dp(2.5f), p);
                p.setTextAlign(Paint.Align.LEFT);
            }
        }

        private void dot(Canvas c, float x, float y, float r, int color) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(color);
            c.drawCircle(x, y, r, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(0.6f));
            p.setColor(0x33000000);
            c.drawCircle(x, y, r, p);
            p.setStyle(Paint.Style.FILL);
        }

        private float dp(float v) { return v * d; }
    }

    /** 内容区顶部的 macOS 菜单栏：Apple 标 + 应用名 + 菜单 + 时间/电量。 */
    private static class MacMenuBarView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float d;
        private final Bitmap apple;
        final int variant;

        MacMenuBarView(Context c, int v) {
            super(c);
            d = c.getResources().getDisplayMetrics().density;
            variant = v;
            setClickable(false);
            setFocusable(false);
            setContentDescription("MAC 菜单栏");
            setBackgroundDrawable(panel(v == VARIANT_DARK ? 0xF21C1C1E
                    : (v == VARIANT_GLASS ? 0xCCF8F8FA : 0xF7F8F8FA),
                    v == VARIANT_DARK ? 0x33FFFFFF : 0x14000000, 0));
            apple = SvgIcon.render(c, "icons/home/p0_0.svg",
                    v == VARIANT_DARK ? 0xFFF5F5F7 : 0xFF1D1D1F, Math.round(15 * d));
        }

        @Override
        protected void onDraw(Canvas c) {
            super.onDraw(c);
            boolean dark = variant == VARIANT_DARK;
            float w = getWidth(), h = getHeight();
            p.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
            p.setTextSize(dp(9.5f));
            float baseline = h / 2f - (p.descent() + p.ascent()) / 2f;
            p.setStyle(Paint.Style.FILL);
            if (apple != null) c.drawBitmap(apple, dp(10), (h - apple.getHeight()) / 2f, p);
            else {
                p.setColor(dark ? 0xFFF5F5F7 : 0xFF1D1D1F);
                c.drawCircle(dp(18), h / 2f, dp(6), p);
            }

            float x = dp(32);
            p.setColor(dark ? 0xFFF5F5F7 : 0xFF1D1D1F);
            c.drawText("YUMI Music", x, baseline, p);
            x += p.measureText("YUMI Music") + dp(18);

            if (w >= dp(500)) {
                p.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL));
                p.setTextSize(dp(8));
                p.setColor(dark ? 0xFFC7C7CC : 0xFF3A3A3C);
                String[] menus = {"文件", "编辑", "显示", "播放", "窗口", "帮助"};
                for (String m : menus) {
                    c.drawText(m, x, baseline, p);
                    x += p.measureText(m) + dp(13);
                }
            }

            // 右侧 WiFi + 时间 + 电池，macOS 菜单栏的固定视觉锚点。
            float wx = w - dp(72), wy = h / 2f + dp(3);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(0.7f));
            p.setColor(dark ? 0xFF8E8E93 : 0xFF86868B);
            for (int i = 1; i <= 3; i++) {
                float r = dp(2.2f * i);
                c.drawArc(new RectF(wx - r, wy - r, wx + r, wy + r), 200, 140, false, p);
            }
            p.setStyle(Paint.Style.FILL);
            c.drawCircle(wx, wy + dp(5.2f), dp(0.9f), p);

            p.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL));
            p.setTextSize(dp(7.5f));
            p.setColor(dark ? 0xFF8E8E93 : 0xFF6E6E73);
            String time = new SimpleDateFormat("EEE HH:mm", Locale.CHINA).format(new Date());
            p.setTextAlign(Paint.Align.RIGHT);
            c.drawText(time, w - dp(48), baseline, p);
            p.setTextAlign(Paint.Align.LEFT);

            float bx = w - dp(30), by = (h - dp(8)) / 2f;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(0.8f));
            p.setColor(dark ? 0xFF8E8E93 : 0xFF86868B);
            c.drawRoundRect(new RectF(bx, by, bx + dp(17), by + dp(8)), dp(2), dp(2), p);
            c.drawRect(bx + dp(17), by + dp(2.2f), bx + dp(19), by + dp(5.8f), p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFF34C759);
            c.drawRect(bx + dp(2), by + dp(2), bx + dp(15), by + dp(6), p);
            // 屏幕菜单栏底部的 1px 分线
            p.setColor(dark ? 0x33FFFFFF : 0x14000000);
            c.drawRect(0, h - dp(1), w, h, p);
            if (getWindowToken() != null) postInvalidateDelayed(30000);
        }

        private float dp(float v) { return v * d; }
    }
}
