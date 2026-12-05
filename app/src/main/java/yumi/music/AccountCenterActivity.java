package yumi.music;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

/**
 * v357 账号中心：原生 iOS 分组列表风格，分为“账号”和“找回”两页。
 * 找回只允许登录过该账号的设备；“识别码”是每台设备独立的 8 位字母数字，不等于账号 ID。
 */
public class AccountCenterActivity extends Activity {
    public static final String EXTRA_RECOVER = "open_recover";

    private static final int BG = 0xFFF2F2F7;
    private static final int CARD = 0xFFFFFFFF;
    private static final int TEXT = 0xFF1C1C1E;
    private static final int SUB = 0xFF8E8E93;
    private static final int BLUE = 0xFF007AFF;
    private static final int RED = 0xFFFF3B30;
    private static final int LINE = 0xFFE5E5EA;
    private static final int FIELD = 0xFFF2F2F7;

    private int accentColor = BLUE;

    private int page = 0;
    private float density;
    private LinearLayout holder;
    private TextView tabAccount, tabRecover;
    private EditText recoverInput;
    private LinearLayout resultCard;
    private TextView resultId, resultNick, resultPhone, resultState, recoverBtn;

    private String foundId = "";
    private boolean foundAllowed = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        CloudAccount.attach(this);
        density = getResources().getDisplayMetrics().density;
        try {
            setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        } catch (Throwable ignored) { }
        // 与主界面一致的全局沉浸：隐藏状态栏，内容从屏幕顶端开始。
        ImmersiveUtil.apply(this);
        try {
            accentColor = new yumi.music.store.SkinStore(this).getAccent();
            if (Color.alpha(accentColor) == 0) accentColor = BLUE;
        } catch (Throwable ignored) {
            accentColor = BLUE;
        }
        page = getIntent().getBooleanExtra(EXTRA_RECOVER, false) ? 1 : 0;
        buildShell();
    }

    private int dp(int v) { return (int) (v * density + 0.5f); }

    private void buildShell() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);

        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setGravity(Gravity.CENTER_VERTICAL);
        nav.setPadding(dp(10), 0, dp(10), 0);
        nav.setBackgroundColor(0xFFF7F7FA);
        root.addView(nav, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(54)));

        TextView back = new TextView(this);
        back.setText("‹");
        back.setTextSize(30);
        back.setTextColor(accentColor);
        back.setGravity(Gravity.CENTER);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        nav.addView(back, new LinearLayout.LayoutParams(dp(48), dp(48)));

        TextView navTitle = new TextView(this);
        navTitle.setText("账号中心");
        navTitle.setTextSize(17);
        navTitle.setTextColor(TEXT);
        navTitle.setTypeface(Typeface.DEFAULT_BOLD);
        navTitle.setGravity(Gravity.CENTER);
        nav.addView(navTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        View spacer = new View(this);
        nav.addView(spacer, new LinearLayout.LayoutParams(dp(48), dp(1)));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        FrameLayout wrap = new FrameLayout(this);
        scroll.addView(wrap, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(18), dp(16), dp(28));
        int contentW = Math.min(getResources().getDisplayMetrics().widthPixels - dp(32), dp(560));
        FrameLayout.LayoutParams contentLp = new FrameLayout.LayoutParams(
                contentW, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        wrap.addView(content, contentLp);

        TextView big = new TextView(this);
        big.setText("账号中心");
        big.setTextSize(34);
        big.setTextColor(TEXT);
        big.setTypeface(Typeface.DEFAULT_BOLD);
        content.addView(big);

        TextView sub = new TextView(this);
        sub.setText("云账号 · 手机号 · 设备找回");
        sub.setTextSize(13);
        sub.setTextColor(SUB);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dp(4);
        content.addView(sub, slp);

        LinearLayout segment = new LinearLayout(this);
        segment.setOrientation(LinearLayout.HORIZONTAL);
        segment.setPadding(dp(3), dp(3), dp(3), dp(3));
        GradientDrawable segBg = new GradientDrawable();
        segBg.setColor(0xFFE9E9ED);
        segBg.setCornerRadius(dp(9));
        segment.setBackgroundDrawable(segBg);
        LinearLayout.LayoutParams segLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(36));
        segLp.topMargin = dp(16);
        content.addView(segment, segLp);

        tabAccount = segmentTab("账号");
        tabRecover = segmentTab("找回");
        segment.addView(tabAccount, new LinearLayout.LayoutParams(0, dp(30), 1f));
        segment.addView(tabRecover, new LinearLayout.LayoutParams(0, dp(30), 1f));

        holder = new LinearLayout(this);
        holder.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = dp(18);
        content.addView(holder, hlp);

        switchPage(page);
        setContentView(root);
    }

    private TextView segmentTab(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(14);
        t.setGravity(Gravity.CENTER);
        t.setTextColor(TEXT);
        t.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { switchPage(v == tabRecover ? 1 : 0); }
        });
        return t;
    }

    private void switchPage(int p) {
        page = p;
        if (holder == null) return;
        holder.removeAllViews();
        styleSegment();
        if (p == 1) buildRecoverPage();
        else buildAccountPage();
    }

    private void styleSegment() {
        if (tabAccount == null || tabRecover == null) return;
        tabAccount.setBackgroundDrawable(page == 0 ? selectedSegBg() : null);
        tabRecover.setBackgroundDrawable(page == 1 ? selectedSegBg() : null);
        tabAccount.setTextColor(page == 0 ? TEXT : SUB);
        tabRecover.setTextColor(page == 1 ? TEXT : SUB);
        tabAccount.setTypeface(page == 0 ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        tabRecover.setTypeface(page == 1 ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
    }

    private GradientDrawable selectedSegBg() {
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFFFFFFFF);
        g.setCornerRadius(dp(7));
        return g;
    }

    // ---------------- 账号页 ----------------

    private void buildAccountPage() {
        SharedPreferences sp = getSharedPreferences("yumi_account", MODE_PRIVATE);
        String id = sp.getString("user", "");
        boolean logged = sp.getBoolean("logged_in", false) && id.matches("\\d{8}");
        String nick = logged ? getSharedPreferences("yumi_acct_" + id, MODE_PRIVATE)
                .getString("nick", id) : "";

        LinearLayout card = card();
        if (logged) {
            addRow(card, "云账号 ID", id, false, null);
            addSeparator(card);
            addRow(card, "昵称", nick, false, null);
            String phone = getSharedPreferences("yumi_acct_" + id, MODE_PRIVATE)
                    .getString("phone", "");
            addSeparator(card);
            addRow(card, "绑定手机号", phone.length() > 0 ? CloudAccount.maskPhone(phone) : "未绑定",
                    false, null);
            addSeparator(card);
            addRow(card, "登录状态", "已登录", false, null);
        } else {
            addRow(card, "账号状态", "未登录", false, null);
            addSeparator(card);
            addRow(card, "登录方式", "8 位 ID / 绑定手机号", false, null);
        }
        holder.addView(card);

        TextView tip = sectionTitle("账号资料");
        holder.addView(tip);

        LinearLayout action = card();
        addRow(action, "账号安全",
                logged ? "手机号在个人资料中绑定 / 换绑" : "登录后可绑定手机号", false, null);
        holder.addView(action);

        TextView help = sectionTitle("说明");
        holder.addView(help);
        LinearLayout note = card();
        TextView desc = new TextView(this);
        desc.setText("昵称允许重名，8 位 ID 才唯一。绑定手机号后，登录框里输入手机号和密码也能进入同一个账号；同一账号可在多台设备登录。");
        desc.setTextSize(13);
        desc.setTextColor(SUB);
        desc.setLineSpacing(dp(4), 1f);
        desc.setPadding(dp(16), dp(14), dp(16), dp(14));
        note.addView(desc);
        holder.addView(note);
    }

    private TextView sectionTitle(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(12);
        t.setTextColor(SUB);
        t.setPadding(dp(4), dp(18), dp(4), dp(6));
        return t;
    }

    // ---------------- 找回页 ----------------

    private void buildRecoverPage() {
        String local = CloudAccount.deviceRecoveryCode(this);
        String localDisplay = CloudAccount.formatDeviceCode(local);

        LinearLayout hero = card();
        LinearLayout heroInner = new LinearLayout(this);
        heroInner.setOrientation(LinearLayout.VERTICAL);
        heroInner.setGravity(Gravity.CENTER_HORIZONTAL);
        heroInner.setPadding(dp(18), dp(24), dp(18), dp(22));

        TextView icon = new TextView(this);
        icon.setText("⌕");
        icon.setTextSize(30);
        icon.setTextColor(accentColor);
        icon.setGravity(Gravity.CENTER);
        GradientDrawable ibg = new GradientDrawable();
        ibg.setShape(GradientDrawable.OVAL);
        ibg.setColor((accentColor & 0x00FFFFFF) | 0x1A000000);
        icon.setBackgroundDrawable(ibg);
        heroInner.addView(icon, new LinearLayout.LayoutParams(dp(58), dp(58)));

        TextView title = new TextView(this);
        title.setText("找回云账号");
        title.setTextSize(22);
        title.setTextColor(TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = dp(12);
        heroInner.addView(title, tlp);

        TextView desc = new TextView(this);
        desc.setText("凭本机识别码找回登录 ID；只要登录过同一个账号，其他设备也可以对该账号找回。");
        desc.setTextSize(13);
        desc.setTextColor(SUB);
        desc.setGravity(Gravity.CENTER);
        desc.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.topMargin = dp(8);
        heroInner.addView(desc, dlp);
        hero.addView(heroInner);
        holder.addView(hero);

        holder.addView(sectionTitle("本机识别码"));
        LinearLayout codeCard = card();
        TextView code = new TextView(this);
        code.setText(local.length() > 0 ? localDisplay : "无法生成");
        code.setTextSize(local.length() > 0 ? 27 : 18);
        code.setTextColor(local.length() > 0 ? accentColor : SUB);
        code.setTypeface(Typeface.DEFAULT_BOLD);
        code.setGravity(Gravity.CENTER);
        code.setClickable(true);
        code.setPadding(dp(16), dp(18), dp(16), dp(8));
        final String copyText = localDisplay;
        code.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                try {
                    android.content.ClipboardManager cm = (android.content.ClipboardManager)
                            getSystemService(CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("YUMI 识别码", copyText));
                    toast("识别码已复制：" + copyText);
                } catch (Throwable t) {
                    toast("请手动记下识别码：" + copyText);
                }
            }
        });
        codeCard.addView(code);
        TextView codeNote = new TextView(this);
        codeNote.setText(local.length() > 0
                ? "这是本机专属识别码，不是账号 ID；点按可复制，每台设备都不同"
                : "本机无法生成识别码；请检查设备信息后重试");
        codeNote.setTextSize(12);
        codeNote.setTextColor(SUB);
        codeNote.setGravity(Gravity.CENTER);
        codeNote.setPadding(dp(16), 0, dp(16), dp(16));
        codeCard.addView(codeNote);
        holder.addView(codeCard);

        holder.addView(sectionTitle("用识别码查找 ID"));
        LinearLayout inputCard = card();
        LinearLayout inputBox = new LinearLayout(this);
        inputBox.setOrientation(LinearLayout.VERTICAL);
        inputBox.setPadding(dp(14), dp(14), dp(14), dp(14));
        recoverInput = new EditText(this);
        recoverInput.setHint("输入识别码，例如 A7K2-9M4Q");
        recoverInput.setHintTextColor(0xFFB0B0B5);
        recoverInput.setTextColor(TEXT);
        recoverInput.setTextSize(18);
        recoverInput.setSingleLine(true);
        recoverInput.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        recoverInput.setPadding(dp(12), dp(10), dp(12), dp(10));
        GradientDrawable fbg = new GradientDrawable();
        fbg.setColor(FIELD);
        fbg.setCornerRadius(dp(10));
        recoverInput.setBackgroundDrawable(fbg);
        if (local.length() > 0) recoverInput.setText(localDisplay);
        inputBox.addView(recoverInput, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));
        TextView lookup = blueButton("查找账号 ID");
        lookup.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { doLookup(); }
        });
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
        llp.topMargin = dp(10);
        inputBox.addView(lookup, llp);
        inputCard.addView(inputBox);
        holder.addView(inputCard);

        resultCard = card();
        resultCard.setVisibility(View.GONE);
        resultId = addValueRow(resultCard, "账号 ID");
        addSeparator(resultCard);
        resultNick = addValueRow(resultCard, "昵称");
        addSeparator(resultCard);
        resultPhone = addValueRow(resultCard, "手机号");
        resultState = new TextView(this);
        resultState.setTextSize(12);
        resultState.setPadding(dp(16), dp(10), dp(16), dp(4));
        resultCard.addView(resultState);
        recoverBtn = blueButton("重置密码并找回");
        recoverBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showResetDialog(); }
        });
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
        rlp.setMargins(dp(14), dp(8), dp(14), dp(14));
        resultCard.addView(recoverBtn, rlp);
        holder.addView(resultCard);
    }

    private void doLookup() {
        final String code = recoverInput == null ? "" : recoverInput.getText().toString().trim();
        final String normalized = CloudAccount.normalizeDeviceCode(code);
        if (normalized.length() == 0) {
            toast("识别码格式不对，应为 8 位字母数字（如 A7K2-9M4Q）");
            return;
        }
        toast("正在根据识别码查找账号 ID…");
        new Thread(new Runnable() {
            public void run() {
                final CloudAccount.Result r =
                        CloudAccount.findAccountByDeviceCode(AccountCenterActivity.this, normalized);
                runOnUiThread(new Runnable() {
                    public void run() { showLookup(r, normalized); }
                });
            }
        }).start();
    }

    private void showLookup(CloudAccount.Result r, String code) {
        if (resultCard == null) return;
        resultCard.setVisibility(View.VISIBLE);
        foundId = "";
        foundAllowed = false;
        if (r == null || !r.isOk()) {
            resultId.setText("—");
            resultNick.setText("—");
            resultPhone.setText("—");
            resultState.setTextColor(RED);
            resultState.setText(r == null ? "网络错误" : r.message);
            recoverBtn.setVisibility(View.GONE);
            return;
        }
        foundId = r.id;
        foundAllowed = r.deviceOk;
        resultId.setText(r.id);
        resultNick.setText(r.nick.length() > 0 ? r.nick : "—");
        resultPhone.setText(r.phoneMask.length() > 0 ? r.phoneMask : "未绑定");
        if (foundAllowed) {
            resultState.setTextColor(0xFF2E7D32);
            resultState.setText("✓ 识别码已找到 ID，本机登录过该账号，可以找回");
            recoverBtn.setVisibility(View.VISIBLE);
        } else {
            resultState.setTextColor(RED);
            resultState.setText("识别码找到 ID，但这台设备没有该账号的登录记录，不能找回");
            recoverBtn.setVisibility(View.GONE);
        }
    }

    private void showResetDialog() {
        if (!foundAllowed || !foundId.matches("\\d{8}")) return;
        try {
            final Dialog d = new Dialog(this);
            d.requestWindowFeature(Window.FEATURE_NO_TITLE);
            Window w = d.getWindow();
            if (w != null) {
                w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
                w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
                w.setDimAmount(0.55f);
                w.setGravity(Gravity.CENTER);
            }
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(20), dp(20), dp(20), dp(14));
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(CARD);
            bg.setCornerRadius(dp(16));
            card.setBackgroundDrawable(bg);

            TextView title = new TextView(this);
            title.setText("重置密码");
            title.setTextSize(19);
            title.setTextColor(TEXT);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            title.setGravity(Gravity.CENTER);
            card.addView(title);

            TextView msg = new TextView(this);
            msg.setText("这台设备已验证过账号登录记录。设置新密码后，旧密码立即失效。");
            msg.setTextSize(12);
            msg.setTextColor(SUB);
            msg.setGravity(Gravity.CENTER);
            msg.setLineSpacing(dp(3), 1f);
            LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            mlp.topMargin = dp(8);
            card.addView(msg, mlp);

            final EditText pwd = new EditText(this);
            pwd.setHint("新密码（至少 4 位）");
            pwd.setHintTextColor(0xFFB0B0B5);
            pwd.setTextColor(TEXT);
            pwd.setTextSize(15);
            pwd.setSingleLine(true);
            pwd.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            pwd.setPadding(dp(12), dp(10), dp(12), dp(10));
            GradientDrawable fbg = new GradientDrawable();
            fbg.setColor(FIELD);
            fbg.setCornerRadius(dp(9));
            pwd.setBackgroundDrawable(fbg);
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
            plp.topMargin = dp(14);
            card.addView(pwd, plp);

            final EditText pwd2 = new EditText(this);
            pwd2.setHint("再次输入新密码");
            pwd2.setHintTextColor(0xFFB0B0B5);
            pwd2.setTextColor(TEXT);
            pwd2.setTextSize(15);
            pwd2.setSingleLine(true);
            pwd2.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            pwd2.setPadding(dp(12), dp(10), dp(12), dp(10));
            GradientDrawable fbg2 = new GradientDrawable();
            fbg2.setColor(FIELD);
            fbg2.setCornerRadius(dp(9));
            pwd2.setBackgroundDrawable(fbg2);
            LinearLayout.LayoutParams p2lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
            p2lp.topMargin = dp(8);
            card.addView(pwd2, p2lp);

            LinearLayout btns = new LinearLayout(this);
            btns.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
            blp.topMargin = dp(16);
            card.addView(btns, blp);
            TextView cancel = new TextView(this);
            cancel.setText("取消");
            cancel.setTextSize(15);
            cancel.setTextColor(accentColor);
            cancel.setGravity(Gravity.CENTER);
            cancel.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { d.dismiss(); }
            });
            btns.addView(cancel, new LinearLayout.LayoutParams(0, dp(46), 1f));
            final TextView ok = blueButton("重置并找回");
            ok.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    String p = pwd.getText().toString();
                    String p2 = pwd2.getText().toString();
                    if (p.length() < 4) { toast("新密码至少 4 位"); return; }
                    if (!p.equals(p2)) { toast("两次输入的密码不一致"); return; }
                    ok.setEnabled(false);
                    ok.setText("处理中…");
                    d.dismiss();
                    doRecover(foundId, p);
                }
            });
            btns.addView(ok, new LinearLayout.LayoutParams(0, dp(46), 1f));

            d.setContentView(card, new ViewGroup.LayoutParams(
                    Math.min(dp(330), getResources().getDisplayMetrics().widthPixels - dp(40)),
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            d.show();
        } catch (Throwable t) {
            toast("弹窗打开失败：" + t.getClass().getSimpleName());
        }
    }

    private void doRecover(final String id, final String pwd) {
        toast("正在重置密码…");
        new Thread(new Runnable() {
            public void run() {
                final CloudAccount.Result r = CloudAccount.recover(AccountCenterActivity.this, id, pwd,
                        CloudAccount.accountSnapshot(AccountCenterActivity.this, id));
                runOnUiThread(new Runnable() {
                    public void run() {
                        if (r == null || !r.isOk()) {
                            toast(r == null ? "网络错误" : r.message);
                            return;
                        }
                        SharedPreferences account = getSharedPreferences("yumi_account", MODE_PRIVATE);
                        String nick = r.nick.length() > 0 ? r.nick : id;
                        String phone = r.account == null ? "" : r.account.optString("phone", "");
                        String avatar = r.account == null ? "" : r.account.optString("avatar", "");
                        getSharedPreferences("yumi_acct_" + id, MODE_PRIVATE).edit()
                                .putString("nick", nick)
                                .putString("phone", phone)
                                .putString("avatar", avatar)
                                .putString("fav", r.account == null ? "" : r.account.optString("fav", ""))
                                .putString("playlists", r.account == null ? "" : r.account.optString("playlists", ""))
                                .apply();
                        account.edit()
                                .putString("user", id)
                                .putString("cloud_user", id)
                                .putString("nick_" + id, nick)
                                .putString("pwd", sha256(pwd))
                                .putBoolean("logged_in", true)
                                .apply();
                        MainActivity.pendingRecoveredPwd = pwd;
                        toast("账号已找回，已用新密码登录");
                        finish();
                    }
                });
            }
        }).start();
    }

    private String sha256(String text) {
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(text.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b & 0xFF));
            return sb.toString();
        } catch (Throwable t) {
            return text;
        }
    }

    // ---------------- iOS 组件 ----------------

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(CARD);
        g.setCornerRadius(dp(14));
        c.setBackgroundDrawable(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(2);
        c.setLayoutParams(lp);
        return c;
    }

    private void addRow(LinearLayout card, String label, String value, boolean chevron,
                        View.OnClickListener click) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), 0, dp(14), 0);
        TextView l = new TextView(this);
        l.setText(label);
        l.setTextSize(15);
        l.setTextColor(TEXT);
        row.addView(l, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        TextView v = new TextView(this);
        v.setText(value == null ? "" : value);
        v.setTextSize(14);
        v.setTextColor(SUB);
        v.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
        row.addView(v);
        if (chevron) {
            TextView c = new TextView(this);
            c.setText("›");
            c.setTextSize(20);
            c.setTextColor(0xFFC7C7CC);
            c.setPadding(dp(8), 0, 0, 0);
            row.addView(c);
        }
        if (click != null) {
            row.setBackgroundColor(0x00000000);
            row.setOnClickListener(click);
        }
        card.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));
    }

    private TextView addValueRow(LinearLayout card, String label) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), 0, dp(16), 0);
        TextView l = new TextView(this);
        l.setText(label);
        l.setTextSize(15);
        l.setTextColor(TEXT);
        row.addView(l, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        TextView v = new TextView(this);
        v.setText("—");
        v.setTextSize(14);
        v.setTextColor(SUB);
        v.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
        row.addView(v);
        card.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(50)));
        return v;
    }

    private void addSeparator(LinearLayout card) {
        View sep = new View(this);
        sep.setBackgroundColor(LINE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        lp.leftMargin = dp(16);
        card.addView(sep, lp);
    }

    private TextView blueButton(String text) {
        TextView b = new TextView(this);
        b.setText(text);
        b.setTextSize(15);
        b.setTextColor(Color.WHITE);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setColor(accentColor);
        g.setCornerRadius(dp(10));
        b.setBackgroundDrawable(g);
        return b;
    }

    private void toast(String t) {
        try {
            android.widget.Toast.makeText(this, t, android.widget.Toast.LENGTH_SHORT).show();
        } catch (Throwable ignored) { }
    }
}
