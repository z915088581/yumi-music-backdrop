package yumi.music.store;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Calendar;

/**
 * v435：签到积分与拉新福利。
 *
 * 当前版本不做账号级防刷（服务端没有积分表），所以只在本机记账：
 * 每日签到 +5，连续 7 天额外 +20；邀请码首次填写 +100。页面会明确标注
 * “内测版本机积分”，正式运营应迁移到云账号后台结算。
 */
public class RewardStore {

    private static final String PREFS = "yumi_rewards";
    private static final String K_POINTS = "points";
    private static final String K_STREAK = "streak";
    private static final String K_LAST = "last_day";
    private static final String K_TOTAL = "total_checkins";
    private static final String K_CLAIMED = "claimed_code";
    private static final String K_INVITES = "invite_count";
    private static final String K_CODE = "my_code";

    private final SharedPreferences sp;

    public RewardStore(Context c) {
        sp = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public int points() {
        return Math.max(0, sp.getInt(K_POINTS, 0));
    }

    public int streak() {
        return Math.max(0, sp.getInt(K_STREAK, 0));
    }

    public int totalCheckIns() {
        return Math.max(0, sp.getInt(K_TOTAL, 0));
    }

    public int inviteCount() {
        return Math.max(0, sp.getInt(K_INVITES, 0));
    }

    public String claimedCode() {
        return sp.getString(K_CLAIMED, "");
    }

    public boolean checkedToday() {
        return dayKey(0).equals(sp.getString(K_LAST, ""));
    }

    /** 签到结果：gained=本次积分，bonus=是否触发连续 7 天奖励。 */
    public static class CheckIn {
        public int gained;
        public int points;
        public int streak;
        public boolean already;
        public boolean bonus;
    }

    public CheckIn checkIn() {
        CheckIn r = new CheckIn();
        r.points = points();
        r.streak = streak();
        String today = dayKey(0);
        String last = sp.getString(K_LAST, "");
        if (today.equals(last)) {
            r.already = true;
            return r;
        }
        int nextStreak = 1;
        if (dayKey(-1).equals(last)) nextStreak = r.streak + 1;
        int gained = 5;
        boolean bonus = nextStreak % 7 == 0;
        if (bonus) gained += 20;
        r.gained = gained;
        r.streak = nextStreak;
        r.bonus = bonus;
        r.points = r.points + gained;
        sp.edit().putInt(K_POINTS, r.points)
                .putInt(K_STREAK, nextStreak)
                .putString(K_LAST, today)
                .putInt(K_TOTAL, totalCheckIns() + 1)
                .apply();
        return r;
    }

    /** 填邀请码：不能填自己的，一个安装只能填一次。 */
    public static class Claim {
        public boolean ok;
        public int gained;
        public String message;
    }

    public Claim claimInvite(String code, String myUid) {
        Claim r = new Claim();
        String c = code == null ? "" : code.trim().toUpperCase();
        if (c.length() < 6) {
            r.message = "邀请码格式不正确";
            return r;
        }
        if (c.equals(myCode(myUid))) {
            r.message = "不能填写自己的邀请码";
            return r;
        }
        if (claimedCode().length() > 0) {
            r.message = "本机已经使用过邀请码";
            return r;
        }
        r.ok = true;
        r.gained = 100;
        sp.edit().putString(K_CLAIMED, c)
                .putInt(K_POINTS, points() + 100)
                .putInt(K_INVITES, inviteCount() + 1)
                .apply();
        r.message = "邀请码已登记，获得 100 积分";
        return r;
    }

    /** 稳定邀请码：账号 ID 后 4 位优先，未登录用随机持久码。 */
    public String myCode(String uid) {
        String cleanUid = uid == null ? "" : uid.replaceAll("[^0-9A-Za-z]", "");
        // 邀请码必须跟着账号走，换号不能复用同一个码。
        String key = cleanUid.length() > 0 ? K_CODE + "_" + cleanUid : K_CODE;
        String saved = sp.getString(key, "");
        if (saved.length() > 0) return saved;
        String tail = cleanUid.length() > 4
                ? cleanUid.substring(cleanUid.length() - 4) : cleanUid;
        if (tail.length() == 0) {
            tail = String.valueOf(1000 + (Math.abs(System.currentTimeMillis()) % 9000));
        }
        String code = "YUMI" + tail.toUpperCase();
        sp.edit().putString(key, code).apply();
        return code;
    }

    public static String dayKey(int offset) {
        Calendar c = Calendar.getInstance();
        c.add(Calendar.DAY_OF_YEAR, offset);
        int y = c.get(Calendar.YEAR);
        int m = c.get(Calendar.MONTH) + 1;
        int d = c.get(Calendar.DAY_OF_MONTH);
        return y + "-" + (m < 10 ? "0" + m : m) + "-" + (d < 10 ? "0" + d : d);
    }
}
