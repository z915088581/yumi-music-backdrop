package yumi.music.model;

/** 歌单 / 电台卡片 */
public class CatalogItem {
    public long id;
    public String name;
    public String desc;
    public String picUrl;
    public int type; // 1=歌单 2=电台

    public CatalogItem(long id, String name, String desc, String picUrl, int type) {
        this.id = id;
        this.name = name;
        this.desc = desc;
        this.picUrl = picUrl;
        this.type = type;
    }
}
