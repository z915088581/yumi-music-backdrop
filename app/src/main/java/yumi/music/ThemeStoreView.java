package yumi.music;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import yumi.music.store.SkinPackManager;

/**
 * v361：设置页第一栏内嵌主题商店。
 * 不新开 Activity，横屏手机上点进设置不会被强制竖屏；分类、搜索、刷新、下载/应用都在这里完成。
 */
public class ThemeStoreView extends LinearLayout {

    public interface Listener {
        void onApplied(String type);
    }

    private static final String[] CAT_NAMES = {
            "全部", "套装", "UI风格", "播放页", "唱片样式", "小房子", "YUMI字体", "全局字体",
            "启动图", "软件图标", "背景壁纸", "毛玻璃", "配色"
    };
    private static final String[] CAT_TYPES = {
            "", SkinPackManager.T_SUITE, SkinPackManager.T_UI, SkinPackManager.T_PLAY,
            SkinPackManager.T_COVER, SkinPackManager.T_HOME, SkinPackManager.T_BRAND_FONT,
            SkinPackManager.T_GLOBAL_FONT, SkinPackManager.T_SPLASH, SkinPackManager.T_APP_ICON,
            SkinPackManager.T_BACKGROUND, SkinPackManager.T_GLASS, SkinPackManager.T_COLOR
    };
    private static final String[] BG_SUBS = {
            "全部", "暗色", "渐变", "极简", "自然", "几何", "城市", "腊梅", "冬雪"
    };

    private final Context ctx;
    private final Listener listener;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService previewPool = Executors.newFixedThreadPool(3);
    private final LinkedHashMap<String, Bitmap> thumbCache =
            new LinkedHashMap<String, Bitmap>(16, 0.75f, true);
    private final String[] queries = new String[CAT_TYPES.length];
    private List<SkinPackManager.Item> items = new ArrayList<SkinPackManager.Item>();
    private int category = 0;
    private int shownLimit = 12;
    private String subFilter = "";
    private boolean loading;
    private boolean loaded;
    private boolean refreshPending;
    private int accent = 0xFF2FC6C6;
    private int density;

    private LinearLayout headRow;
    private LinearLayout searchRow;
    private HorizontalScrollView catScroll;
    private LinearLayout catRow;
    private HorizontalScrollView subScroll;
    private LinearLayout subRow;
    private LinearLayout content;
    private String lastCatalogSignature = "";
    private TextView searchBox;
    private TextView clearSearch;
    private TextView countView;
    private TextView refreshBtn;

    public ThemeStoreView(Context c, Listener l) {
        super(c);
        this.ctx = c;
        this.listener = l;
        this.density = (int) getResources().getDisplayMetrics().density;
        try { accent = new yumi.music.store.SkinStore(c).getAccent(); } catch (Throwable ignored) { }
        setOrientation(VERTICAL);
        build();
        // 首次 render 可能发生在 View 还没有宽度时，会按全屏宽度误判列数；
        // 布局完成后再按真实可用宽度重排一次（车机/平板左栏占位不同）。
        post(new Runnable() {
            public void run() {
                if (getWidth() > 0) render();
            }
        });
    }

    /** v384：大播放页风格面板内嵌主题商店时，只保留资源卡，不显示商店搜索/全部分类。 */
    public void setCompactMode(boolean compact) {
        int v = compact ? View.GONE : View.VISIBLE;
        if (headRow != null) headRow.setVisibility(v);
        if (searchRow != null) searchRow.setVisibility(v);
        if (catScroll != null) catScroll.setVisibility(v);
        if (compact && subScroll != null) subScroll.setVisibility(View.GONE);
        if (content != null) {
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) content.getLayoutParams();
            if (lp != null) {
                lp.topMargin = compact ? 0 : dp(6);
                content.setLayoutParams(lp);
            }
        }
    }

    /** v384：由大播放页的 UI / 播放器风格 / 唱片三个 Tab 切换商店分类。 */
    public void setStoreCategory(int category) {
        if (category < 0 || category >= CAT_TYPES.length) return;
        this.category = category;
        subFilter = "";
        shownLimit = 12;
        paintCats();
        paintSubChips();
        updateSearchBox();
        render();
    }

    /** v384：弹窗打开期间定时拉一次在线目录；内容没变化时不重绘，避免把用户滚动位置顶回顶部。 */
    public void refreshCatalogLive() {
        if (loading) {
            refreshPending = true;
            return;
        }
        load(true, true);
    }

    private int dp(int v) { return (int) (v * density + 0.5f); }

    /** v399：主题商店在 MAC / iPhone / 皓月白等浅色面板上也要能看清分类和资源文字。 */
    private boolean lightStore() {
        try {
            if (MacTheme.isMac(ctx) || IphoneTheme.isIphone(ctx)) return true;
            return new yumi.music.store.SkinStore(ctx).getSkinId() == 4;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private int storeTextPrimary() { return lightStore() ? 0xFF1D1D1F : 0xFFFFFFFF; }
    private int storeTextSecondary() { return lightStore() ? 0xFF6E6E73 : 0x99FFFFFF; }
    private int storeTextMuted() { return lightStore() ? 0xFF8E8E93 : 0x66FFFFFF; }
    private int storeChipOffBg() { return lightStore() ? 0x0D000000 : 0x0FFFFFFF; }
    private int storeChipOffStroke() { return lightStore() ? 0x1F000000 : 0x22FFFFFF; }
    private int storeCardBg() { return lightStore() ? 0xF7FFFFFF : 0x12FFFFFF; }
    private int storeCardStroke() { return lightStore() ? 0x1A000000 : 0x1FFFFFFF; }
    private int storeFieldBg() { return lightStore() ? 0x14000000 : 0x12FFFFFF; }
    private int storeFieldStroke() { return lightStore() ? 0x26000000 : 0x26FFFFFF; }

    /** 浅色面板：把所有仍是白色的文字统一转深；iPhone 套装不走 MacTheme.isMac 分支。 */
    private void refreshStoreText() {
        if (!lightStore()) return;
        MacTheme.paintLightTreeForce(this);
    }

    private TextView label(String s, float size, int color) {
        TextView t = new TextView(ctx);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        return t;
    }

    private GradientDrawable round(int color, int radius, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        if (stroke != 0) g.setStroke(dp(1), stroke);
        return g;
    }

    private void build() {
        // 目录状态 + 刷新
        LinearLayout head = new LinearLayout(ctx);
        head.setOrientation(HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        countView = label("正在读取在线目录…", 11, storeTextMuted());
        head.addView(countView, new LinearLayout.LayoutParams(0, dp(28), 1f));
        refreshBtn = label("刷新目录", 12, accent);
        refreshBtn.setGravity(Gravity.CENTER);
        refreshBtn.setPadding(dp(12), 0, dp(12), 0);
        refreshBtn.setBackgroundDrawable(round(storeFieldBg(), 9,
                (accent & 0x00FFFFFF) | 0x66000000));
        refreshBtn.setClickable(true);
        refreshBtn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { load(true); }
        });
        head.addView(refreshBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(32)));
        headRow = head;
        addView(head, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(34)));

        // 搜索：设置页根布局禁止子控件抢焦点，所以不用 EditText，点开独立弹窗输入。
        LinearLayout searchRow = new LinearLayout(ctx);
        searchRow.setOrientation(HORIZONTAL);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        searchBox = label("搜索全部资源", 12, storeTextSecondary());
        searchBox.setSingleLine(true);
        searchBox.setPadding(dp(12), 0, dp(12), 0);
        searchBox.setBackgroundDrawable(round(storeFieldBg(), 9, storeFieldStroke()));
        searchBox.setClickable(true);
        searchBox.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { openSearchDialog(); }
        });
        searchRow.addView(searchBox, new LinearLayout.LayoutParams(0, dp(40), 1f));
        clearSearch = label("×", 18, storeTextSecondary());
        clearSearch.setGravity(Gravity.CENTER);
        clearSearch.setClickable(true);
        clearSearch.setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                queries[category] = "";
                shownLimit = 12;
                updateSearchBox();
                render();
            }
        });
        searchRow.addView(clearSearch, new LinearLayout.LayoutParams(dp(36), dp(40)));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(40));
        slp.topMargin = dp(8);
        this.searchRow = searchRow;
        addView(searchRow, slp);

        // 一级分类
        catScroll = new HorizontalScrollView(ctx);
        catScroll.setHorizontalScrollBarEnabled(false);
        catScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        catScroll.setFocusable(false);
        catRow = new LinearLayout(ctx);
        catRow.setOrientation(HORIZONTAL);
        catScroll.addView(catRow);
        for (int i = 0; i < CAT_NAMES.length; i++) {
            final int idx = i;
            TextView chip = label(CAT_NAMES[i], 12, storeTextSecondary());
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(14), dp(7), dp(14), dp(7));
            chip.setClickable(true);
            chip.setOnClickListener(new OnClickListener() {
                public void onClick(View v) {
                    category = idx;
                    shownLimit = 12;
                    subFilter = "";
                    paintCats();
                    paintSubChips();
                    updateSearchBox();
                    render();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(34));
            lp.rightMargin = dp(8);
            catRow.addView(chip, lp);
        }
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(42));
        clp.topMargin = dp(8);
        addView(catScroll, clp);

        // 背景二级分类（仅在背景壁纸分类显示）
        subScroll = new HorizontalScrollView(ctx);
        subScroll.setHorizontalScrollBarEnabled(false);
        subScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        subScroll.setFocusable(false);
        subRow = new LinearLayout(ctx);
        subRow.setOrientation(HORIZONTAL);
        subScroll.addView(subRow);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(34));
        subLp.topMargin = dp(6);
        addView(subScroll, subLp);
        for (int i = 0; i < BG_SUBS.length; i++) {
            final String sub = BG_SUBS[i];
            TextView chip = label(sub, 11, storeTextSecondary());
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(12), dp(5), dp(12), dp(5));
            chip.setClickable(true);
            chip.setOnClickListener(new OnClickListener() {
                public void onClick(View v) {
                    subFilter = "全部".equals(sub) ? "" : sub;
                    shownLimit = 12;
                    paintSubChips();
                    render();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(30));
            lp.rightMargin = dp(7);
            subRow.addView(chip, lp);
        }

        content = new LinearLayout(ctx);
        content.setOrientation(VERTICAL);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cp.topMargin = dp(6);
        addView(content, cp);

        paintCats();
        paintSubChips();
        updateSearchBox();
        MacTheme.paintLightTree(ctx, this);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!loaded) {
            loaded = true;
            load(false);
        }
    }

    private void load(final boolean force) {
        load(force, false);
    }

    private void load(final boolean force, final boolean skipSame) {
        if (loading) return;
        loading = true;
        if (countView != null) countView.setText(force ? "正在刷新在线目录…" : "正在读取在线目录…");
        new Thread(new Runnable() {
            public void run() {
                final List<SkinPackManager.Item> list = force
                        ? SkinPackManager.refresh(ctx) : SkinPackManager.catalog(ctx);
                final String signature = signature(list);
                ui.post(new Runnable() {
                    public void run() {
                        loading = false;
                        boolean same = skipSame && signature.equals(lastCatalogSignature);
                        lastCatalogSignature = signature;
                        if (!same) {
                            items = list == null ? new ArrayList<SkinPackManager.Item>() : list;
                            render();
                        }
                        if (refreshPending) {
                            refreshPending = false;
                            load(true, true);
                        }
                    }
                });
            }
        }).start();
    }

    private String signature(List<SkinPackManager.Item> list) {
        if (list == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            SkinPackManager.Item it = list.get(i);
            if (it == null) continue;
            sb.append(it.id).append('|').append(it.type).append('|').append(it.name)
                    .append('|').append(it.desc).append('|').append(it.index)
                    .append('|').append(it.zip).append('|').append(it.preview == null ? "" : it.preview)
                    .append('\n');
        }
        return sb.toString();
    }

    private void updateSearchBox() {
        String q = queries[category] == null ? "" : queries[category];
        if (searchBox != null) {
            searchBox.setText(q.length() > 0 ? "搜索：“" + q + "”" : "搜索" + CAT_NAMES[category] + "资源");
            searchBox.setTextColor(q.length() > 0 ? accent : storeTextSecondary());
            searchBox.setBackgroundDrawable(round(storeFieldBg(), 9, storeFieldStroke()));
        }
        if (clearSearch != null) {
            clearSearch.setVisibility(q.length() > 0 ? View.VISIBLE : View.GONE);
            clearSearch.setTextColor(storeTextSecondary());
        }
        refreshStoreText();
    }

    private void paintCats() {
        if (catRow == null) return;
        for (int i = 0; i < catRow.getChildCount(); i++) {
            TextView chip = (TextView) catRow.getChildAt(i);
            boolean on = i == category;
            chip.setBackgroundDrawable(on
                    ? round((accent & 0x00FFFFFF) | 0x33000000, 9, accent)
                    : round(storeChipOffBg(), 9, storeChipOffStroke()));
            chip.setTextColor(on ? accent : storeTextSecondary());
        }
        if (subScroll != null) subScroll.setVisibility(
                SkinPackManager.T_BACKGROUND.equals(CAT_TYPES[category]) ? View.VISIBLE : View.GONE);
        refreshStoreText();
    }

    private void paintSubChips() {
        if (subRow == null) return;
        for (int i = 0; i < subRow.getChildCount(); i++) {
            TextView chip = (TextView) subRow.getChildAt(i);
            boolean on = (BG_SUBS[i].equals("全部") && subFilter.length() == 0)
                    || BG_SUBS[i].equals(subFilter);
            chip.setBackgroundDrawable(on
                    ? round((accent & 0x00FFFFFF) | 0x33000000, 8, accent)
                    : round(storeChipOffBg(), 8, storeChipOffStroke()));
            chip.setTextColor(on ? accent : storeTextSecondary());
        }
        refreshStoreText();
    }

    private boolean wide() {
        return columns() > 1;
    }

    /** v387：栏目二级内容区按可用宽度自适应列数，车机 2~4 列、手机 1 列。 */
    private int columns() {
        int availPx;
        try {
            availPx = getWidth();
            if (availPx <= 0) {
                // 设置面板左侧还有约 210dp 导航 + 36dp 内容内边距；先扣掉再估算列数，
                // 否则首次进入会把平板/手机判成比实际更宽，卡片被压扁。
                availPx = getResources().getDisplayMetrics().widthPixels - dp(246);
            }
        } catch (Throwable t) {
            availPx = 720;
        }
        int availDp = (int) (availPx / Math.max(1f, getResources().getDisplayMetrics().density));
        int cols = availDp / 300;
        if (cols < 1) cols = 1;
        if (cols > 4) cols = 4;
        return cols;
    }

    /** MAC 整套的组成项；套装栏目只显示 suite_mac 一张卡。 */
    private boolean isMacPart(SkinPackManager.Item it) {
        if (it == null || it.id == null) return false;
        String id = it.id;
        return "ui_13".equals(id) || "play_8".equals(id) || "cover_9".equals(id)
                || "home_6".equals(id) || "font_12".equals(id) || "splash_7".equals(id)
                || "color_8".equals(id);
    }

    /** iPhone 整套的组成项；和 MAC 一样只在「套装」露出 suite_iphone。 */
    private boolean isIphonePart(SkinPackManager.Item it) {
        if (it == null || it.id == null) return false;
        String id = it.id;
        return "ui_14".equals(id) || "play_9".equals(id) || "cover_10".equals(id)
                || "home_7".equals(id) || "font_13".equals(id) || "splash_8".equals(id)
                || "color_9".equals(id);
    }

    private boolean match(SkinPackManager.Item it) {
        if (it == null) return false;
        String q = queries[category] == null ? "" : queries[category];
        if (SkinPackManager.T_BACKGROUND.equals(it.type)
                && subFilter.length() > 0 && !subFilter.equals(it.sub)) return false;
        if (q.length() == 0) return true;
        String hay = (it.name + " " + it.desc + " " + it.sub + " " + it.type + " " + it.author)
                .toLowerCase(java.util.Locale.ROOT);
        return hay.contains(q.toLowerCase(java.util.Locale.ROOT));
    }

    private void render() {
        if (content == null) return;
        content.removeAllViews();
        String type = CAT_TYPES[category];
        List<SkinPackManager.Item> matched = new ArrayList<SkinPackManager.Item>();
        for (int i = 0; i < items.size(); i++) {
            SkinPackManager.Item it = items.get(i);
            if (type.length() > 0 && !type.equals(it.type)) continue;
            // v393/v395：整套只出现在「套装」；MAC/iPhone 拆散的单项不再散落在各分类里。
            if ((isMacPart(it) || isIphonePart(it)) && !SkinPackManager.T_SUITE.equals(type)) continue;
            // 「全部」默认不铺 50 张壁纸缩略图；搜索时仍然可以搜到。
            if (type.length() == 0 && SkinPackManager.T_BACKGROUND.equals(it.type)
                    && (queries[category] == null || queries[category].length() == 0)) continue;
            if (!match(it)) continue;
            matched.add(it);
        }
        if (countView != null) {
            countView.setText("接口目录 · " + items.size() + " 项 · 当前 " + matched.size() + " 项");
        }
        content.addView(sectionHeader(matched.size()));
        if (matched.isEmpty()) {
            TextView empty = label(loading ? "正在同步主题商店…" : "没有匹配的资源，换个关键词或分类试试",
                    12, storeTextMuted());
            empty.setGravity(Gravity.CENTER);
            content.addView(empty, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(100)));
            return;
        }
        int show = Math.min(shownLimit, matched.size());
        int cols = columns();
        LinearLayout row = null;
        for (int i = 0; i < show; i++) {
            LinearLayout card = buildItem(matched.get(i));
            if (cols > 1) {
                if (row == null || row.getChildCount() >= cols) {
                    row = new LinearLayout(ctx);
                    row.setOrientation(HORIZONTAL);
                    row.setGravity(Gravity.TOP);
                    content.addView(row, new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                }
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(150), 1f);
                lp.bottomMargin = dp(9);
                if (row.getChildCount() > 0) lp.leftMargin = dp(8);
                row.addView(card, lp);
            } else {
                content.addView(card, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(144)));
                ((LinearLayout.LayoutParams) card.getLayoutParams()).bottomMargin = dp(9);
            }
        }
        // v387：最后一行不足列数时补等宽占位，避免卡片被拉到整行宽度。
        if (cols > 1 && row != null) {
            while (row.getChildCount() < cols) {
                View spacer = new View(ctx);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(1), 1f);
                if (row.getChildCount() > 0) lp.leftMargin = dp(8);
                row.addView(spacer, lp);
            }
        }
        if (matched.size() > show) {
            TextView more = label("查看更多 · 还剩 " + (matched.size() - show) + " 项", 13, accent);
            more.setGravity(Gravity.CENTER);
            more.setBackgroundDrawable(round(storeFieldBg(), 10, (accent & 0x00FFFFFF) | 0x55000000));
            more.setClickable(true);
            more.setOnClickListener(new OnClickListener() {
                public void onClick(View v) {
                    shownLimit += 12;
                    render();
                }
            });
            LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(42));
            mlp.topMargin = dp(4);
            content.addView(more, mlp);
        }
        MacTheme.paintLightTree(ctx, this);
        refreshStoreText();
    }

    /** v387：二级内容区标题条，让分类切换后的内容与一级栏目有明确层级。 */
    private View sectionHeader(int count) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(9), 0, dp(7));
        TextView title = label(CAT_NAMES[category], 15, storeTextPrimary());
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        row.addView(title, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        String sub = subFilter != null && subFilter.length() > 0
                ? subFilter + " · " + count + " 项" : "二级内容 · " + count + " 项";
        TextView meta = label(sub, 10, storeTextMuted());
        meta.setGravity(Gravity.RIGHT);
        row.addView(meta);
        return row;
    }

    private LinearLayout buildItem(final SkinPackManager.Item it) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(8), dp(8), dp(8), dp(8));
        card.setBackgroundDrawable(round(storeCardBg(), 12, storeCardStroke()));

        boolean bg = SkinPackManager.T_BACKGROUND.equals(it.type);
        FrameLayout box = new FrameLayout(ctx);
        box.setBackgroundDrawable(round(0xFF151B22, 9, 0));
        int pw = bg ? dp(64) : dp(86);
        int ph = bg ? dp(104) : dp(86);
        card.addView(box, new LinearLayout.LayoutParams(pw, ph));
        final ImageView iv = new ImageView(ctx);
        iv.setScaleType(bg ? ImageView.ScaleType.CENTER_CROP : ImageView.ScaleType.FIT_CENTER);
        box.addView(iv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        iv.setContentDescription(it.name);
        iv.setClickable(true);
        iv.setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                PreviewViewer.showSource(ctx, fullPreviewSource(it), it.name, iv);
            }
        });
        loadPreview(it, iv);

        // v362：每张预览图都能点开全屏，右下角给一个明确的放大标记。
        TextView zoomBadge = label("⤢", 12, 0xFFFFFFFF);
        zoomBadge.setGravity(Gravity.CENTER);
        GradientDrawable zb = new GradientDrawable();
        zb.setColor(0xB3000000);
        zb.setCornerRadius(dp(10));
        zb.setStroke(dp(1), 0x55FFFFFF);
        zoomBadge.setBackgroundDrawable(zb);
        zoomBadge.setClickable(true);
        zoomBadge.setFocusable(false);
        zoomBadge.setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                PreviewViewer.showSource(ctx, fullPreviewSource(it), it.name, iv);
            }
        });
        FrameLayout.LayoutParams zlp = new FrameLayout.LayoutParams(dp(22), dp(22));
        zlp.gravity = Gravity.RIGHT | Gravity.BOTTOM;
        zlp.rightMargin = dp(6);
        zlp.bottomMargin = dp(6);
        box.addView(zoomBadge, zlp);

        LinearLayout info = new LinearLayout(ctx);
        info.setOrientation(VERTICAL);
        info.setPadding(dp(11), 0, dp(7), 0);
        card.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        TextView name = label(it.name, bg ? 15 : 16, storeTextPrimary());
        name.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        name.setMaxLines(1);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        info.addView(name);
        TextView desc = label(it.desc + (it.author != null && it.author.length() > 0 ? " · " + it.author : ""),
                10, storeTextSecondary());
        desc.setMaxLines(2);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.topMargin = dp(3);
        info.addView(desc, dlp);

        boolean current = SkinPackManager.isApplied(ctx, it);
        boolean def = SkinPackManager.isDefault(it);
        boolean cloud = SkinPackManager.isCloud(it);
        boolean downloaded = SkinPackManager.isDownloaded(ctx, it);
        String metaText;
        if (current) metaText = "● 正在使用";
        else if (SkinPackManager.T_SUITE.equals(it.type)) metaText = "套装 · 一次应用";
        else if (def) metaText = "内置默认";
        else if (cloud && downloaded) metaText = "云端 · 已下载";
        else if (cloud) metaText = "云端 · 未下载";
        else if (it.zip != null && it.zip.length() > 0) metaText = "在线包";
        else metaText = "内置";
        TextView meta = label(metaText, 10, current ? accent : storeTextMuted());
        if (current) meta.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = dp(3);
        info.addView(meta, mlp);

        String idle;
        if (current) idle = "正在使用";
        else if (cloud && !downloaded) idle = "下载";
        else if (it.zip != null && it.zip.length() > 0 && !downloaded) idle = "下载";
        else idle = "应用";
        final TextView action = label(idle, 13, current ? accent : 0xFFFFFFFF);
        action.setGravity(Gravity.CENTER);
        action.setSingleLine(true);
        action.setMinHeight(dp(44));
        action.setBackgroundDrawable(current
                ? round(0x16FFFFFF, 8, (accent & 0x00FFFFFF) | 0x88000000)
                : round(accent, 8, 0));
        action.setPadding(dp(2), 0, dp(2), 0);
        action.setEnabled(!current);
        action.setClickable(!current);
        // v365：按钮放进固定宽度的右侧槽位，并垂直居中。
        // 旧代码直接把按钮塞进横向 LinearLayout，长标题/描述会把按钮挤偏，点击区域也跟着错位。
        final int actionW = bg ? dp(72) : dp(78);
        FrameLayout actionSlot = new FrameLayout(ctx);
        card.addView(actionSlot, new LinearLayout.LayoutParams(actionW, ViewGroup.LayoutParams.MATCH_PARENT));
        FrameLayout.LayoutParams afp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44), Gravity.CENTER);
        actionSlot.addView(action, afp);
        if (current) return card;

        action.setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                action.setEnabled(false);
                action.setText("处理中…");
                boolean hasZip = it.zip != null && it.zip.length() > 0;
                boolean needsDownload = hasZip && (SkinPackManager.isCloud(it)
                        ? !SkinPackManager.isDownloaded(ctx, it)
                        : !SkinPackManager.hasPack(ctx, it));
                if (needsDownload) {
                    if (it.zip == null || it.zip.length() == 0) {
                        action.setText("重试");
                        action.setEnabled(true);
                        toast("云端资源缺少下载地址，请先刷新目录");
                        return;
                    }
                    SkinPackManager.downloadAndApply(ctx, it, new SkinPackManager.Callback() {
                        public void onDone(String message) {
                            toast(message);
                            if (listener != null) listener.onApplied(it.type);
                            render();
                        }
                        public void onError(String message) {
                            action.setEnabled(true);
                            action.setText("重试");
                            toast(message);
                        }
                    });
                } else {
                    boolean ok = SkinPackManager.apply(ctx, it);
                    if (ok) {
                        action.setText("正在使用");
                        action.setTextColor(accent);
                        toast("已应用「" + it.name + "」");
                        if (listener != null) listener.onApplied(it.type);
                        render();
                    } else {
                        action.setText("重试");
                        action.setEnabled(true);
                        toast(SkinPackManager.isCloud(it) && !SkinPackManager.isDownloaded(ctx, it)
                                ? "请先下载该云端资源" : "应用失败");
                    }
                }
            }
        });
        return card;
    }

    /** 云端壁纸看大图直接走云端原图；本地只保留默认壁纸，不再逼预览器去读已删掉的内置大图。 */
    private String fullPreviewSource(SkinPackManager.Item it) {
        if (it != null && SkinPackManager.isCloud(it)
                && (SkinPackManager.T_BACKGROUND.equals(it.type)
                || SkinPackManager.T_GLASS.equals(it.type))
                && it.zip != null && it.zip.startsWith("http")) return it.zip;
        return it == null ? "" : it.preview;
    }

    private void putThumb(String key, Bitmap bmp) {
        if (key == null || bmp == null) return;
        if (thumbCache.size() >= 48) {
            java.util.Iterator<String> it = thumbCache.keySet().iterator();
            if (it.hasNext()) { it.next(); it.remove(); }
        }
        thumbCache.put(key, bmp);
    }

    /** 云端预览图先读尺寸再降采样，低配车机不会因为 12 张 1080P 预览同时解码而卡死。 */
    private Bitmap decodeHttpPreview(String url) {
        HttpURLConnection conn = null;
        InputStream in = null;
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(7000);
            conn.setReadTimeout(9000);
            in = conn.getInputStream();
            BitmapFactory.decodeStream(in, null, bounds);
            int sample = 1;
            while (bounds.outWidth > 0 && bounds.outHeight > 0
                    && (bounds.outWidth / sample > 420 || bounds.outHeight / sample > 420)) {
                sample *= 2;
            }
            try { in.close(); } catch (Throwable ignored) { }
            try { conn.disconnect(); } catch (Throwable ignored) { }
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(7000);
            conn.setReadTimeout(9000);
            in = conn.getInputStream();
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = sample;
            o.inPreferredConfig = android.graphics.Bitmap.Config.RGB_565;
            return BitmapFactory.decodeStream(in, null, o);
        } catch (Throwable ignored) {
            return null;
        } finally {
            try { if (in != null) in.close(); } catch (Throwable ignored) { }
            try { if (conn != null) conn.disconnect(); } catch (Throwable ignored) { }
        }
    }

    private void loadPreview(final SkinPackManager.Item it, final ImageView iv) {
        String p = it.preview == null ? "" : it.preview;
        if (SkinPackManager.T_BACKGROUND.equals(it.type)
                && p.startsWith("wallpapers/") && !p.startsWith("wallpapers/thumbs/")) {
            // 内嵌商店一屏最多 12 张背景，改用缩略图解码，避免低端机整张 1080×1920 反复占内存。
            p = "wallpapers/thumbs/" + p.substring("wallpapers/".length());
        }
        if (p.startsWith("wallpapers/")) {
            final String path = p;
            iv.setTag(path);
            Bitmap cached = thumbCache.get(path);
            if (cached != null && !cached.isRecycled()) {
                iv.setImageBitmap(cached);
                return;
            }
            previewPool.execute(new Runnable() {
                public void run() {
                    Bitmap bmp = null;
                    InputStream in = null;
                    try {
                        BitmapFactory.Options o = new BitmapFactory.Options();
                        o.inSampleSize = 2;
                        in = ctx.getAssets().open(path);
                        bmp = BitmapFactory.decodeStream(in, null, o);
                    } catch (Throwable ignored) { }
                    finally { try { if (in != null) in.close(); } catch (Throwable ignored) { } }
                    final Bitmap fb = bmp;
                    if (fb != null) putThumb(path, fb);
                    ui.post(new Runnable() {
                        public void run() {
                            if (fb != null && path.equals(iv.getTag())) iv.setImageBitmap(fb);
                        }
                    });
                }
            });
            return;
        }
        if (p.startsWith("http")) {
            final String url = p;
            iv.setTag(url);
            previewPool.execute(new Runnable() {
                public void run() {
                    final Bitmap fb = decodeHttpPreview(url);
                    ui.post(new Runnable() {
                        public void run() {
                            if (fb != null && url.equals(iv.getTag())) iv.setImageBitmap(fb);
                        }
                    });
                }
            });
            return;
        }
        int rid = getResources().getIdentifier(p, "drawable", ctx.getPackageName());
        if (rid != 0) iv.setImageResource(rid);
        else iv.setImageResource(R.drawable.play_style_three);
    }

    /** 设置页禁焦点，搜索用独立 Dialog 弹窗输入。 */
    private void openSearchDialog() {
        final Dialog dlg = new Dialog(ctx);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(VERTICAL);
        root.setPadding(dp(18), dp(16), dp(18), dp(16));
        root.setBackgroundDrawable(round(0xFF1A2027, 16, 0x33FFFFFF));
        TextView title = label("搜索「" + CAT_NAMES[category] + "」", 16, 0xFFFFFFFF);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        root.addView(title);
        final EditText input = new EditText(ctx);
        input.setSingleLine(true);
        input.setText(queries[category] == null ? "" : queries[category]);
        input.setHint("输入名称 / 风格 / 描述");
        input.setTextSize(14);
        input.setTextColor(0xFFFFFFFF);
        input.setHintTextColor(0x66FFFFFF);
        input.setPadding(dp(12), 0, dp(12), 0);
        input.setBackgroundDrawable(round(0x12FFFFFF, 9, 0x33FFFFFF));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        ilp.topMargin = dp(12);
        root.addView(input, ilp);
        LinearLayout btns = new LinearLayout(ctx);
        btns.setOrientation(HORIZONTAL);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(42));
        blp.topMargin = dp(12);
        root.addView(btns, blp);
        TextView cancel = label("取消", 14, 0xCCFFFFFF);
        cancel.setGravity(Gravity.CENTER);
        cancel.setBackgroundDrawable(round(0x14FFFFFF, 9, 0x22FFFFFF));
        cancel.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { dlg.dismiss(); }
        });
        btns.addView(cancel, new LinearLayout.LayoutParams(0, dp(42), 1f));
        TextView ok = label("搜索", 14, 0xFFFFFFFF);
        ok.setGravity(Gravity.CENTER);
        ok.setBackgroundDrawable(round(accent, 9, 0));
        ok.setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                Editable e = input.getText();
                queries[category] = e == null ? "" : e.toString().trim();
                shownLimit = 12;
                updateSearchBox();
                render();
                dlg.dismiss();
            }
        });
        LinearLayout.LayoutParams okLp = new LinearLayout.LayoutParams(0, dp(42), 1f);
        okLp.leftMargin = dp(10);
        btns.addView(ok, okLp);
        dlg.setContentView(root);
        dlg.setCanceledOnTouchOutside(true);
        dlg.show();
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0x00000000));
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            int ww = (int) (getResources().getDisplayMetrics().widthPixels * 0.72f);
            w.setLayout(Math.max(dp(280), ww), ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        input.requestFocus();
        input.setSelection(input.getText().length());
        input.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int st, int c, int a) { }
            public void onTextChanged(CharSequence s, int st, int b, int c) { }
            public void afterTextChanged(Editable s) { }
        });
    }

    private void toast(String s) {
        try { android.widget.Toast.makeText(ctx, s, android.widget.Toast.LENGTH_SHORT).show(); }
        catch (Throwable ignored) { }
    }

    @Override
    protected void onDetachedFromWindow() {
        try { previewPool.shutdownNow(); } catch (Throwable ignored) { }
        super.onDetachedFromWindow();
    }
}
