package yumi.music.store;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 歌单收藏：既支持云端歌单，也支持本机自建歌单，离线可用。 */
public class PlaylistFavStore {
    private static final String PREFS = "yumi_playlist_favs";
    private static final String KEY = "list";

    private final SharedPreferences sp;

    public PlaylistFavStore(Context c) {
        sp = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** 按收藏时间倒序，最近收藏的排前面。 */
    public List<JSONObject> all() {
        List<JSONObject> out = new ArrayList<JSONObject>();
        String raw = sp.getString(KEY, "");
        if (raw == null || raw.length() == 0) return out;
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) out.add(o);
            }
        } catch (Throwable ignored) { }
        return out;
    }

    public int count() {
        return all().size();
    }

    public boolean isCatalog(long id, String name) {
        for (JSONObject o : all()) {
            if (o.optInt("type", 1) != 1) continue;
            if (id > 0 && o.optLong("id", 0) == id) return true;
            if (id <= 0 && safe(name).equals(o.optString("name", ""))) return true;
        }
        return false;
    }

    public boolean isLocal(String name) {
        for (JSONObject o : all()) {
            if (o.optInt("type", 1) == 0 && safe(name).equals(o.optString("name", ""))) {
                return true;
            }
        }
        return false;
    }

    /** 云端歌单收藏/取消；返回 true 表示当前已收藏。 */
    public boolean toggleCatalog(long id, String name, String desc, String picUrl) {
        if (id <= 0 && safe(name).length() == 0) return false;
        if (isCatalog(id, name)) {
            removeCatalog(id, name);
            return false;
        }
        JSONObject o = new JSONObject();
        try {
            o.put("type", 1);
            o.put("id", id);
            o.put("name", safe(name));
            o.put("desc", safe(desc));
            o.put("pic", safe(picUrl));
            o.put("ts", System.currentTimeMillis());
        } catch (Throwable ignored) { }
        addFirst(o);
        return true;
    }

    /** 本机自建歌单收藏/取消；返回 true 表示当前已收藏。 */
    public boolean toggleLocal(String name) {
        if (safe(name).length() == 0) return false;
        if (isLocal(name)) {
            removeLocal(name);
            return false;
        }
        JSONObject o = new JSONObject();
        try {
            o.put("type", 0);
            o.put("id", 0);
            o.put("name", safe(name));
            o.put("desc", "我创建的歌单");
            o.put("pic", "");
            o.put("ts", System.currentTimeMillis());
        } catch (Throwable ignored) { }
        addFirst(o);
        return true;
    }

    public void removeCatalog(long id, String name) {
        List<JSONObject> list = all();
        List<JSONObject> out = new ArrayList<JSONObject>();
        for (JSONObject o : list) {
            if (o.optInt("type", 1) != 1) { out.add(o); continue; }
            boolean hit = id > 0 ? o.optLong("id", 0) == id
                    : safe(name).equals(o.optString("name", ""));
            if (!hit) out.add(o);
        }
        save(out);
    }

    public void removeLocal(String name) {
        List<JSONObject> list = all();
        List<JSONObject> out = new ArrayList<JSONObject>();
        for (JSONObject o : list) {
            if (o.optInt("type", 1) == 0 && safe(name).equals(o.optString("name", ""))) continue;
            out.add(o);
        }
        save(out);
    }

    private void addFirst(JSONObject o) {
        List<JSONObject> list = all();
        list.add(0, o);
        save(list);
    }

    private void save(List<JSONObject> list) {
        JSONArray arr = new JSONArray();
        for (JSONObject o : list) arr.put(o);
        sp.edit().putString(KEY, arr.toString()).apply();
    }

    private static String safe(String s) { return s == null ? "" : s; }
}
