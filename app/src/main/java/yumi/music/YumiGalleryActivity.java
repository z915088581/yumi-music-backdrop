package yumi.music;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import yumi.music.ui.Ui;
import yumi.music.ui.YumiButton;
import yumi.music.ui.YumiCard;
import yumi.music.ui.YumiChip;
import yumi.music.ui.YumiDialog;
import yumi.music.ui.YumiEmptyView;
import yumi.music.ui.YumiListRow;
import yumi.music.ui.YumiPlayBar;
import yumi.music.ui.YumiSection;
import yumi.music.ui.YumiSeekRow;
import yumi.music.ui.YumiSettingRow;
import yumi.music.ui.YumiToggle;
import yumi.music.ui.YumiTopBar;

/**
 * 全界面组件库预览页。
 *
 * 设置 → 关于 → 全界面组件库；所有组件来自 yumi.music.ui，
 * 自动读取 SkinStore 的皮肤与当前强调色，不写死青绿。
 */
public class YumiGalleryActivity extends Activity {

    private LinearLayout content;
    private YumiPlayBar playBar;
    private boolean playing = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ImmersiveUtil.apply(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundDrawable(Ui.screenBg(this));
        setContentView(root);

        YumiTopBar top = new YumiTopBar(this);
        top.setTitle("全界面组件库");
        top.setSubtitle("YUMI · 原生组件 / 主题色实时跟随");
        top.setOnBack(new View.OnClickListener() {
            public void onClick(View v) {
                finish();
            }
        });
        top.addAction("关闭", new View.OnClickListener() {
            public void onClick(View v) {
                finish();
            }
        });
        root.addView(top, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        Ui.padding(content, 18, 4, 18, 24);
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        buildColors();
        buildButtons();
        buildCards();
        buildListRows();
        buildPlayBar();
        buildSettingRows();
        buildEmptyAndDialog();
        buildHydrogenCard();
        buildFooter();
    }

    private void section(String title, String subtitle) {
        YumiSection s = new YumiSection(this);
        s.setTitle(title);
        s.setSubtitle(subtitle);
        content.addView(s, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void gap(int dp) {
        View v = new View(this);
        content.addView(v, new LinearLayout.LayoutParams(1, Ui.dp(this, dp)));
    }

    private YumiCard card() {
        YumiCard c = new YumiCard(this);
        content.addView(c, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return c;
    }

    private void buildColors() {
        section("01 · 设计令牌", "背景 / 面板 / 文字 / 主题色 / 圆角 18dp");
        YumiCard c = card();
        LinearLayout swatches = new LinearLayout(this);
        swatches.setOrientation(LinearLayout.HORIZONTAL);
        swatches.setGravity(Gravity.CENTER_VERTICAL);
        addSwatch(swatches, "背景上", Ui.skin(this).bgStart);
        addSwatch(swatches, "背景下", Ui.skin(this).bgEnd);
        addSwatch(swatches, "面板", Ui.surface(this));
        addSwatch(swatches, "主题色", Ui.accent(this));
        addSwatch(swatches, "危险", Ui.DANGER);
        c.addView(swatches, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView tip = new TextView(this);
        tip.setText("圆角 18dp / 卡片描边 1dp / 按钮圆角 12dp / 主文字与次要文字四级层次");
        tip.setTextSize(11);
        tip.setTextColor(Ui.textDim(this));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = Ui.dp(this, 10);
        c.addView(tip, tlp);
    }

    private void addSwatch(LinearLayout row, String label, int color) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        View dot = new View(this);
        dot.setBackgroundDrawable(Ui.shape(this, color, Ui.divider(this), 1, 12));
        box.addView(dot, new LinearLayout.LayoutParams(Ui.dp(this, 38), Ui.dp(this, 38)));
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(10);
        tv.setTextColor(Ui.textDim(this));
        tv.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = Ui.dp(this, 4);
        box.addView(tv, tlp);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        row.addView(box, blp);
    }

    private void buildButtons() {
        section("02 · 按钮体系", "主操作 / 次级 / 幽灵 / 危险 / 纯文字 / 禁用");
        YumiCard c = card();
        LinearLayout row1 = row();
        row1.addView(new YumiButton(this).setVariant(YumiButton.PRIMARY).setLabel("主操作"),
                weightParams());
        row1.addView(new YumiButton(this).setVariant(YumiButton.SECONDARY).setLabel("次级"),
                weightParams());
        LinearLayout row2 = row();
        row2.addView(new YumiButton(this).setVariant(YumiButton.GHOST).setLabel("幽灵"),
                weightParams());
        row2.addView(new YumiButton(this).setVariant(YumiButton.DANGER).setLabel("危险"),
                weightParams());
        LinearLayout row3 = row();
        row3.addView(new YumiButton(this).setVariant(YumiButton.TEXT).setLabel("纯文字 ›"),
                weightParams());
        YumiButton disabled = new YumiButton(this).setVariant(YumiButton.SECONDARY)
                .setLabel("禁用");
        disabled.setEnabled(false);
        row3.addView(disabled, weightParams());
        c.addView(row1);
        c.addView(row2);
        c.addView(row3);
        TextView tip = text("所有按钮高度 44dp；紧凑模式 34dp。", 11, Ui.textDim(this));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = Ui.dp(this, 6);
        c.addView(tip, tlp);
    }

    private void buildCards() {
        section("03 · 卡片与标签", "统一圆角、描边、内边距；标签支持选中态");
        YumiCard c = card();
        TextView title = text("周杰伦 · 夜曲", 18, Ui.textMain(this));
        title.setTypeface(Typeface.DEFAULT_BOLD);
        c.addView(title);
        TextView sub = text("2005 · 十一月的萧邦 · 320kbps", 11, Ui.textDim(this));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dp(this, 4);
        c.addView(sub, slp);

        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = Ui.dp(this, 10);
        c.addView(chips, clp);
        YumiChip chip1 = new YumiChip(this).setLabel("推荐").setSelectedChip(true);
        YumiChip chip2 = new YumiChip(this).setLabel("歌单");
        YumiChip chip3 = new YumiChip(this).setLabel("电台");
        chips.addView(chip1);
        LinearLayout.LayoutParams c2lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        c2lp.leftMargin = Ui.dp(this, 8);
        chips.addView(chip2, c2lp);
        chips.addView(chip3, c2lp);
    }

    private void buildListRows() {
        section("04 · 列表行", "封面 / 标题 / 副标题 / 右侧值 / 分隔线");
        YumiCard c = card();
        c.removeAllViews();
        for (int i = 0; i < 3; i++) {
            YumiListRow row = new YumiListRow(this)
                    .setTitle(i == 0 ? "夜曲" : (i == 1 ? "晴天" : "稻香"))
                    .setSubtitle(i == 0 ? "周杰伦 · 十一月的萧邦" : (i == 1 ? "周杰伦 · 叶惠美" : "周杰伦 · 魔杰座"))
                    .setTrailing(i == 0 ? "正在播放" : "›")
                    .setShowDivider(i < 2)
                    .setRowSelected(i == 0);
            row.setCoverColor(i == 0 ? Ui.accent(this) : Ui.alpha(Ui.accent(this), 0x44));
            c.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
    }

    private void buildPlayBar() {
        section("05 · 播放条", "封面 / 歌曲信息 / 播放暂停 / 下一首 / 进度");
        playBar = new YumiPlayBar(this);
        playBar.setSong("夜曲", "周杰伦 · 十一月的萧邦", null);
        playBar.setProgress(42);
        playBar.setOnPlay(new View.OnClickListener() {
            public void onClick(View v) {
                playing = !playing;
                playBar.setPlaying(playing);
            }
        });
        playBar.setOnNext(new View.OnClickListener() {
            public void onClick(View v) {
                playBar.setSong("晴天", "周杰伦 · 叶惠美", null);
                playBar.setProgress(0);
            }
        });
        content.addView(playBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void buildSettingRows() {
        section("06 · 设置控件", "开关 / 右侧值 / 滑杆 / 分隔线");
        YumiCard c = card();
        YumiSettingRow r1 = new YumiSettingRow(this)
                .setTitle("桌面悬浮窗")
                .setSubtitle("回桌面后保留迷你播放条")
                .setChecked(true);
        YumiSettingRow r2 = new YumiSettingRow(this)
                .setTitle("画中画小窗")
                .setSubtitle("氢桌面活动视图优先使用")
                .setChecked(false);
        YumiSettingRow r3 = new YumiSettingRow(this)
                .setTitle("当前主题")
                .setValue(Ui.skin(this).name)
                .setShowDivider(false);
        c.addView(r1);
        c.addView(r2);
        c.addView(r3);
        YumiSeekRow seek = new YumiSeekRow(this).setLabel("悬浮窗不透明度").setProgress(80);
        c.addView(seek);
        r1.setOnCheckedChange(new YumiToggle.OnCheckedChangeListener() {
            public void onCheckedChanged(YumiToggle v, boolean checked) {
                // 预览页只演示组件，不写入应用设置。
            }
        });
    }

    private void buildEmptyAndDialog() {
        section("07 · 空状态 / 弹窗", "没有内容时的引导，以及统一确认弹窗");
        YumiCard c = card();
        c.setPadding(0, 0, 0, 0);
        YumiEmptyView empty = new YumiEmptyView(this)
                .setTitle("没有找到歌曲")
                .setSubtitle("换个关键词，或清空筛选条件再试")
                .setAction("清空筛选", new View.OnClickListener() {
                    public void onClick(View v) {
                        toast("演示：清空筛选");
                    }
                });
        c.addView(empty, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        YumiButton dialogBtn = new YumiButton(this).setVariant(YumiButton.PRIMARY)
                .setLabel("打开统一弹窗");
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = Ui.dp(this, 8);
        c.addView(dialogBtn, blp);
        dialogBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                YumiDialog.show(YumiGalleryActivity.this, "删除播放列表？",
                        "只会清空当前播放队列，不会删除收藏和本地歌单。",
                        "删除", "取消", new YumiDialog.OnAction() {
                            public void onAction(int which) {
                                toast(which == YumiDialog.POSITIVE ? "已确认" : "已取消");
                            }
                        });
            }
        });
    }

    private void buildHydrogenCard() {
        section("08 · 氢桌面接入", "白屏不是组件问题，是绑定模式选错");
        YumiCard c = card().setAccentTop(true);
        TextView title = text("必须选「活动视图（画中画）」", 18, Ui.textMain(this));
        title.setTypeface(Typeface.DEFAULT_BOLD);
        c.addView(title);
        TextView body = new TextView(this);
        body.setText("氢桌面的「悬浮地图」只识别地图类 App，把 YUMI 绑到悬浮地图上一定是白屏；" +
                "正确路径：长按桌面空白槽位 → 选择「活动视图（画中画）」→ 关联 YUMI。\n" +
                "YUMI v283 不再强制横屏、不再抢外部任务，容器内会直接渲染主界面。");
        body.setTextSize(12);
        body.setTextColor(Ui.textDim(this));
        body.setLineSpacing(Ui.dp(this, 3), 1f);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = Ui.dp(this, 8);
        c.addView(body, blp);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.topMargin = Ui.dp(this, 10);
        c.addView(actions, alp);
        YumiButton open = new YumiButton(this).setVariant(YumiButton.SECONDARY)
                .setLabel("打开氢桌面");
        open.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Intent i = getPackageManager().getLaunchIntentForPackage("com.mcar.auto");
                if (i == null) {
                    toast("未安装氢桌面（com.mcar.auto）");
                } else {
                    try {
                        startActivity(i);
                    } catch (Throwable t) {
                        toast("氢桌面启动失败");
                    }
                }
            }
        });
        actions.addView(open, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void buildFooter() {
        gap(8);
        TextView footer = new TextView(this);
        footer.setText("组件库源码：yumi.music.ui · 全部纯原生 View，无 HTML / WebView 依赖\n" +
                "当前包 " + BuildConfig.VERSION_NAME + " · 主题色 " + String.format("%08X", Ui.accent(this)));
        footer.setTextSize(10);
        footer.setTextColor(Ui.textWeak(this));
        footer.setGravity(Gravity.CENTER);
        footer.setLineSpacing(Ui.dp(this, 2), 1f);
        content.addView(footer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private LinearLayout row() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 8);
        r.setLayoutParams(lp);
        return r;
    }

    private LinearLayout.LayoutParams weightParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.rightMargin = Ui.dp(this, 8);
        return lp;
    }

    private TextView text(String s, float size, int color) {
        TextView tv = new TextView(this);
        tv.setText(s);
        tv.setTextSize(size);
        tv.setTextColor(color);
        return tv;
    }

    private void toast(String s) {
        android.widget.Toast.makeText(this, s, android.widget.Toast.LENGTH_SHORT).show();
    }
}
