package yumi.music.store;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.KeyEvent;

/** 方向盘（方控）协议与按键映射 */
public class WheelStore {
    /** 协议：0 标准媒体键 / 1 兼容（上下曲互换）/ 2 自定义广播 yumi.wheel.CMD */
    public static final String ACTION_CUSTOM = "yumi.wheel.CMD";
    private SharedPreferences sp;

    public WheelStore(Context c) {
        sp = c.getSharedPreferences("yumi_wheel", Context.MODE_PRIVATE);
    }

    public int protocol() {
        int v = sp.getInt("protocol", 0);
        return (v < 0 || v > 2) ? 0 : v;
    }

    public void setProtocol(int v) {
        if (v < 0 || v > 2) v = 0;
        sp.edit().putInt("protocol", v).apply();
    }

    /** key: 0 播放键 / 1 下一首键 / 2 上一首键；返回 0 播放暂停 / 1 下一首 / 2 上一首 */
    public int actionOf(int key) {
        return sp.getInt("k" + key, key);
    }

    public void cycle(int key) {
        sp.edit().putInt("k" + key, (actionOf(key) + 1) % 3).apply();
    }

    /** 直接指定某个键的映射动作（0 播放暂停 / 1 下一首 / 2 上一首） */
    public void setAction(int key, int action) {
        if (action < 0 || action > 2) action = 0;
        sp.edit().putInt("k" + key, action).apply();
    }

    // ============ 按键学习：记录方向盘中控实际按下的 keyCode ============

    /** 已记录的实际按键（最多 6 个） */
    public int[] recorded() {
        String raw = sp.getString("codes", "");
        if (raw == null || raw.length() == 0) return new int[0];
        String[] parts = raw.split(",");
        int[] tmp = new int[parts.length];
        int n = 0;
        for (String x : parts) {
            try { tmp[n++] = Integer.parseInt(x.trim()); } catch (Exception e) {}
        }
        int[] out = new int[n];
        System.arraycopy(tmp, 0, out, 0, n);
        return out;
    }

    /** 记录一个键；已存在/已满返回 false */
    public boolean addRecorded(int code) {
        int[] cur = recorded();
        for (int c : cur) if (c == code) return false;
        if (cur.length >= 32) return false;
        StringBuilder sb = new StringBuilder();
        for (int c : cur) {
            if (sb.length() > 0) sb.append(',');
            sb.append(c);
        }
        if (sb.length() > 0) sb.append(',');
        sb.append(code);
        sp.edit().putString("codes", sb.toString()).apply();
        return true;
    }

    public void clearRecorded() {
        sp.edit().remove("codes").apply();
    }

    /** 记录键的默认动作：第 1 个=播放暂停、第 2 个=下一首、第 3 个=上一首，之后循环 */
    public int actionOfCode(int code) {
        int[] cur = recorded();
        int idx = -1;
        for (int i = 0; i < cur.length; i++) if (cur[i] == code) { idx = i; break; }
        int def = idx < 0 ? 0 : idx - (idx / 3) * 3;
        return sp.getInt("a" + code, def);
    }

    public void setActionOfCode(int code, int action) {
        if (action < 0 || action > 2) action = 0;
        sp.edit().putInt("a" + code, action).apply();
    }

    /** 键名：常见媒体键/方向键用中文，其余回落到系统 KEYCODE 名 */
    public static String keyName(int code) {
        switch (code) {
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE: return "播放/暂停键";
            case KeyEvent.KEYCODE_MEDIA_PLAY: return "播放键";
            case KeyEvent.KEYCODE_MEDIA_PAUSE: return "暂停键";
            case KeyEvent.KEYCODE_MEDIA_NEXT: return "下一曲键";
            case KeyEvent.KEYCODE_MEDIA_PREVIOUS: return "上一曲键";
            case KeyEvent.KEYCODE_MEDIA_STOP: return "停止键";
            case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD: return "快进键";
            case KeyEvent.KEYCODE_MEDIA_REWIND: return "快退键";
            case KeyEvent.KEYCODE_HEADSETHOOK: return "耳机键";
            case KeyEvent.KEYCODE_DPAD_UP: return "方向上";
            case KeyEvent.KEYCODE_DPAD_DOWN: return "方向下";
            case KeyEvent.KEYCODE_DPAD_LEFT: return "方向左";
            case KeyEvent.KEYCODE_DPAD_RIGHT: return "方向右";
            case KeyEvent.KEYCODE_DPAD_CENTER: return "方向中键";
            case KeyEvent.KEYCODE_ENTER: return "确认键";
            case KeyEvent.KEYCODE_MENU: return "菜单键";
            case KeyEvent.KEYCODE_BACK: return "返回键";
            case KeyEvent.KEYCODE_HOME: return "主页键";
            case KeyEvent.KEYCODE_SEARCH: return "搜索键";
            case KeyEvent.KEYCODE_CALL: return "电话键";
            case KeyEvent.KEYCODE_ENDCALL: return "挂断键";
            case KeyEvent.KEYCODE_VOLUME_UP: return "音量+";
            case KeyEvent.KEYCODE_VOLUME_DOWN: return "音量-";
            case KeyEvent.KEYCODE_MUTE: return "静音键";
            case KeyEvent.KEYCODE_MEDIA_RECORD: return "录音键";
            case 219: return "语音键";
            default: return "键 " + code + "（" + KeyEvent.keyCodeToString(code) + "）";
        }
    }

    public static String protoName(int p) {
        return p == 0 ? "标准媒体键" : (p == 1 ? "兼容（上下曲互换）" : "自定义广播");
    }

    public static String actionName(int a) {
        return a == 0 ? "播放/暂停" : (a == 1 ? "下一首" : "上一首");
    }
}
