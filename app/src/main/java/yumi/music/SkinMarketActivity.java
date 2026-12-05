package yumi.music;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.content.Context;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.EditText;
import android.text.Editable;
import android.text.TextWatcher;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

import yumi.music.store.SkinPackManager;

/** 在线皮肤商店：分类下载，不再一个皮肤发一个 APK。 */
public class SkinMarketActivity extends Activity {

    /** 外观页主题商店分类深链：只打开指定分类 */
    public static final String EXTRA_KIND = "skin_kind";

    private static final String[] CAT_NAMES = {
            "全部", "UI风格", "播放页风格", "唱片样式", "主页小房子", "YUMI字体", "全局字体",
            "启动图", "软件图标", "背景壁纸", "配色"
    };
    private static final String[] CAT_TYPES = {
            "", SkinPackManager.T_UI, SkinPackManager.T_PLAY, SkinPackManager.T_COVER,
            SkinPackManager.T_HOME, SkinPackManager.T_BRAND_FONT, SkinPackManager.T_GLOBAL_FONT,
            SkinPackManager.T_SPLASH, SkinPackManager.T_APP_ICON, SkinPackManager.T_BACKGROUND,
            SkinPackManager.T_COLOR
    };
    private static final String[] BG_SUBS = {"全部", "暗色", "渐变", "极简", "自然", "几何", "城市", "腊梅", "冬雪"};

    private LinearLayout content;
    private LinearLayout catRow;
    private TextView status;
    private List<SkinPackManager.Item> items = new ArrayList<SkinPackManager.Item>();
    private int category = 0;
    private int accent = 0xFF2FC6C6;
    private LinearLayout bgBar;
    private EditText bgSearch;
    private HorizontalScrollView bgSubScroll;
    private LinearLayout bgSubRow;
    private String bgSub = "";
    private String bgQuery = "";
    private final java.util.HashMap<String, Bitmap> bgThumbCache = new java.util.HashMap<String, Bitmap>();
    private final java.util.concurrent.ExecutorService thumbPool =
            java.util.concurrent.Executors.newFixedThreadPool(3);
    private int dpDensity;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ImmersiveUtil.apply(this);
        // v361：不再锁方向。旧实现按宿主配置强制竖/横，手机横屏进来时配置可能仍是竖屏，
        // 结果用户被硬切成竖屏；这里交给系统 + configChanges 跟随真实方向。
        try { accent = new yumi.music.store.SkinStore(this).getAccent(); } catch (Throwable ignored) { }
        dpDensity = (int) getResources().getDisplayMetrics().density;
        try {
            String kind = getIntent().getStringExtra(EXTRA_KIND);
            if (kind != null && kind.length() > 0) {
                for (int i = 0; i < CAT_TYPES.length; i++) {
                    if (CAT_TYPES[i].equals(kind)) { category = i; break; }
                }
            }
        } catch (Throwable ignored) { }
        buildShell();
        loadCatalog(false);
    }

    @Override
    public void onConfigurationChanged(android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        // 清单里声明了 configChanges；转屏后必须自己重铺，否则旧的单列布局会一直留在屏幕上。
        buildShell();
        if (items == null || items.isEmpty()) loadCatalog(false);
        else render();
    }

    private int dp(int v) { return (int) (v * dpDensity + 0.5f); }

    private void immersive() {
        try {
            getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN);
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        } catch (Throwable ignored) { }
    }

    private void buildShell() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF0B0F13);
        setContentView(root);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(18), dp(12), dp(18), dp(8));
        root.addView(top, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(66)));

        TextView back = new TextView(this);
        back.setText("‹");
        back.setTextSize(28);
        back.setTextColor(0xFFFFFFFF);
        back.setGravity(Gravity.CENTER);
        back.setClickable(true);
        killTouchFocus(back);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        top.addView(back, new LinearLayout.LayoutParams(dp(44), dp(44)));

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(this);
        title.setText("主题商店");
        title.setTextSize(22);
        title.setTextColor(0xFFFFFFFF);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        titleCol.addView(title);
        TextView sub = new TextView(this);
        sub.setText("UI / 播放页 / 唱片 / 字体 / 启动图 / 图标 / 背景 / 云配色");
        sub.setTextSize(11);
        sub.setTextColor(0x66FFFFFF);
        titleCol.addView(sub);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = dp(8);
        top.addView(titleCol, tlp);

        TextView refresh = new TextView(this);
        refresh.setText("刷新目录");
        refresh.setTextSize(12);
        refresh.setTextColor(accent);
        refresh.setGravity(Gravity.CENTER);
        GradientDrawable rb = new GradientDrawable();
        rb.setColor(0x1AFFFFFF);
        rb.setCornerRadius(dp(9));
        rb.setStroke(dp(1), (accent & 0x00FFFFFF) | 0x66000000);
        refresh.setBackgroundDrawable(rb);
        refresh.setPadding(dp(14), dp(8), dp(14), dp(8));
        refresh.setClickable(true);
        killTouchFocus(refresh);
        refresh.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { loadCatalog(true); }
        });
        top.addView(refresh);

        HorizontalScrollView catScroll = new HorizontalScrollView(this);
        catScroll.setHorizontalScrollBarEnabled(false);
        catScroll.setPadding(dp(14), 0, dp(14), dp(6));
        catRow = new LinearLayout(this);
        catRow.setOrientation(LinearLayout.HORIZONTAL);
        catScroll.addView(catRow);
        root.addView(catScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(46)));
        for (int i = 0; i < CAT_NAMES.length; i++) {
            final int idx = i;
            TextView chip = new TextView(this);
            chip.setText(CAT_NAMES[i]);
            chip.setTextSize(12);
            chip.setGravity(Gravity.CENTER);
            chip.setClickable(true);
            chip.setPadding(dp(14), dp(7), dp(14), dp(7));
            chip.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { category = idx; paintCats(); render(); }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(34));
            lp.rightMargin = dp(8);
            catRow.addView(chip, lp);
        }
        buildBgBar(root);
        paintCats();

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(2), dp(16), dp(18));
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        status = new TextView(this);
        status.setText("正在读取在线目录…");
        status.setTextSize(12);
        status.setTextColor(0x66FFFFFF);
        status.setGravity(Gravity.CENTER);
        content.addView(status, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(120)));
        immersive();
    }

    /** v360：背景壁纸二级分类 + 搜索栏。 */
    private void buildBgBar(LinearLayout root) {
        bgBar = new LinearLayout(this);
        bgBar.setOrientation(LinearLayout.VERTICAL);
        bgBar.setPadding(dp(14), 0, dp(14), dp(7));
        bgBar.setVisibility(View.VISIBLE);

        LinearLayout searchRow = new LinearLayout(this);
        searchRow.setOrientation(LinearLayout.HORIZONTAL);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        EditText search = new EditText(this);
        bgSearch = search;
        search.setSingleLine(true);
        search.setHint("搜索背景名称 / 风格");
        search.setTextSize(12);
        search.setTextColor(0xFFFFFFFF);
        search.setHintTextColor(0x66FFFFFF);
        search.setPadding(dp(12), 0, dp(12), 0);
        GradientDrawable sb = new GradientDrawable();
        sb.setColor(0x12FFFFFF);
        sb.setCornerRadius(dp(9));
        sb.setStroke(dp(1), 0x26FFFFFF);
        search.setBackgroundDrawable(sb);
        if (bgQuery.length() > 0) search.setText(bgQuery);
        search.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean hasFocus) {
                if (hasFocus) {
                    try {
                        getWindow().setSoftInputMode(
                                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
                    } catch (Throwable ignored) { }
                }
            }
        });
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            public void onTextChanged(CharSequence s, int start, int before, int count) { }
            public void afterTextChanged(Editable s) {
                bgQuery = s == null ? "" : s.toString().trim();
                if (content != null) render();
            }
        });
        searchRow.addView(search, new LinearLayout.LayoutParams(0, dp(40), 1f));
        TextView clear = new TextView(this);
        clear.setText("×");
        clear.setTextSize(18);
        clear.setTextColor(0x99FFFFFF);
        clear.setGravity(Gravity.CENTER);
        clear.setClickable(true);
        clear.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (bgSearch != null) bgSearch.setText("");
            }
        });
        searchRow.addView(clear, new LinearLayout.LayoutParams(dp(34), dp(40)));
        bgBar.addView(searchRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(40)));

        bgSubScroll = new HorizontalScrollView(this);
        bgSubScroll.setHorizontalScrollBarEnabled(false);
        bgSubScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        bgSubScroll.setVisibility(View.GONE);
        bgSubRow = new LinearLayout(this);
        bgSubRow.setOrientation(LinearLayout.HORIZONTAL);
        bgSubScroll.addView(bgSubRow);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(38));
        slp.topMargin = dp(6);
        bgBar.addView(bgSubScroll, slp);
        buildBgSubChips();
        root.addView(bgBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void buildBgSubChips() {
        if (bgSubRow == null) return;
        bgSubRow.removeAllViews();
        for (int i = 0; i < BG_SUBS.length; i++) {
            final String sub = BG_SUBS[i];
            TextView chip = new TextView(this);
            chip.setText(sub);
            chip.setTextSize(11);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(12), dp(5), dp(12), dp(5));
            chip.setClickable(true);
            chip.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    bgSub = "全部".equals(sub) ? "" : sub;
                    paintBgSubChips();
                    render();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(30));
            lp.rightMargin = dp(7);
            bgSubRow.addView(chip, lp);
        }
        paintBgSubChips();
    }

    private void paintBgSubChips() {
        if (bgSubRow == null) return;
        for (int i = 0; i < bgSubRow.getChildCount(); i++) {
            TextView chip = (TextView) bgSubRow.getChildAt(i);
            boolean on = (BG_SUBS[i].equals("全部") && bgSub.length() == 0)
                    || BG_SUBS[i].equals(bgSub);
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(dp(8));
            if (on) {
                g.setColor((accent & 0x00FFFFFF) | 0x33000000);
                g.setStroke(dp(1), accent);
                chip.setTextColor(accent);
            } else {
                g.setColor(0x0FFFFFFF);
                g.setStroke(dp(1), 0x22FFFFFF);
                chip.setTextColor(0x99FFFFFF);
            }
            chip.setBackgroundDrawable(g);
        }
    }

    private void paintBgBar() {
        if (bgBar == null) return;
        boolean bg = SkinPackManager.T_BACKGROUND.equals(CAT_TYPES[category]);
        bgBar.setVisibility(View.VISIBLE);
        if (bgSubScroll != null) bgSubScroll.setVisibility(bg ? View.VISIBLE : View.GONE);
        if (bgSearch != null) {
            bgSearch.setHint(bg ? "搜索背景名称 / 风格 / 腊梅 / 冬雪"
                    : "搜索" + CAT_NAMES[category] + "名称 / 描述 / 作者");
        }
        if (!bg) {
            try { hideSoftInput(); } catch (Throwable ignored) { }
        }
    }

    private void hideSoftInput() {
        try {
            android.view.inputmethod.InputMethodManager im = (android.view.inputmethod.InputMethodManager)
                    getSystemService(INPUT_METHOD_SERVICE);
            if (im != null && bgSearch != null) im.hideSoftInputFromWindow(bgSearch.getWindowToken(), 0);
        } catch (Throwable ignored) { }
    }

    @Override
    protected void onDestroy() {
        try { thumbPool.shutdownNow(); } catch (Throwable ignored) { }
        super.onDestroy();
    }

    /** v329：商店内触摸控件也不显示焦点圆点。 */
    private void killTouchFocus(View v) {
        if (v == null) return;
        try {
            v.setFocusable(false);
            v.setFocusableInTouchMode(false);
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                android.view.View.class.getMethod("setDefaultFocusHighlightEnabled",
                        boolean.class).invoke(v, Boolean.FALSE);
            }
        } catch (Throwable ignored) { }
    }

    private void killTouchFocusTree(View v) {
        if (v == null) return;
        try {
            if (!(v instanceof android.widget.EditText)
                    && !(v instanceof android.widget.SeekBar)) {
                if (v.isFocused()) v.clearFocus();
                killTouchFocus(v);
            }
        } catch (Throwable ignored) { }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) killTouchFocusTree(g.getChildAt(i));
        }
    }

    private void purgeFocusDotsDelayed(final View root) {
        if (root == null) return;
        root.postDelayed(new Runnable() {
            public void run() {
                try { killTouchFocusTree(root); } catch (Throwable ignored) { }
            }
        }, 260);
    }

    private void paintCats() {
        if (catRow == null) return;
        for (int i = 0; i < catRow.getChildCount(); i++) {
            TextView chip = (TextView) catRow.getChildAt(i);
            boolean on = i == category;
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(dp(9));
            if (on) {
                g.setColor((accent & 0x00FFFFFF) | 0x33000000);
                g.setStroke(dp(1), accent);
                chip.setTextColor(accent);
            } else {
                g.setColor(0x0FFFFFFF);
                g.setStroke(dp(1), 0x22FFFFFF);
                chip.setTextColor(0x99FFFFFF);
            }
            chip.setBackgroundDrawable(g);
        }
        paintBgBar();
    }

    private void loadCatalog(final boolean manual) {
        status.setText(manual ? "正在刷新在线目录…" : "正在读取在线目录…");
        status.setVisibility(View.VISIBLE);
        new Thread(new Runnable() {
            public void run() {
                List<SkinPackManager.Item> list = manual
                        ? SkinPackManager.refresh(SkinMarketActivity.this)
                        : SkinPackManager.catalog(SkinMarketActivity.this);
                final List<SkinPackManager.Item> fl = list;
                runOnUiThread(new Runnable() {
                    public void run() {
                        items = fl;
                        status.setVisibility(View.GONE);
                        render();
                    }
                });
            }
        }).start();
    }

    private void render() {
        if (content == null || items == null) return;
        content.removeAllViews();
        String type = CAT_TYPES[category];
        boolean land = false;
        try {
            land = getResources().getConfiguration().orientation
                    == android.content.res.Configuration.ORIENTATION_LANDSCAPE
                    || getResources().getDisplayMetrics().widthPixels
                    > getResources().getDisplayMetrics().heightPixels;
        } catch (Throwable ignored) { }
        int shown = 0;
        LinearLayout row = null;
        for (int i = 0; i < items.size(); i++) {
            SkinPackManager.Item it = items.get(i);
            if (type.length() > 0 && !type.equals(it.type)) continue;
            // 50+ 张背景只在「背景壁纸」分栏出现；在「全部」里搜索关键词时也允许命中。
            if (type.length() == 0 && SkinPackManager.T_BACKGROUND.equals(it.type)
                    && bgQuery.length() == 0) continue;
            if (SkinPackManager.T_BACKGROUND.equals(type) && !matchBackground(it)) continue;
            if (!SkinPackManager.T_BACKGROUND.equals(type) && !matchQuery(it)) continue;
            View card = buildItem(it);
            if (land) {
                if (row == null || row.getChildCount() >= 2) {
                    row = new LinearLayout(this);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    content.addView(row, new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                }
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        0, dp(140), 1f);
                lp.bottomMargin = dp(10);
                if (row.getChildCount() == 0) lp.rightMargin = dp(8);
                row.addView(card, lp);
            } else {
                content.addView(card);
            }
            shown++;
        }
        // 横屏最后一行只有一张卡时补一个占位，避免单卡被拉成整行宽。
        if (land && row != null && row.getChildCount() == 1) {
            View spacer = new View(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(1), 1f);
            lp.leftMargin = dp(8);
            row.addView(spacer, lp);
        }
        if (shown == 0) {
            TextView empty = new TextView(this);
            empty.setText("没有匹配的资源，换个分类或关键词试试；在线条目可点右上角刷新目录");
            empty.setTextSize(13);
            empty.setTextColor(0x66FFFFFF);
            empty.setGravity(Gravity.CENTER);
            content.addView(empty, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(160)));
        }
        killTouchFocusTree(content);
        purgeFocusDotsDelayed(content);
    }

    private boolean isCurrent(SkinPackManager.Item it) {
        return SkinPackManager.isApplied(this, it);
    }

    private boolean matchBackground(SkinPackManager.Item it) {
        if (it == null) return false;
        if (bgSub.length() > 0 && !bgSub.equals(it.sub)) return false;
        return matchQuery(it);
    }

    private boolean matchQuery(SkinPackManager.Item it) {
        if (it == null) return false;
        if (bgQuery.length() == 0) return true;
        String q = bgQuery.toLowerCase(java.util.Locale.ROOT);
        String hay = (it.name + " " + it.desc + " " + it.sub + " " + it.type + " "
                + it.author).toLowerCase(java.util.Locale.ROOT);
        return hay.contains(q);
    }

    private View buildItem(final SkinPackManager.Item it) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(10), dp(10), dp(10), dp(10));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0x12FFFFFF);
        bg.setCornerRadius(dp(12));
        bg.setStroke(dp(1), 0x1FFFFFFF);
        card.setBackgroundDrawable(bg);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(140));
        clp.bottomMargin = dp(10);
        card.setLayoutParams(clp);

        boolean current = isCurrent(it);
        FrameLayout prevBox = new FrameLayout(this);
        GradientDrawable pb = new GradientDrawable();
        pb.setColor(0xFF151B22);
        pb.setCornerRadius(dp(9));
        prevBox.setBackgroundDrawable(pb);
        boolean bgCard = SkinPackManager.T_BACKGROUND.equals(it.type);
        card.addView(prevBox, new LinearLayout.LayoutParams(bgCard ? dp(76) : dp(190), dp(112)));
        final ImageView preview = new ImageView(this);
        preview.setScaleType(bgCard ? ImageView.ScaleType.CENTER_INSIDE : ImageView.ScaleType.CENTER_CROP);
        prevBox.addView(preview, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        preview.setContentDescription(it.name);
        preview.setTag(it.preview);
        preview.setClickable(true);
        preview.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                showPreview((ImageView) v);
            }
        });
        TextView zoomBadge = new TextView(this);
        zoomBadge.setText("⤢");
        zoomBadge.setTextSize(12);
        zoomBadge.setTextColor(0xFFFFFFFF);
        zoomBadge.setGravity(Gravity.CENTER);
        GradientDrawable zb = new GradientDrawable();
        zb.setColor(0xB3000000);
        zb.setCornerRadius(dp(11));
        zb.setStroke(dp(1), 0x55FFFFFF);
        zoomBadge.setBackgroundDrawable(zb);
        zoomBadge.setClickable(true);
        zoomBadge.setFocusable(false);
        zoomBadge.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showPreview(preview); }
        });
        FrameLayout.LayoutParams zlp = new FrameLayout.LayoutParams(dp(22), dp(22));
        zlp.gravity = Gravity.RIGHT | Gravity.BOTTOM;
        zlp.rightMargin = dp(7);
        zlp.bottomMargin = dp(7);
        prevBox.addView(zoomBadge, zlp);
        loadPreview(it, preview);

        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setPadding(dp(14), 0, dp(10), 0);
        card.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        TextView name = new TextView(this);
        name.setText(it.name);
        name.setTextSize(17);
        name.setTextColor(0xFFFFFFFF);
        name.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        info.addView(name);
        TextView desc = new TextView(this);
        desc.setText(it.desc + (it.author.length() > 0 ? "  ·  " + it.author : ""));
        desc.setTextSize(11);
        desc.setTextColor(0x99FFFFFF);
        desc.setMaxLines(2);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.topMargin = dp(5);
        info.addView(desc, dlp);
        TextView ver = new TextView(this);
        ver.setText(it.zip.length() > 0 ? "在线包" + (it.version.length() > 0 ? " · v" + it.version : "") : "内置");
        ver.setTextSize(10);
        ver.setTextColor(0x55FFFFFF);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vlp.topMargin = dp(6);
        info.addView(ver, vlp);
        if (current) {
            TextView using = new TextView(this);
            using.setText("● 正在使用");
            using.setTextSize(11);
            using.setTextColor(accent);
            using.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            ulp.topMargin = dp(6);
            info.addView(using, ulp);
        }

        if (SkinPackManager.T_COVER.equals(it.type) && (it.index == 0 || it.index == 4)) {
            LinearLayout actions = new LinearLayout(this);
            actions.setOrientation(LinearLayout.VERTICAL);
            actions.setGravity(Gravity.CENTER);
            final boolean spinning = new yumi.music.store.SkinStore(this).getCoverSpin();
            final TextView still = filmModeButton("静态", !spinning);
            final TextView run = filmModeButton("动态", spinning);
            still.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { applyCover(it, false, still, run); }
            });
            run.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { applyCover(it, true, still, run); }
            });
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(82), dp(36));
            actions.addView(still, blp);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(dp(82), dp(36));
            rlp.topMargin = dp(7);
            actions.addView(run, rlp);
            card.addView(actions, new LinearLayout.LayoutParams(dp(88), dp(84)));
            return card;
        }

        if (isFilmItem(it)) {
            LinearLayout actions = new LinearLayout(this);
            actions.setOrientation(LinearLayout.VERTICAL);
            actions.setGravity(Gravity.CENTER);
            final boolean isDynamic = isCurrentFilmDynamic(it);
            final TextView still = filmModeButton("静态", !isDynamic);
            final TextView run = filmModeButton("动态", isDynamic);
            still.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { applyFilm(it, false, still, run); }
            });
            run.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { applyFilm(it, true, still, run); }
            });
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(82), dp(36));
            actions.addView(still, blp);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(dp(82), dp(36));
            rlp.topMargin = dp(7);
            actions.addView(run, rlp);
            card.addView(actions, new LinearLayout.LayoutParams(dp(88), dp(84)));
            return card;
        }

        boolean def = SkinPackManager.isDefault(it);
        boolean cloud = SkinPackManager.isCloud(it);
        boolean downloaded = SkinPackManager.isDownloaded(this, it);
        final String idle;
        if (current) idle = "正在使用";
        else if (cloud && !downloaded) idle = "下载";
        else if (it.zip.length() > 0 && !SkinPackManager.hasPack(this, it)) idle = "下载";
        else idle = "应用";
        final TextView action = new TextView(this);
        action.setText(idle);
        action.setTextSize(13);
        action.setTextColor(current ? accent : 0xFFFFFFFF);
        action.setGravity(Gravity.CENTER);
        action.setSingleLine(true);
        action.setMinHeight(dp(44));
        GradientDrawable ab = new GradientDrawable();
        ab.setCornerRadius(dp(9));
        if (current) {
            ab.setColor(0x16FFFFFF);
            ab.setStroke(dp(1), (accent & 0x00FFFFFF) | 0x88000000);
        } else {
            ab.setColor(accent);
        }
        action.setBackgroundDrawable(ab);
        action.setPadding(dp(2), 0, dp(2), 0);
        action.setClickable(!current);
        action.setEnabled(!current);
        action.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                action.setText("处理中…");
                action.setEnabled(false);
                boolean hasZip = it.zip.length() > 0;
                boolean needsDownload = hasZip && (SkinPackManager.isCloud(it)
                        ? !SkinPackManager.isDownloaded(SkinMarketActivity.this, it)
                        : !SkinPackManager.hasPack(SkinMarketActivity.this, it));
                if (needsDownload) {
                    if (it.zip.length() == 0) {
                        action.setEnabled(true);
                        action.setText("重试");
                        toast("云端资源缺少下载地址，请先刷新目录");
                        return;
                    }
                    SkinPackManager.downloadAndApply(SkinMarketActivity.this, it,
                            new SkinPackManager.Callback() {
                                public void onDone(String message) {
                                    toast(message);
                                    render();
                                }
                                public void onError(String message) {
                                    action.setEnabled(true);
                                    action.setText("重试");
                                    toast(message);
                                }
                            });
                } else {
                    boolean ok = SkinPackManager.apply(SkinMarketActivity.this, it);
                    action.setEnabled(true);
                    action.setText(idle);
                    String where = SkinPackManager.T_COVER.equals(it.type)
                            ? "，返回播放页生效"
                            : (SkinPackManager.T_APP_ICON.equals(it.type)
                            ? "，返回桌面生效"
                            : (SkinPackManager.T_BACKGROUND.equals(it.type)
                            ? "，返回主界面生效" : "，返回主界面生效"));
                    toast(ok ? "已应用「" + it.name + "」" + where : "应用失败");
                    if (ok) render();
                }
            }
        });
        // v365：固定右侧按钮槽，避免按钮被长文字挤偏；点击区域与视觉位置一起固定。
        FrameLayout actionSlot = new FrameLayout(this);
        card.addView(actionSlot, new LinearLayout.LayoutParams(dp(92), ViewGroup.LayoutParams.MATCH_PARENT));
        FrameLayout.LayoutParams afp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44), Gravity.CENTER);
        actionSlot.addView(action, afp);
        return card;
    }

    private void applyCover(final SkinPackManager.Item it, final boolean spin,
                            final TextView still, final TextView run) {
        if (SkinPackManager.isCloud(it) && !SkinPackManager.isDownloaded(this, it)) {
            SkinPackManager.downloadAndApply(this, it, new SkinPackManager.Callback() {
                public void onDone(String message) {
                    applyCover(it, spin, still, run);
                }
                public void onError(String message) { toast(message); }
            });
            return;
        }
        boolean ok = SkinPackManager.apply(this, it);
        new yumi.music.store.SkinStore(this).setCoverSpin(spin);
        still.setTextColor(spin ? accent : 0xFFFFFFFF);
        run.setTextColor(spin ? 0xFFFFFFFF : accent);
        GradientDrawable sg = new GradientDrawable();
        sg.setCornerRadius(dp(8));
        sg.setColor(spin ? 0x18FFFFFF : accent);
        sg.setStroke(dp(1), spin ? 0x33FFFFFF : accent);
        still.setBackgroundDrawable(sg);
        GradientDrawable rg = new GradientDrawable();
        rg.setCornerRadius(dp(8));
        rg.setColor(spin ? accent : 0x18FFFFFF);
        rg.setStroke(dp(1), spin ? accent : 0x33FFFFFF);
        run.setBackgroundDrawable(rg);
        toast(ok ? (spin ? "已切换动态唱片，返回播放页生效" : "已切换静态唱片，返回播放页生效")
                : "应用失败");
        if (ok) render();
    }

    private boolean isFilmItem(SkinPackManager.Item it) {
        return it != null && SkinPackManager.T_PLAY.equals(it.type) && it.index == 7;
    }

    private boolean isCurrentFilmDynamic(SkinPackManager.Item it) {
        try {
            yumi.music.store.SkinStore ss = new yumi.music.store.SkinStore(this);
            if (ss.getPlayStyle() != it.index) return false;
            String cfg = ss.getPlayConfig();
            if (cfg != null && cfg.length() > 0) {
                return "dynamic".equals(new org.json.JSONObject(cfg).optString("film", "static"));
            }
        } catch (Throwable ignored) { }
        return false;
    }

    private TextView filmModeButton(String label, boolean selected) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(12);
        t.setTextColor(selected ? 0xFFFFFFFF : accent);
        t.setGravity(Gravity.CENTER);
        t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(8));
        if (selected) {
            g.setColor(accent);
        } else {
            g.setColor(0x16FFFFFF);
            g.setStroke(dp(1), (accent & 0x00FFFFFF) | 0x66000000);
        }
        t.setBackgroundDrawable(g);
        t.setClickable(true);
        killTouchFocus(t);
        return t;
    }

    private void applyFilm(final SkinPackManager.Item it, final boolean dynamic,
                           final TextView still, final TextView run) {
        if (SkinPackManager.isCloud(it) && !SkinPackManager.isDownloaded(this, it)) {
            SkinPackManager.downloadAndApply(this, it, new SkinPackManager.Callback() {
                public void onDone(String message) {
                    applyFilm(it, dynamic, still, run);
                }
                public void onError(String message) { toast(message); }
            });
            return;
        }
        String cfg = "{\"film\":\"" + (dynamic ? "dynamic" : "static") + "\"}";
        boolean ok = SkinPackManager.applyPlayVariant(this, it, cfg);
        if (!ok) {
            toast("应用失败");
            return;
        }
        // 立即更新两个按钮的选中态，不用整页重建
        int white = 0xFFFFFFFF;
        int accentColor = accent;
        GradientDrawable sg = new GradientDrawable();
        sg.setCornerRadius(dp(8));
        if (!dynamic) { sg.setColor(accentColor); still.setTextColor(white); }
        else {
            sg.setColor(0x16FFFFFF);
            sg.setStroke(dp(1), (accentColor & 0x00FFFFFF) | 0x66000000);
            still.setTextColor(accentColor);
        }
        still.setBackgroundDrawable(sg);
        GradientDrawable rg = new GradientDrawable();
        rg.setCornerRadius(dp(8));
        if (dynamic) { rg.setColor(accentColor); run.setTextColor(white); }
        else {
            rg.setColor(0x16FFFFFF);
            rg.setStroke(dp(1), (accentColor & 0x00FFFFFF) | 0x66000000);
            run.setTextColor(accentColor);
        }
        run.setBackgroundDrawable(rg);
        toast("已应用「胶片样式 · " + (dynamic ? "动态" : "静态") + "」，返回播放页生效");
        render();
    }

    private void loadPreview(SkinPackManager.Item it, final ImageView iv) {
        if (it.preview == null || it.preview.length() == 0) {
            iv.setImageResource(R.drawable.play_style_three);
            return;
        }
        if (it.preview.startsWith("wallpapers/")) {
            final String path = it.preview;
            iv.setTag(path);
            Bitmap cached = bgThumbCache.get(path);
            if (cached != null && !cached.isRecycled()) {
                iv.setImageBitmap(cached);
                return;
            }
            iv.setImageDrawable(null);
            thumbPool.execute(new Runnable() {
                public void run() {
                    Bitmap bmp = null;
                    java.io.InputStream in = null;
                    try {
                        android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
                        o.inSampleSize = 2;
                        in = getAssets().open(path);
                        bmp = BitmapFactory.decodeStream(in, null, o);
                    } catch (Throwable ignored) { }
                    finally {
                        try { if (in != null) in.close(); } catch (Throwable ignored) { }
                    }
                    final Bitmap fb = bmp;
                    if (fb != null) bgThumbCache.put(path, fb);
                    runOnUiThread(new Runnable() {
                        public void run() {
                            if (fb != null && path.equals(iv.getTag())) iv.setImageBitmap(fb);
                        }
                    });
                }
            });
            return;
        }
        if (it.preview.startsWith("http")) {
            final String url = it.preview;
            iv.setTag(url);
            new Thread(new Runnable() {
                public void run() {
                    Bitmap bmp = null;
                    HttpURLConnection conn = null;
                    InputStream in = null;
                    try {
                        conn = (HttpURLConnection) new URL(url).openConnection();
                        conn.setConnectTimeout(8000);
                        conn.setReadTimeout(10000);
                        in = conn.getInputStream();
                        bmp = BitmapFactory.decodeStream(in);
                    } catch (Throwable ignored) { }
                    finally {
                        try { if (in != null) in.close(); } catch (Throwable ignored) { }
                        try { if (conn != null) conn.disconnect(); } catch (Throwable ignored) { }
                    }
                    final Bitmap fb = bmp;
                    runOnUiThread(new Runnable() {
                        public void run() {
                            if (fb != null && url.equals(iv.getTag())) iv.setImageBitmap(fb);
                        }
                    });
                }
            }).start();
            return;
        }
        int id = getResources().getIdentifier(it.preview, "drawable", getPackageName());
        if (id != 0) iv.setImageResource(id);
        else iv.setImageResource(R.drawable.play_style_three);
    }

    /** v362：统一走全屏原生预览，背景壁纸按原图加载，支持双指缩放 / 双击放大。 */
    private void showPreview(final ImageView source) {
        String title = source == null || source.getContentDescription() == null
                ? "样式预览" : source.getContentDescription().toString();
        String src = source == null || source.getTag() == null
                ? null : source.getTag().toString();
        PreviewViewer.showSource(this, src, title, source);
    }

    /** 支持双指缩放/双击放大的全屏图片。 */
    private static class ZoomImageView extends ImageView {
        private final Matrix matrix = new Matrix();
        private final ScaleGestureDetector scaleDetector;
        private final GestureDetector tapDetector;
        private float scale = 1f;
        private float lastX, lastY;
        private boolean dragging;

        ZoomImageView(Context c) {
            super(c);
            setScaleType(ScaleType.MATRIX);
            setClickable(true);
            scaleDetector = new ScaleGestureDetector(c,
                    new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                        @Override
                        public boolean onScale(ScaleGestureDetector detector) {
                            float f = detector.getScaleFactor();
                            float target = scale * f;
                            if (target < 1f) f = 1f / scale;
                            if (target > 4f) f = 4f / scale;
                            matrix.postScale(f, f, detector.getFocusX(), detector.getFocusY());
                            scale *= f;
                            setImageMatrix(matrix);
                            return true;
                        }
                    });
            tapDetector = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
                @Override
                public boolean onDoubleTap(MotionEvent e) {
                    float target = scale < 1.5f ? 2.5f : 1f;
                    float f = target / scale;
                    matrix.postScale(f, f, e.getX(), e.getY());
                    scale = target;
                    setImageMatrix(matrix);
                    return true;
                }
            });
        }

        @Override
        public void setImageDrawable(Drawable d) {
            super.setImageDrawable(d);
            reset();
        }

        @Override
        public void setImageBitmap(Bitmap bm) {
            super.setImageBitmap(bm);
            reset();
        }

        private void reset() {
            matrix.reset();
            setImageMatrix(matrix);
            scale = 1f;
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            scaleDetector.onTouchEvent(e);
            tapDetector.onTouchEvent(e);
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    lastX = e.getX();
                    lastY = e.getY();
                    dragging = true;
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (!scaleDetector.isInProgress() && dragging) {
                        float dx = e.getX() - lastX;
                        float dy = e.getY() - lastY;
                        if (scale > 1f) matrix.postTranslate(dx, dy);
                        setImageMatrix(matrix);
                        lastX = e.getX();
                        lastY = e.getY();
                    }
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    dragging = false;
                    break;
            }
            return true;
        }
    }

    private void toast(String s) {
        android.widget.Toast.makeText(this, s, android.widget.Toast.LENGTH_SHORT).show();
    }
}
