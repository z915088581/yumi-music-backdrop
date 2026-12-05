package yumi.music.store;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/** v435：关注的歌手（本地持久化，按关注时间倒序）。 */
public class ArtistFollowStore {

    private static final String PREFS = "yumi_artist_follow";
    private static final String KEY = "names";
    private final SharedPreferences sp;

    public ArtistFollowStore(Context c) {
        sp = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public boolean isFollowing(String name) {
        String n = clean(name);
        if (n.length() == 0) return false;
        return ("\u0001" + sp.getString(KEY, "") + "\u0001").indexOf("\u0001" + n + "\u0001") >= 0;
    }

    public boolean toggle(String name) {
        String n = clean(name);
        if (n.length() == 0) return false;
        List<String> list = all();
        if (list.contains(n)) {
            list.remove(n);
            save(list);
            return false;
        }
        list.add(0, n);
        while (list.size() > 200) list.remove(list.size() - 1);
        save(list);
        return true;
    }

    public List<String> all() {
        List<String> out = new ArrayList<String>();
        String raw = sp.getString(KEY, "");
        String[] arr = raw.split("\u0001");
        for (int i = 0; i < arr.length; i++) {
            String n = arr[i].trim();
            if (n.length() > 0 && !out.contains(n)) out.add(n);
        }
        return out;
    }

    private void save(List<String> list) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append('\u0001');
            sb.append(list.get(i));
        }
        sp.edit().putString(KEY, sb.toString()).apply();
    }

    private String clean(String s) {
        return s == null ? "" : s.trim();
    }
}
