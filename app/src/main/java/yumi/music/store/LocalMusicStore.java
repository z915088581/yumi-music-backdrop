package yumi.music.store;
import yumi.music.model.Song;

import android.os.Environment;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** 本地音乐扫描：U盘/内存卡/机身存储 常见挂载点递归扫音频文件（不读ID3，快） */
public class LocalMusicStore {

    private static final String[] EXT = {
            ".mp3", ".flac", ".wav", ".m4a", ".ogg", ".aac", ".ape", ".wma"
    };

    private static final String[] EXTRA_ROOTS = {
            "/mnt/usb_storage", "/mnt/usbhost", "/storage/usbhost1",
            "/mnt/media_rw", "/storage/emulated/0", "/mnt/internal_storage",
            "/mnt/external_sd", "/storage/sdcard1", "/mnt/sdcard"
    };

    /** 全盘扫描，返回歌曲列表（空表示无） */
    public static List<Song> scan() {
        List<Song> list = new ArrayList<Song>();
        String sd = "";
        try {
            sd = Environment.getExternalStorageDirectory().getAbsolutePath();
        } catch (Exception e) {
        }
        scanDir(new File(sd), list, 0);
        for (String r : EXTRA_ROOTS) {
            if (r.equals(sd)) continue;
            scanDir(new File(r), list, 0);
        }
        return list;
    }

    private static void scanDir(File dir, List<Song> out, int depth) {
        if (dir == null || !dir.exists() || !dir.isDirectory()) return;
        if (depth > 14) return;
        File[] fs = dir.listFiles();
        if (fs == null) return;
        for (File f : fs) {
            if (f.isDirectory()) {
                String n = f.getName();
                if (n.startsWith(".") || n.equalsIgnoreCase("Android")) continue;
                scanDir(f, out, depth + 1);
            } else {
                String n = f.getName().toLowerCase();
                for (String e : EXT) {
                    if (n.endsWith(e)) {
                        out.add(makeSong(f));
                        break;
                    }
                }
            }
        }
    }

    private static Song makeSong(File f) {
        Song s = new Song();
        s.localPath = f.getAbsolutePath();
        s.id = (long) (s.localPath.hashCode() & 0x7fffffff);
        String name = f.getName();
        int dot = name.lastIndexOf('.');
        if (dot > 0) name = name.substring(0, dot);
        name = name.replaceAll("^\\d+[\\s._-]+", ""); // 去掉 01- 序号前缀
        s.name = name;
        s.artist = "本地音乐";
        s.durationMs = 0;
        return s;
    }
}
