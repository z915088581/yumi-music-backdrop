package yumi.music.store;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import yumi.music.model.Song;

/**
 * 按“听歌风格”重排推荐歌曲：
 * - 收藏歌曲的歌手权重最高
 * - 最近播放的歌手按时间衰减加权
 * - 同专辑/同歌手加分，并做少量轮换抖动，保证每次刷新顺序都有变化
 * - 同歌手最多连续占 2 个位置，避免整页都是一个人
 */
public final class RecommendRanker {

    private RecommendRanker() {
    }

    public static List<Song> rank(List<Song> base, List<Song> recent,
                                  List<Song> favorites, long salt,
                                  Set<Long> excludedIds) {
        if (base == null || base.isEmpty()) return new ArrayList<Song>();
        List<Song> copy = new ArrayList<Song>(base);
        boolean hasProfile = hasProfile(recent, favorites);
        boolean hasExcluded = excludedIds != null && !excludedIds.isEmpty();
        if (!hasProfile && !hasExcluded) return copy;

        Map<String, Integer> artistWeight = new HashMap<String, Integer>();
        Set<Long> favIds = new HashSet<Long>();
        Set<String> albums = new HashSet<String>();

        if (favorites != null) {
            for (Song s : favorites) {
                if (s == null) continue;
                favIds.add(s.id);
                addArtist(artistWeight, s.artist, 10);
                if (!isEmpty(s.album)) albums.add(norm(s.album));
            }
        }
        if (recent != null) {
            for (int i = 0; i < recent.size(); i++) {
                Song s = recent.get(i);
                if (s == null) continue;
                int w = Math.max(1, 8 - i / 5);
                addArtist(artistWeight, s.artist, w);
                if (i < 12 && !isEmpty(s.album)) albums.add(norm(s.album));
            }
        }

        List<Candidate> candidates = new ArrayList<Candidate>();
        for (int i = 0; i < copy.size(); i++) {
            Song s = copy.get(i);
            if (s == null) continue;
            // v435：推荐页不再重复推已收藏歌曲/已收藏歌单里的歌，只保留同风格候选。
            if (excludedIds != null && excludedIds.contains(s.id)) continue;
            int score = 0;
            if (albums.contains(norm(s.album))) score += 3;
            String[] keys = artistKeys(s.artist);
            for (String key : keys) {
                Integer w = artistWeight.get(key);
                if (w != null) score += Math.min(28, w * 3);
            }
            // 让同一分数段每次刷新也有轮换，而不是永远同一批霸屏
            long mixed = (s.id * 2654435761L) ^ (salt * 40503L);
            int jitter = (int) ((mixed >>> 16) & 0x7fffffff) % 11;
            score += jitter;
            candidates.add(new Candidate(s, score, i));
        }

        Collections.sort(candidates, new Comparator<Candidate>() {
            public int compare(Candidate a, Candidate b) {
                if (a.score != b.score) return b.score - a.score;
                return a.ord - b.ord;
            }
        });

        if (candidates.isEmpty()) {
            // 全部候选都被过滤时宁可回退到原榜，也不要把推荐页推成空白。
            return new ArrayList<Song>(base);
        }
        List<Song> out = new ArrayList<Song>();
        List<Candidate> deferred = new ArrayList<Candidate>();
        Map<String, Integer> usedArtists = new HashMap<String, Integer>();
        for (Candidate c : candidates) {
            String primary = primaryArtist(c.song.artist);
            Integer used = usedArtists.get(primary);
            int n = used == null ? 0 : used.intValue();
            if (n >= 2) {
                deferred.add(c);
            } else {
                out.add(c.song);
                usedArtists.put(primary, Integer.valueOf(n + 1));
            }
        }
        out.addAll(toSongs(deferred));

        // 同分段落内做一次有规律的相邻换位：每次刷新都能看见顺序变化，
        // 但只在排序相邻的两首之间交换，不会把冷门歌硬顶到最前面。
        int limit = Math.min(out.size(), 16);
        int offset = (int) (salt & 1L);
        for (int i = 1 + offset; i + 1 < limit; i += 2) {
            Collections.swap(out, i, i + 1);
        }
        return out;
    }

    private static List<Song> toSongs(List<Candidate> list) {
        List<Song> r = new ArrayList<Song>();
        for (Candidate c : list) r.add(c.song);
        return r;
    }

    private static boolean hasProfile(List<Song> recent, List<Song> favorites) {
        int n = 0;
        if (favorites != null) n += favorites.size();
        if (recent != null) n += recent.size();
        return n > 0;
    }

    private static void addArtist(Map<String, Integer> map, String artist, int weight) {
        for (String key : artistKeys(artist)) {
            Integer old = map.get(key);
            map.put(key, Integer.valueOf((old == null ? 0 : old.intValue()) + weight));
        }
    }

    private static String[] artistKeys(String artist) {
        if (isEmpty(artist)) return new String[0];
        String[] raw = artist.split("[/、,，&|]");
        List<String> keys = new ArrayList<String>();
        for (String s : raw) {
            String k = norm(s);
            if (k.length() > 0) keys.add(k);
        }
        return keys.toArray(new String[keys.size()]);
    }

    private static String primaryArtist(String artist) {
        String[] keys = artistKeys(artist);
        return keys.length == 0 ? "" : keys[0];
    }

    private static String norm(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.US);
    }

    private static boolean isEmpty(String s) {
        return s == null || s.trim().length() == 0;
    }

    private static final class Candidate {
        final Song song;
        final int score;
        final int ord;

        Candidate(Song song, int score, int ord) {
            this.song = song;
            this.score = score;
            this.ord = ord;
        }
    }
}
