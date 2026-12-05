package yumi.music.store;

import org.json.JSONObject;

/**
 * v331：云端 UI 参数。
 * 只描述现有原生控件的排布/颜色/横幅/背景，不下发可执行代码。
 * 新增控件或新交互仍需要 App 版本。
 */
public class CloudUiConfig {
    public int columns = 0;
    public int coverDp = 0;
    public int hSpace = -1;
    public int vSpace = -1;
    public int titleSp = 0;

    /** v393：整套 MAC 风格标记；主界面会加窗口按钮/浅色面板。 */
    public boolean mac = false;

    /** "" 不覆盖 / none 关闭 / tape 内置磁带底 / custom 包内 bg.png */
    public String background = "";

    public String headerColor = "";
    public String headerBorder = "";
    public String panelColor = "";
    public String panelBorder = "";
    public String dockColor = "";
    public String dockBorder = "";

    public boolean bannerSet = false;
    public boolean bannerShow = false;
    public String bannerTitle = "";
    public String bannerSubtitle = "";
    public String bannerStyle = "tape";
    public boolean bannerWindow = true;
    public int bannerHeight = 58;

    public static CloudUiConfig parse(String json) {
        if (json == null || json.trim().length() == 0) return null;
        try {
            JSONObject o = new JSONObject(json);
            CloudUiConfig c = new CloudUiConfig();
            c.mac = o.optBoolean("mac", false);
            JSONObject grid = o.optJSONObject("grid");
            if (grid != null) {
                c.columns = grid.optInt("columns", 0);
                c.coverDp = grid.optInt("cover", 0);
                c.hSpace = grid.optInt("hspace", -1);
                c.vSpace = grid.optInt("vspace", -1);
                c.titleSp = grid.optInt("titleSize", 0);
            } else {
                c.columns = o.optInt("columns", 0);
                c.coverDp = o.optInt("cover", 0);
            }
            c.background = o.optString("background", "");

            JSONObject h = o.optJSONObject("header");
            if (h != null) {
                c.headerColor = h.optString("color", "");
                c.headerBorder = h.optString("border", "");
            }
            JSONObject p = o.optJSONObject("panel");
            if (p != null) {
                c.panelColor = p.optString("color", "");
                c.panelBorder = p.optString("border", "");
            }
            JSONObject d = o.optJSONObject("dock");
            if (d != null) {
                c.dockColor = d.optString("color", "");
                c.dockBorder = d.optString("border", "");
            }
            JSONObject b = o.optJSONObject("banner");
            if (b != null) {
                c.bannerSet = true;
                c.bannerShow = b.optBoolean("show", true);
                c.bannerTitle = b.optString("title", "YUMI TYPE II");
                c.bannerSubtitle = b.optString("subtitle", "HIGH FIDELITY  ·  TYPE II  ·  STEREO");
                c.bannerStyle = b.optString("style", "tape");
                c.bannerWindow = b.optBoolean("window", c.bannerStyle.equals("tape"));
                c.bannerHeight = Math.max(40, Math.min(92, b.optInt("height", 58)));
            }
            return c;
        } catch (Throwable t) {
            return null;
        }
    }
}
