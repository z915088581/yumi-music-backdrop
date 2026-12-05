package yumi.music.model;

/** v354：MV 条目（官方 personalized/mv 返回） */
public class MvItem {
    public long id;
    public String name;
    public String picUrl;
    public String artistName;
    public long duration;
    public long playCount;

    public MvItem(long id, String name, String picUrl, String artistName,
                  long duration, long playCount) {
        this.id = id;
        this.name = name;
        this.picUrl = picUrl;
        this.artistName = artistName;
        this.duration = duration;
        this.playCount = playCount;
    }

    public String durationText() {
        long sec = duration <= 0 ? 0 : duration / 1000;
        return String.format("%02d:%02d", sec / 60, sec % 60);
    }
}
