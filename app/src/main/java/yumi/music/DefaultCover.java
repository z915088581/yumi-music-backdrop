package yumi.music;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

/**
 * 内置默认封面：歌单/歌曲/歌手无封面或加载失败时，按 key 哈希分配一张，
 * 比纯色"暂无封面"更美观。
 */
public class DefaultCover {

    public static final int COUNT = 20;

    /**
     * v231：默认封面解码结果缓存。以前每切一首无封面的歌就要 decodeResource 一张
     * 180dp 位图（约 500KB），连续播放几十首就是十几 MB 的一次性分配，
     * 和图标、圆角封面一起把 256MB 堆顶满（用户截图那条 OOM）。
     */
    private static final int CACHE_BYTES = 8 * 1024 * 1024;
    private static final android.util.LruCache<Integer, Bitmap> CACHE =
            new android.util.LruCache<Integer, Bitmap>(CACHE_BYTES) {
                @Override
                protected int sizeOf(Integer k, Bitmap b) {
                    if (b == null) return 0;
                    try {
                        return b.getRowBytes() * b.getHeight();
                    } catch (Throwable t) {
                        return 4;
                    }
                }
            };

    private static final int[] RES = {
            R.drawable.def_cover_0, R.drawable.def_cover_1, R.drawable.def_cover_2,
            R.drawable.def_cover_3, R.drawable.def_cover_4, R.drawable.def_cover_5,
            R.drawable.def_cover_6, R.drawable.def_cover_7, R.drawable.def_cover_8,
            R.drawable.def_cover_9, R.drawable.def_cover_10, R.drawable.def_cover_11,
            R.drawable.def_cover_12, R.drawable.def_cover_13, R.drawable.def_cover_14,
            R.drawable.def_cover_15, R.drawable.def_cover_16, R.drawable.def_cover_17,
            R.drawable.def_cover_18, R.drawable.def_cover_19
    };

    public static int indexFor(String key) {
        if (key == null) return 0;
        return (key.hashCode() & 0x7fffffff) % COUNT;
    }

    public static int resId(String key) {
        return RES[indexFor(key)];
    }

    /** 解码指定尺寸的默认封面（正方形，按 px 降采样） */
    public static Bitmap get(Context ctx, String key, int px) {
        int id = RES[indexFor(key)];
        int ck = id * 1000 + (px > 0 ? px : 1);
        Bitmap cached = CACHE.get(ck);
        if (cached != null) return cached;
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeResource(ctx.getResources(), id, o);
            int inSample = 1;
            int halfW = o.outWidth / 2, halfH = o.outHeight / 2;
            while ((halfW / inSample) >= px && (halfH / inSample) >= px) inSample *= 2;
            o.inSampleSize = inSample;
            o.inJustDecodeBounds = false;
            Bitmap b = BitmapFactory.decodeResource(ctx.getResources(), id, o);
            if (b != null) CACHE.put(ck, b);
            return b;
        } catch (Throwable t) {
            return null;
        }
    }
}
