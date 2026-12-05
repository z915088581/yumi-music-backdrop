package yumi.music.model;

/** 站内用户搜索结果（MIYO 名片）。 */
public class MiyoUser {
    public String id;
    public String nick;
    public String bio;
    public String prefs;
    public boolean bot;

    public MiyoUser(String id, String nick, String bio, String prefs, boolean bot) {
        this.id = id == null ? "" : id;
        this.nick = nick == null || nick.length() == 0 ? "音乐好友" : nick;
        this.bio = bio == null ? "" : bio;
        this.prefs = prefs == null ? "" : prefs;
        this.bot = bot;
    }
}
