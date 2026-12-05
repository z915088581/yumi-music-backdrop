package yumi.music.model;

/** 歌词行 */
public class Lyric {
    public long time;   // 毫秒
    public String text;
    public String trans = ""; // 翻译

    public Lyric(long time, String text) {
        this.time = time;
        this.text = text;
    }
}
