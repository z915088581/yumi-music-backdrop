package yumi.music;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * v373：云同步本地基线。
 *
 * <p>只记录“上一次已经和云端对齐”的三类内容签名。当前本机内容与基线不同
 * 就说明本机有新改动，推云端；云端内容与基线不同且本机没改动，就拉到本机。
 * 这样收藏取消、最近播放清空、歌单删除/改名、歌单内歌曲增删都能同步，
 * 不会像旧版并集算法那样把已删除的内容又合并回来。</p>
 */
public class CloudSyncState {

    private static final String PREF_PREFIX = "yumi_cloud_state_";

    private final SharedPreferences sp;

    public CloudSyncState(Context ctx, String user) {
        String u = user == null ? "" : user.trim();
        sp = ctx.getSharedPreferences(PREF_PREFIX + u, Context.MODE_PRIVATE);
    }

    public String lastFav() {
        return sp.getString("last_fav", "");
    }

    public String lastRecent() {
        return sp.getString("last_recent", "");
    }

    public String lastPlaylist() {
        return sp.getString("last_playlist", "");
    }

    public boolean migrated() {
        return sp.getBoolean("migrated", false);
    }

    public void setLast(String fav, String recent, String playlist) {
        sp.edit()
                .putString("last_fav", fav == null ? "" : fav)
                .putString("last_recent", recent == null ? "" : recent)
                .putString("last_playlist", playlist == null ? "" : playlist)
                .apply();
    }

    public void setMigrated(boolean value) {
        sp.edit().putBoolean("migrated", value).apply();
    }

    public void reset() {
        sp.edit().clear().apply();
    }
}
