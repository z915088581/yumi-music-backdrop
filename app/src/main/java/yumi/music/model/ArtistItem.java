package yumi.music.model;

/** 歌手条目 */
public class ArtistItem {
    public long id;
    public String name;
    public String picUrl;
    public int albumSize;
    public int musicSize;

    public ArtistItem(long id, String name, String picUrl, int albumSize, int musicSize) {
        this.id = id;
        this.name = name;
        this.picUrl = picUrl;
        this.albumSize = albumSize;
        this.musicSize = musicSize;
    }
}
