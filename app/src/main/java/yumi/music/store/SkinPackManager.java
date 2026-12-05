package yumi.music.store;

import yumi.music.Api;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * 在线皮肤商店数据与安装器。
 * 商店目录是一份 JSON：{"items":[{id,type,name,author,desc,version,preview,zip,index,builtin}]}。
 * 目录拉取失败时自动用内置清单，保证无网也能看/应用已内置皮肤。
 */
public class SkinPackManager {

    /** v437：在线目录改由与主题包同源的 Pages 提供，避开部分移动网络对免费 JSON 桶的 404。 */
    public static final String CATALOG_URL =
            Api.BASE + "/theme/catalog_app.json";
    /** 旧免费 JSON 桶兜底；两份目录内容一致。 */
    public static final String CATALOG_URL_ALT =
            "https://json.extendsclass.com/bin/daebeac";
    /** 云端主题资源根目录，和 Pages 静态资源同源。 */
    public static final String CLOUD_BASE =
            Api.BASE + "/theme/";

    public static final String T_UI = "ui_style";
    public static final String T_PLAY = "play_style";
    /** 播放页封面样式：旋转唱片/静态圆唱片/正方形/圆角正方 */
    public static final String T_COVER = "cover_style";
    public static final String T_HOME = "home_icon";
    public static final String T_BRAND_FONT = "yumi_font";
    public static final String T_GLOBAL_FONT = "global_font";
    public static final String T_SPLASH = "splash";
    public static final String T_APP_ICON = "app_icon";
    /** v360：背景壁纸，应用到 SkinStore 的自定义背景文件。 */
    public static final String T_BACKGROUND = "background";
    /** v366：预设毛玻璃底图，全部云端下载；无内置图。 */
    public static final String T_GLASS = "glass_bg";
    /** v328：云配色（强调色），pack.json 里带 color=#RRGGBB */
    public static final String T_COLOR = "color_theme";
    /** v393：整套主题，一次应用 UI/播放页/唱片/字体/小房子/启动图/配色。 */
    public static final String T_SUITE = "suite";

    public static class Item {
        public String id = "";
        public String type = "";
        public String name = "";
        public String author = "YUMI";
        public String desc = "";
        public String version = "";
        public String preview = "";
        public String zip = "";
        public int index = 0;
        public boolean builtin = false;
        public String asset = "";
        /** v360：背景壁纸二级分类 */
        public String sub = "";
        /** v328：配色包的主色，形如 #RRGGBB */
        public String color = "";
        /** v331：云端 UI 参数 JSON；仅 ui_style 使用 */
        public String uiConfig = "";
        /** v425：云端唱片/播放页参数 JSON；theme.kind=cover/play */
        public String themeConfig = "";
    }

    public interface Callback {
        void onDone(String message);
        void onError(String message);
    }

    private static boolean dirty = false;
    private static volatile List<Item> cache;
    private static final String APPLIED_PREFS = "yumi_skin_applied";

    public static void markDirty() { dirty = true; }

    /** 记录某类主题当前应用的条目 ID，商店用它显示「正在使用」。 */
    public static void markApplied(Context c, Item it) {
        if (c == null || it == null || it.type == null || it.type.length() == 0) return;
        try {
            c.getSharedPreferences(APPLIED_PREFS, Context.MODE_PRIVATE).edit()
                    .putString(it.type, it.id).apply();
        } catch (Throwable ignored) { }
    }

    public static String appliedId(Context c, String type) {
        if (c == null || type == null) return "";
        try {
            return c.getSharedPreferences(APPLIED_PREFS, Context.MODE_PRIVATE)
                    .getString(type, "");
        } catch (Throwable t) {
            return "";
        }
    }

    public static boolean consumeDirty() {
        boolean d = dirty;
        dirty = false;
        return d;
    }

    /**
     * v365：这七类资源只保留一个内置默认，其余一律走云端下载。
     * 默认项离线可用；非默认项必须先在主题中心下载，避免“看着是内置、点了又没资源”的错位。
     */
    public static boolean isCloudType(String type) {
        return T_UI.equals(type) || T_PLAY.equals(type) || T_COVER.equals(type)
                || T_HOME.equals(type) || T_BRAND_FONT.equals(type)
                || T_APP_ICON.equals(type) || T_BACKGROUND.equals(type)
                || T_GLASS.equals(type) || T_SUITE.equals(type);
    }

    public static String defaultId(String type) {
        if (T_UI.equals(type)) return "ui_0";
        if (T_PLAY.equals(type)) return "play_0";
        if (T_COVER.equals(type)) return "cover_0";
        if (T_HOME.equals(type)) return "home_0";
        if (T_BRAND_FONT.equals(type)) return "font_0";
        if (T_APP_ICON.equals(type)) return "icon_default";
        if (T_BACKGROUND.equals(type)) return "bg_01";
        return "";
    }

    /** v390：封面样式默认是否旋转；静态圆盘 3、方封面 1/2/8 固定静止。 */
    public static boolean defaultCoverSpin(int index) {
        return index == 0 || index == 4 || index == 5 || index == 6
                || index == 7 || index == 11 || index == 13;
    }

    public static boolean isDefault(Item it) {
        return it != null && isCloudType(it.type) && defaultId(it.type).equals(it.id);
    }

    public static boolean isCloud(Item it) {
        return it != null && isCloudType(it.type) && !isDefault(it) && !it.builtin;
    }

    private static File downloadMarker(Context c, Item it) {
        return new File(new File(c.getFilesDir(), "skin_packs/" + safe(it.id)), ".downloaded");
    }

    /** 默认项永远可用；云端项必须下载完成并落盘。 */
    public static boolean isDownloaded(Context c, Item it) {
        if (c == null || it == null) return false;
        if (!isCloud(it) || isDefault(it)) return true;
        return hasPack(c, it);
    }

    /** 是否有已完成的云端包落盘（内置默认不创建 marker）。 */
    public static boolean hasPack(Context c, Item it) {
        if (c == null || it == null) return false;
        try {
            File marker = downloadMarker(c, it);
            return marker.exists() && marker.length() >= 0;
        } catch (Throwable t) {
            return false;
        }
    }

    public static void markDownloaded(Context c, Item it) {
        if (c == null || it == null) return;
        try {
            File marker = downloadMarker(c, it);
            File dir = marker.getParentFile();
            if (dir != null) dir.mkdirs();
            if (!marker.exists()) marker.createNewFile();
        } catch (Throwable ignored) { }
    }

    /**
     * v365：老用户当前正在用的非默认资源，升级后先视为“已下载”，
     * 保证升级不把现有主题强行打回默认；之后换主题仍必须走云端下载。
     */
    public static void migrateLegacyApplied(Context c) {
        if (c == null) return;
        try {
            android.content.SharedPreferences sp = c.getSharedPreferences(APPLIED_PREFS, Context.MODE_PRIVATE);
            if (sp.getBoolean("migrated_v365", false)) return;
            sp.edit().putBoolean("migrated_v365", true).apply();
            String[] ids = new String[] {
                    "ui_" + (new UiStyleStore(c).get()),
                    "play_" + (new SkinStore(c).getPlayStyle()),
                    "cover_" + (new SkinStore(c).getCoverStyle()),
                    "home_" + (new HomeIconStore(c).get()),
                    "font_" + (new BrandFontStore(c).get())
            };
            int icon = LauncherIconManager.get(c);
            String iconId = icon <= 0 ? "icon_default" : new String[]{
                    "", "icon_amber", "icon_mint", "icon_violet", "icon_ice",
                    "icon_coral", "icon_gold", "icon_silver"}[Math.min(icon, 7)];
            SkinStore ss = new SkinStore(c);
            if (ss.isCustomBg()) {
                String bgId = ss.getCustomBgId();
                if (bgId != null && bgId.length() > 0 && !"bg_01".equals(bgId)) ids = append(ids, bgId);
            }
            ids = append(ids, iconId);
            for (String id : ids) {
                Item it = findBuiltin(id);
                if (it != null && isCloud(it)) markDownloaded(c, it);
            }
        } catch (Throwable ignored) { }
    }

    private static String[] append(String[] a, String s) {
        String[] out = new String[a.length + 1];
        System.arraycopy(a, 0, out, 0, a.length);
        out[a.length] = s;
        return out;
    }

    public static Item findBuiltin(String id) {
        for (Item it : builtinCatalog()) {
            if (it != null && id != null && id.equals(it.id)) return it;
        }
        return null;
    }

    /** 只查已经加载到内存的在线目录，不触发网络请求；用于播放页风格卡判断是否可下载。 */
    public static Item findCached(String id) {
        if (cache == null || id == null) return null;
        for (Item it : cache) {
            if (it != null && id.equals(it.id)) return it;
        }
        return null;
    }

    public static List<Item> catalog(Context c) {
        if (cache != null && cache.size() > 0) return cache;
        List<Item> remote = fetchCatalog();
        if (remote != null && remote.size() > 0) {
            // v350：远端目录里还没有胶片条目时，把内置条目补进去，旧缓存也能看到新主题。
            cache = mergeBuiltin(remote);
            return cache;
        }
        cache = storeBuiltinCatalog();
        return cache;
    }

    public static List<Item> refresh(Context c) {
        List<Item> old = cache;
        List<Item> remote = fetchCatalog();
        if (remote != null && remote.size() > 0) cache = mergeBuiltin(remote);
        else cache = (old != null && old.size() > 0) ? old : storeBuiltinCatalog();
        return cache;
    }

    private static List<Item> fetchCatalog() {
        List<Item> first = fetchCatalog(CATALOG_URL);
        if (first != null && first.size() > 0) return first;
        return fetchCatalog(CATALOG_URL_ALT);
    }

    private static List<Item> fetchCatalog(String baseUrl) {
        HttpURLConnection conn = null;
        InputStream in = null;
        try {
            URL u = new URL(baseUrl + (baseUrl.contains("?") ? "&" : "?") + "t=" + System.currentTimeMillis());
            conn = (HttpURLConnection) u.openConnection();
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(8000);
            conn.setRequestMethod("GET");
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("Accept-Encoding", "identity");
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) return null;
            in = conn.getInputStream();
            String json = readAll(in);
            return parse(json);
        } catch (Throwable t) {
            return null;
        } finally {
            try { if (in != null) in.close(); } catch (Throwable ignored) { }
            try { if (conn != null) conn.disconnect(); } catch (Throwable ignored) { }
        }
    }

    /** 远端目录 + 缺的内置条目（尤其 v350 胶片样式），避免在线目录不更新时商店看不到。 */
    private static List<Item> mergeBuiltin(List<Item> remote) {
        if (remote == null || remote.isEmpty()) return storeBuiltinCatalog();
        List<Item> base = storeBuiltinCatalog();
        int coverPos = 0;
        // v424：远端缺的内置条目插到同类型最前，新风格进商店就能看到，不会被旧条目压到末尾。
        java.util.HashMap<String, Integer> addedByType = new java.util.HashMap<String, Integer>();
        for (Item b : base) {
            boolean exists = false;
            for (Item r : remote) {
                if (r.id != null && r.id.equals(b.id)) { exists = true; break; }
            }
            if (exists) continue;
            if (T_COVER.equals(b.type)) {
                remote.add(coverPos++, b);
                continue;
            }
            int firstSame = -1;
            for (int i = 0; i < remote.size(); i++) {
                Item r = remote.get(i);
                if (r != null && b.type != null && b.type.equals(r.type)) { firstSame = i; break; }
            }
            Integer added = addedByType.get(b.type);
            int offset = added == null ? 0 : added.intValue();
            if (firstSame >= 0) remote.add(firstSame + offset, b);
            else remote.add(b);
            addedByType.put(b.type, offset + 1);
        }
        return remote;
    }

    private static String readAll(InputStream in) throws Exception {
        byte[] buf = new byte[4096];
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        return new String(out.toByteArray(), "UTF-8");
    }

    /** 免费清单托管会在 JSON 后追加广告 HTML，按括号配对截第一个对象。 */
    private static String extractFirstObject(String s) {
        int start = s.indexOf('{');
        if (start < 0) return null;
        int depth = 0;
        boolean inStr = false;
        boolean esc = false;
        for (int i = start; i < s.length(); i++) {
            char c = s.charAt(i);
            if (inStr) {
                if (esc) esc = false;
                else if (c == '\\') esc = true;
                else if (c == '"') inStr = false;
            } else {
                if (c == '"') inStr = true;
                else if (c == '{') depth++;
                else if (c == '}') {
                    depth--;
                    if (depth == 0) return s.substring(start, i + 1);
                }
            }
        }
        return null;
    }

    private static List<Item> parse(String raw) {
        try {
            String json = extractFirstObject(raw);
            if (json == null) return null;
            JSONObject root = new JSONObject(json);
            // v361：兼容新的接口信封 {"code":0,"data":{"items":[...]}}，方便以后由服务端直接下发。
            JSONObject envelope = root.optJSONObject("data");
            if (envelope != null
                    && (envelope.optJSONArray("items_v426") != null
                    || envelope.optJSONArray("items_v426_new") != null
                    || envelope.optJSONArray("items_v425") != null
                    || envelope.optJSONArray("items_v425_new") != null
                    || envelope.optJSONArray("items_v424") != null
                    || envelope.optJSONArray("items") != null)) root = envelope;
            // v425：优先读 items_v425；v424 只认 items_v424，v423 只认 items。
            // 三代目录隔离，旧客户端永远看不到自己不认识的条目。
            // 免费清单托管单次 PUT 有体积上限，v425 允许只下发 items_v425_new
            // 的增量条目，客户端接到后拼在 items_v424 前面，避免整份 156 条超限。
            // v426：优先读 items_v426；没有整份时读 items_v426_new + items_v425。
            // v425 客户端不会认识 v426 条目，所以 v426 必须另开目录；旧端继续读 v425。
            JSONArray arr = root.optJSONArray("items_v426");
            if (arr == null) {
                JSONArray add426 = root.optJSONArray("items_v426_new");
                JSONArray base425 = root.optJSONArray("items_v425");
                if (add426 != null) {
                    arr = new JSONArray();
                    for (int i = 0; i < add426.length(); i++) arr.put(add426.get(i));
                    if (base425 != null) {
                        for (int i = 0; i < base425.length(); i++) arr.put(base425.get(i));
                    } else {
                        // 线上目前只有 v425 增量，v426 必须把它拼回来，不能只显示 2 条新主题。
                        JSONArray add425 = root.optJSONArray("items_v425_new");
                        JSONArray base424 = root.optJSONArray("items_v424");
                        if (add425 != null) {
                            for (int i = 0; i < add425.length(); i++) arr.put(add425.get(i));
                        }
                        if (base424 != null) {
                            for (int i = 0; i < base424.length(); i++) arr.put(base424.get(i));
                        }
                    }
                }
            }
            if (arr == null) {
                // v425：兼容 items_v425_new + items_v424 的增量目录。
                JSONArray add = root.optJSONArray("items_v425_new");
                JSONArray base = root.optJSONArray("items_v424");
                if (base != null) {
                    arr = new JSONArray();
                    if (add != null) {
                        for (int i = 0; i < add.length(); i++) arr.put(add.get(i));
                    }
                    for (int i = 0; i < base.length(); i++) arr.put(base.get(i));
                } else {
                    arr = add;
                }
            }
            if (arr == null) arr = root.optJSONArray("items");
            if (arr == null) return null;
            List<Item> list = new ArrayList<Item>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Item it = new Item();
                it.id = o.optString("id", "");
                it.type = o.optString("type", "");
                it.name = o.optString("name", "");
                it.author = o.optString("author", "YUMI");
                it.desc = o.optString("desc", "");
                it.version = o.optString("version", "");
                it.preview = o.optString("preview", "");
                if (it.preview.length() == 0) it.preview = o.optString("previewUrl",
                        o.optString("preview_url", o.optString("cover", "")));
                it.zip = o.optString("zip", "");
                if (it.zip.length() == 0) it.zip = o.optString("download",
                        o.optString("downloadUrl", o.optString("url", "")));
                it.index = o.optInt("index", 0);
                it.asset = o.optString("asset", "");
                it.sub = o.optString("sub", "");
                it.color = o.optString("color", "");
                Object ui = o.opt("ui");
                if (ui instanceof JSONObject) it.uiConfig = ((JSONObject) ui).toString();
                else it.uiConfig = o.optString("ui", "");
                Object theme = o.opt("theme");
                if (theme instanceof JSONObject) it.themeConfig = ((JSONObject) theme).toString();
                else it.themeConfig = o.optString("theme", "");
                it.builtin = o.optBoolean("builtin", false);
                // v427：包内置主题只保留 iPhone 整套；旧目录里 builtin=true 的散件全部过滤，
                // 其余主题继续走云端条目（builtin=false）。
                if (it.builtin && !"suite_iphone".equals(it.id)) continue;
                if ("cover_3".equals(it.id)) continue; // v355：圆形唱片只保留一张，静态/动态由同卡切换
                if (it.id.length() > 0 && it.type.length() > 0 && it.name.length() > 0) list.add(it);
            }
            return list;
        } catch (Throwable t) {
            return null;
        }
    }

    public static List<Item> builtinCatalog() {
        List<Item> list = new ArrayList<Item>();
        // v393：主题中心「套装」栏目；MAC 整套只从这里一键应用，拆散的单项不再铺到各分类。
        Item macSuite = item("suite_mac", T_SUITE, "MAC 整套",
                "macOS Sonoma 整套：同一主题四种外观，浅色 Finder / 深色 Sonoma / 玻璃透景 / 极简 Studio，侧栏「外观」随时切换。",
                "store_preview_suite_mac", 0, true);
        macSuite.author = "YUMI";
        macSuite.version = "2.1";
        list.add(macSuite);
        // v395：iPhone / iOS 浅色整套；和 MAC 一样只从套装栏一键应用。
        Item iphoneSuite = item("suite_iphone", T_SUITE, "iPhone 整套",
                "iOS 浅色桌面 + 白色音乐卡片 + 圆角封面 + SF 字体 + 锁屏启动 + 系统蓝，一次应用",
                "store_preview_suite_iphone", 0, true);
        iphoneSuite.author = "YUMI";
        list.add(iphoneSuite);
        list.add(item("ui_0", T_UI, "卡片墙", "大卡网格，经典首页", "ui_prev_card_big", 0, true));
        list.add(item("ui_1", T_UI, "顶部横条", "顶栏横向播放条，内容紧凑", "ui_prev_topbar_big", 1, true));
        list.add(item("ui_2", T_UI, "内容优先", "小卡密排，优先展示内容", "ui_prev_priority_big", 2, true));
        list.add(item("ui_3", T_UI, "竖导航", "左侧竖栏导航，内容右移", "ui_prev_side_big", 3, true));
        list.add(item("ui_4", T_UI, "列表流", "单列列表流，快速扫歌", "ui_prev_list_big", 4, true));
        list.add(item("ui_5", T_UI, "磁贴", "磁贴式快捷入口", "ui_prev_tile_big", 5, true));
        list.add(item("ui_6", T_UI, "双栏分屏", "左右双栏，内容分屏", "ui_prev_duo_big", 6, true));
        list.add(item("ui_7", T_UI, "顶部大图", "顶部大图焦点，信息优先", "ui_prev_bigbar_big", 7, true));
        list.add(item("ui_8", T_UI, "底部播放条", "底部通栏播放条", "ui_prev_bottom_big", 8, true));
        list.add(item("ui_9", T_UI, "右侧播放栏", "播放区贴右竖排，内容让位", "ui_prev_rightdock_big", 9, true));
        list.add(item("ui_10", T_UI, "左侧播放栏", "播放区贴左竖排，内容右移", "ui_prev_leftdock_big", 10, true));
        // v330：磁带同风格 UI（米白磁带标签 + 双卷轴 + 深色磁带舱）
        list.add(item("ui_11", T_UI, "磁带舱", "磁带标签、双卷轴与传输条，整页磁带机氛围", "ui_prev_tape_big", 11, true));
        // v424：三套独立配色/密度 UI，配置只覆盖现有控件的颜色与网格，不执行云端代码。
        Item ui15 = item("ui_15", T_UI, "深空蓝", "深蓝冷调顶栏 + 4 列密排卡片 + 夜间信号横幅",
                "ui_prev_space_big", 15, true);
        ui15.uiConfig = "{\"grid\":{\"columns\":4,\"cover\":132,\"hspace\":12,\"vspace\":10,\"titleSize\":28},"
                + "\"background\":\"none\","
                + "\"header\":{\"color\":\"#08111E\",\"border\":\"#1D4ED8\"},"
                + "\"panel\":{\"color\":\"#0B1524\",\"border\":\"#24406B\"},"
                + "\"dock\":{\"color\":\"#08111E\",\"border\":\"#2C5AA8\"},"
                + "\"banner\":{\"show\":true,\"style\":\"plain\",\"window\":false,\"height\":46,"
                + "\"title\":\"DEEP SPACE\",\"subtitle\":\"YUMI NIGHT SIGNAL  ·  24BIT\"}}";
        list.add(ui15);
        Item ui16 = item("ui_16", T_UI, "暖砂琥珀", "暖棕面板 + 3 列宽卡 + 模拟磁带横幅",
                "ui_prev_sand_big", 16, true);
        ui16.uiConfig = "{\"grid\":{\"columns\":3,\"cover\":158,\"hspace\":14,\"vspace\":14,\"titleSize\":26},"
                + "\"background\":\"none\","
                + "\"header\":{\"color\":\"#2A2016\",\"border\":\"#7A5A34\"},"
                + "\"panel\":{\"color\":\"#241B13\",\"border\":\"#4E3A25\"},"
                + "\"dock\":{\"color\":\"#1D1610\",\"border\":\"#6B4E2E\"},"
                + "\"banner\":{\"show\":true,\"style\":\"plain\",\"window\":true,\"height\":50,"
                + "\"title\":\"WARM SAND\",\"subtitle\":\"ANALOG WARMTH  ·  TYPE II\"}}";
        list.add(ui16);
        Item ui17 = item("ui_17", T_UI, "霓虹玻璃", "青色霓虹描边 + 4 列高密度卡片 + 赛博电台横幅",
                "ui_prev_neon_big", 17, true);
        ui17.uiConfig = "{\"grid\":{\"columns\":4,\"cover\":126,\"hspace\":10,\"vspace\":10,\"titleSize\":25},"
                + "\"background\":\"none\","
                + "\"header\":{\"color\":\"#CC071018\",\"border\":\"#00E5FF\"},"
                + "\"panel\":{\"color\":\"#B3071118\",\"border\":\"#1E6F7A\"},"
                + "\"dock\":{\"color\":\"#CC061018\",\"border\":\"#00B8D4\"},"
                + "\"banner\":{\"show\":true,\"style\":\"plain\",\"window\":false,\"height\":54,"
                + "\"title\":\"NEON NIGHT\",\"subtitle\":\"CYBER RADIO  ·  24BIT\"}}";
        list.add(ui17);
        // v393：整套 MAC（窗口 UI / 音乐播放页 / 圆角玻璃封面 / Finder 房 / Inter 字体 / MAC 启动 / 系统蓝）
        Item macUi = item("ui_13", T_UI, "MAC 桌面", "macOS 浅色窗口、红黄绿按钮、系统蓝", "ui_prev_side_big", 13, true);
        macUi.uiConfig = yumi.music.MacTheme.CONFIG;
        list.add(macUi);
        list.add(item("play_8", T_PLAY, "MAC 音乐", "深色音乐面板 + 左侧队列 + 圆角封面", "play_style_mac", 8, true));
        list.add(item("cover_9", T_COVER, "MAC 圆角玻璃", "圆角方卡 + 细白边 + 玻璃高光", "cover_style_mac", 9, true));
        list.add(item("home_6", T_HOME, "Finder 房", "Finder 窗口轮廓 + 小房子", "store_preview_home_5", 6, true));
        list.add(item("font_12", T_BRAND_FONT, "YUMI · MAC SF", "Inter 700，近似 SF 的开源替代", "store_preview_font_6", 12, true));
        list.add(item("splash_7", T_SPLASH, "MAC 全屏", "浅色桌面铺满 + 红黄绿按钮 + 全宽声波", "store_preview_splash_7", 7, true));
        // v395：iPhone 整套拆散件，只用于落库；商店各分类里隐藏。
        Item iphoneUi = item("ui_14", T_UI, "iPhone 音乐", "iOS 浅色标题栏、圆角卡片、系统蓝", "ui_prev_side_big", 14, true);
        iphoneUi.uiConfig = yumi.music.IphoneTheme.CONFIG;
        list.add(iphoneUi);
        list.add(item("play_9", T_PLAY, "iPhone 播放", "白色播放页 + 圆角封面 + 浅色歌词", "play_style_minimal", 9, true));
        list.add(item("cover_10", T_COVER, "iPhone 圆角", "iOS 圆角方卡 + 系统蓝细边", "cover_style_rounded", 10, true));
        list.add(item("home_7", T_HOME, "iPhone 房", "SF Symbols 风格实心小房子", "store_preview_home_5", 7, true));
        list.add(item("font_13", T_BRAND_FONT, "YUMI · iPhone SF", "SF 风格 Inter 700，IOS 字标", "store_preview_font_6", 13, true));
        list.add(item("splash_8", T_SPLASH, "iPhone 锁屏", "纯黑锁屏 + 9:41 + 白 YUMI + 系统蓝", "store_preview_splash_8", 8, true));
        // v352：播放页封面唱片样式，独立分类；四种可切换。
        list.add(item("cover_0", T_COVER, "旋转唱片", "播放中黑胶盘持续旋转，中央保留专辑封面", "cover_style_spin", 0, true));
        list.add(item("cover_1", T_COVER, "正方形", "专辑封面保持正方形，静止不旋转", "cover_style_square", 1, true));
        list.add(item("cover_2", T_COVER, "圆角正方", "正方形封面带圆角，静止不旋转", "cover_style_rounded", 2, true));
        list.add(item("cover_4", T_COVER, "CD 光盘", "银色盘面 + 彩虹反光，可静可转", "cover_style_cd", 4, true));
        list.add(item("cover_5", T_COVER, "银环黑胶", "银色外环黑胶，冷调夜间", "cover_style_silver", 5, true));
        list.add(item("cover_6", T_COVER, "金环黑胶", "暖金外环黑胶，琥珀氛围", "cover_style_gold", 6, true));
        list.add(item("cover_7", T_COVER, "圆形封面", "封面裁成纯圆，无黑胶纹", "cover_style_circle", 7, true));
        list.add(item("cover_8", T_COVER, "方框封面", "方形封面 + 主题色描边", "cover_style_frame", 8, true));
        // v424：四种新唱片样式；蓝光/双环可转，磨砂玻璃/宝丽来固定。
        list.add(item("cover_11", T_COVER, "蓝光黑胶", "冷调蓝黑盘体 + 双层青蓝外环，夜间冷光", "cover_style_blue", 11, true));
        list.add(item("cover_12", T_COVER, "磨砂玻璃", "圆角方卡 + 半透白雾面 + 双层白边", "cover_style_glass", 12, true));
        list.add(item("cover_13", T_COVER, "双环黑胶", "黑胶外叠两道主题色细环，发烧唱机标识", "cover_style_double", 13, true));
        list.add(item("cover_14", T_COVER, "宝丽来", "白色相纸框 + 底部手写留白，固定不转", "cover_style_polaroid", 14, true));
        list.add(item("play_0", T_PLAY, "三栏歌词", "封面 / 歌词 / 队列三栏并列", "play_style_three", 0, true));
        list.add(item("play_1", T_PLAY, "全屏封面", "整屏专辑封面 + 右侧常驻队列", "play_style_full", 1, true));
        list.add(item("play_2", T_PLAY, "封面按钮", "大按钮直接压在专辑封面上", "play_style_cover", 2, true));
        list.add(item("play_3", T_PLAY, "左队列巨幕", "左侧队列 + 中间大封面 + 右侧大歌词", "play_style_big", 3, true));
        list.add(item("play_4", T_PLAY, "沉浸歌词", "无封面，全屏大字歌词 + 压暗背景", "play_style_immersive", 4, true));
        list.add(item("play_5", T_PLAY, "海报居中", "封面居中在上，歌词在下方", "play_style_minimal", 5, true));
        list.add(item("play_6", T_PLAY, "磁带本体", "整页象牙白磁带，双卷同向旋转，六键纯图标", "play_style_tape", 6, true));
        // v424：三套复合播放页：底层版式 + 独立色调，应用后落对应 SkinStore index。
        list.add(item("play_10", T_PLAY, "唱机暖光", "左队列巨幕 + 琥珀暖光底 + 大封面大歌词", "play_style_warm", 10, true));
        list.add(item("play_11", T_PLAY, "深夜电台", "海报居中式 + 纯黑背景 + 无队列，专注歌词", "play_style_radio", 11, true));
        list.add(item("play_12", T_PLAY, "霓虹幕布", "全屏封面 + 深紫青霓虹底 + 右侧队列", "play_style_neon", 12, true));
        list.add(item("home_0", T_HOME, "线条房", "线条描边小房子", "store_preview_home_0", 0, true));
        list.add(item("home_1", T_HOME, "细线房", "细线描边小房子", "store_preview_home_1", 1, true));
        list.add(item("home_2", T_HOME, "实心檐口", "实心檐口小房子", "store_preview_home_2", 2, true));
        list.add(item("home_3", T_HOME, "实心坡顶", "实心坡顶小房子", "store_preview_home_3", 3, true));
        list.add(item("home_4", T_HOME, "圆角轮廓", "圆角轮廓小房子", "store_preview_home_4", 4, true));
        list.add(item("home_5", T_HOME, "极简方框", "极简方框小房子", "store_preview_home_5", 5, true));
        list.add(item("font_0", T_BRAND_FONT, "YUMI · 默认", "系统粗体", "store_preview_font_0", 0, true));
        list.add(item("font_1", T_BRAND_FONT, "YUMI · 超窄", "Bebas Neue 超窄", "store_preview_font_1", 1, true));
        list.add(item("font_2", T_BRAND_FONT, "YUMI · 科技", "Orbitron 科技", "store_preview_font_2", 2, true));
        list.add(item("font_3", T_BRAND_FONT, "YUMI · 复古", "Audiowide 复古", "store_preview_font_3", 3, true));
        list.add(item("font_4", T_BRAND_FONT, "YUMI · 仪表", "Rajdhani 仪表", "store_preview_font_4", 4, true));
        list.add(item("font_5", T_BRAND_FONT, "YUMI · 古典", "Cinzel 古典衬线", "store_preview_font_5", 5, true));
        list.add(item("font_6", T_BRAND_FONT, "YUMI · 几何", "Montserrat 几何", "store_preview_font_6", 6, true));
        list.add(item("font_7", T_BRAND_FONT, "YUMI · 圆润", "Poppins 圆润", "store_preview_font_7", 7, true));
        list.add(item("font_8", T_BRAND_FONT, "YUMI · 几何斜", "Montserrat Italic", "store_preview_font_8", 8, true));
        list.add(item("font_9", T_BRAND_FONT, "YUMI · 圆润斜", "Poppins Italic", "store_preview_font_9", 9, true));
        list.add(item("font_10", T_BRAND_FONT, "YUMI · 超窄斜", "Bebas Italic", "store_preview_font_10", 10, true));
        list.add(item("font_11", T_BRAND_FONT, "YUMI · 科技斜", "Orbitron Italic", "store_preview_font_11", 11, true));
        Item global_montserrat = item("global_montserrat", T_GLOBAL_FONT, "全局 · Montserrat", "全局 Latin 无衬线，含中文回退", "store_preview_global_montserrat", 0, true);
        global_montserrat.asset = "fonts/montserrat.ttf";
        list.add(global_montserrat);
        list.add(item("global_default", T_GLOBAL_FONT, "全局 · 默认", "恢复系统默认字体", "store_preview_global_default", -1, true));
        list.add(item("splash_0", T_SPLASH, "呼吸环", "深色底 + 呼吸圆环 + 音符", "store_preview_splash_0", 0, true));
        list.add(item("splash_1", T_SPLASH, "声波", "26 根声波柱实时起伏", "store_preview_splash_1", 1, true));
        list.add(item("splash_2", T_SPLASH, "唱片", "黑胶唱片旋转启动", "store_preview_splash_2", 2, true));
        list.add(item("splash_3", T_SPLASH, "极简文字", "大字 YUMI，无进度条", "store_preview_splash_3", 3, true));
        list.add(item("splash_4", T_SPLASH, "轨道呼吸", "三层轨道环 + 绕行光点", "store_preview_splash_4", 4, true));
        list.add(item("splash_5", T_SPLASH, "环形频谱", "48 根径向声波随节奏脉冲", "store_preview_splash_5", 5, true));
        list.add(item("splash_6", T_SPLASH, "磁带卡座", "双卷轴转动 + 磁带舱底噪", "store_preview_splash_6", 6, true));
        list.add(item("icon_default", T_APP_ICON, "YUMI · 品牌青", "默认 YUMI MUSIC 青绿图标", "store_preview_icon_default", 0, true));
        list.add(item("icon_amber", T_APP_ICON, "黑胶 · 琥珀", "琥珀金外环，暖色桌面更醒目", "store_preview_icon_amber", 1, true));
        list.add(item("icon_mint", T_APP_ICON, "黑胶 · 薄荷", "薄荷绿外环，清爽低饱和", "store_preview_icon_mint", 2, true));
        list.add(item("icon_violet", T_APP_ICON, "黑胶 · 紫霓", "紫罗兰外环，夜间氛围", "store_preview_icon_violet", 3, true));
        list.add(item("icon_ice", T_APP_ICON, "黑胶 · 冰蓝", "冰蓝外环，冷调霓虹", "store_preview_icon_ice", 4, true));
        list.add(item("icon_coral", T_APP_ICON, "黑胶 · 珊瑚", "珊瑚红外环，暖调醒目", "store_preview_icon_coral", 5, true));
        list.add(item("icon_gold", T_APP_ICON, "黑胶 · 流光金", "暖金外环，黑金质感", "store_preview_icon_gold", 6, true));
        list.add(item("icon_silver", T_APP_ICON, "黑胶 · 银月", "银白外环，极简冷光", "store_preview_icon_silver", 7, true));
        // v360：50 张内置背景壁纸，按二级分类筛选；资源在 assets/wallpapers。
        list.add(wallpaperItem("bg_01", "静夜黑", "暗色", 0));
        list.add(wallpaperItem("bg_02", "深海回声", "暗色", 1));
        list.add(wallpaperItem("bg_03", "墨蓝微光", "暗色", 2));
        list.add(wallpaperItem("bg_04", "炭灰星尘", "暗色", 3));
        list.add(wallpaperItem("bg_05", "午夜紫雾", "暗色", 4));
        list.add(wallpaperItem("bg_06", "暗夜森林", "暗色", 5));
        list.add(wallpaperItem("bg_07", "黑曜石面", "暗色", 6));
        list.add(wallpaperItem("bg_08", "深空蓝", "暗色", 7));
        list.add(wallpaperItem("bg_09", "夜航灯", "暗色", 8));
        list.add(wallpaperItem("bg_10", "暗金流沙", "暗色", 9));
        list.add(wallpaperItem("bg_11", "青柠日落", "渐变", 10));
        list.add(wallpaperItem("bg_12", "蓝紫极光", "渐变", 11));
        list.add(wallpaperItem("bg_13", "蜜桃晚霞", "渐变", 12));
        list.add(wallpaperItem("bg_14", "薄荷晨雾", "渐变", 13));
        list.add(wallpaperItem("bg_15", "珊瑚海", "渐变", 14));
        list.add(wallpaperItem("bg_16", "琥珀黄昏", "渐变", 15));
        list.add(wallpaperItem("bg_17", "玫瑰星云", "渐变", 16));
        list.add(wallpaperItem("bg_18", "冰川蓝", "渐变", 17));
        list.add(wallpaperItem("bg_19", "葡萄汽水", "渐变", 18));
        list.add(wallpaperItem("bg_20", "金橙脉冲", "渐变", 19));
        list.add(wallpaperItem("bg_21", "一线天", "极简", 20));
        list.add(wallpaperItem("bg_22", "留白", "极简", 21));
        list.add(wallpaperItem("bg_23", "圆之外", "极简", 22));
        list.add(wallpaperItem("bg_24", "柔软边界", "极简", 23));
        list.add(wallpaperItem("bg_25", "低饱和灰", "极简", 24));
        list.add(wallpaperItem("bg_26", "月相", "极简", 25));
        list.add(wallpaperItem("bg_27", "微光弧", "极简", 26));
        list.add(wallpaperItem("bg_28", "静谧方格", "极简", 27));
        list.add(wallpaperItem("bg_29", "远山", "自然", 28));
        list.add(wallpaperItem("bg_30", "海平线", "自然", 29));
        list.add(wallpaperItem("bg_31", "雾林", "自然", 30));
        list.add(wallpaperItem("bg_32", "沙漠月", "自然", 31));
        list.add(wallpaperItem("bg_33", "湖心倒影", "自然", 32));
        list.add(wallpaperItem("bg_34", "雪线", "自然", 33));
        list.add(wallpaperItem("bg_35", "松林晚风", "自然", 34));
        list.add(wallpaperItem("bg_36", "潮汐", "自然", 35));
        list.add(wallpaperItem("bg_37", "同心", "几何", 36));
        list.add(wallpaperItem("bg_38", "折线", "几何", 37));
        list.add(wallpaperItem("bg_39", "棋盘夜", "几何", 38));
        list.add(wallpaperItem("bg_40", "波纹", "几何", 39));
        list.add(wallpaperItem("bg_41", "斜切", "几何", 40));
        list.add(wallpaperItem("bg_42", "光栅", "几何", 41));
        list.add(wallpaperItem("bg_43", "轨道", "几何", 42));
        list.add(wallpaperItem("bg_44", "棱镜", "几何", 43));
        list.add(wallpaperItem("bg_45", "城市蓝调", "城市", 44));
        list.add(wallpaperItem("bg_46", "霓虹街", "城市", 45));
        list.add(wallpaperItem("bg_47", "天台夜色", "城市", 46));
        list.add(wallpaperItem("bg_48", "雨夜灯", "城市", 47));
        list.add(wallpaperItem("bg_49", "天际线", "城市", 48));
        list.add(wallpaperItem("bg_50", "清晨楼影", "城市", 49));
        // v361：腊梅 / 冬雪腊梅（8 张，AI 生成后裁成 1080×1920）
        list.add(wallpaperItem("bg_51", "腊梅 · 墨夜", "腊梅", 50));
        list.add(wallpaperItem("bg_52", "腊梅 · 琥珀垂枝", "腊梅", 51));
        list.add(wallpaperItem("bg_53", "腊梅 · 清雾", "腊梅", 52));
        list.add(wallpaperItem("bg_54", "腊梅 · 暗金疏影", "腊梅", 53));
        list.add(wallpaperItem("bg_55", "冬雪腊梅 · 雪夜灯", "冬雪", 54));
        list.add(wallpaperItem("bg_56", "冬雪腊梅 · 月下", "冬雪", 55));
        list.add(wallpaperItem("bg_57", "冬雪腊梅 · 远山", "冬雪", 56));
        list.add(wallpaperItem("bg_58", "冬雪腊梅 · 雪枝微光", "冬雪", 57));
        // v366：预设毛玻璃全部移到云端；这里只作为目录拉取失败时的兜底清单，
        // 仍然没有内置图，必须下载后才能应用。
        list.add(glassItem("glass_0", "雾青", 0));
        list.add(glassItem("glass_1", "暮紫", 1));
        list.add(glassItem("glass_2", "深海", 2));
        list.add(glassItem("glass_3", "暖砂", 3));
        list.add(glassItem("glass_4", "玫瑰", 4));
        list.add(glassItem("glass_5", "月光", 5));
        // v328：现有 8 套强调色云配色（无网也能直接应用）
        list.add(colorItem("color_0", "青绿", "默认强调色，青绿高亮", "store_preview_color_0", 0, "#2FC6C6"));
        list.add(colorItem("color_1", "森林绿", "低饱和森林绿", "store_preview_color_1", 1, "#2FBF6B"));
        list.add(colorItem("color_2", "冰蓝", "冷调冰蓝，夜间更清晰", "store_preview_color_2", 2, "#4D7CFF"));
        list.add(colorItem("color_3", "琥珀", "琥珀金强调色", "store_preview_color_3", 3, "#FFBA00"));
        list.add(colorItem("color_4", "珊瑚", "珊瑚红强调色", "store_preview_color_4", 4, "#FF4D4F"));
        list.add(colorItem("color_5", "紫罗兰", "紫罗兰强调色", "store_preview_color_5", 5, "#9A6BFF"));
        list.add(colorItem("color_6", "玫瑰金", "柔和玫瑰金", "store_preview_color_6", 6, "#E8A0A0"));
        list.add(colorItem("color_7", "石墨蓝", "低饱和石墨蓝", "store_preview_color_7", 7, "#6C8EA0"));
        list.add(colorItem("color_8", "MAC 蓝", "macOS 系统蓝", "store_preview_color_2", 8, "#0A84FF"));
        list.add(colorItem("color_9", "iPhone 蓝", "iOS 系统蓝", "store_preview_color_2", 9, "#007AFF"));
        return list;
    }

    /** v427：应用商店/兜底目录里只放一套内置主题，其余全部从云端目录来。 */
    private static List<Item> storeBuiltinCatalog() {
        List<Item> list = new ArrayList<Item>();
        for (Item it : builtinCatalog()) {
            if ("suite_iphone".equals(it.id)) {
                list.add(it);
                break;
            }
        }
        return list;
    }

    private static Item wallpaperItem(String id, String name, String sub, int index) {
        boolean def = "bg_01".equals(id);
        Item it = item(id, T_BACKGROUND, name, sub + " · 1080×1920", 
                "wallpapers/thumbs/" + id + ".jpg", index, def);
        it.sub = sub;
        if (def) {
            it.asset = "wallpapers/" + id + ".jpg";
            it.zip = "";
        } else {
            // v365：除默认背景外全部云端化，下载后再落到 custom_bg.jpg。
            it.asset = "";
            it.zip = CLOUD_BASE + "wallpapers/" + id + ".jpg";
        }
        return it;
    }

    private static Item glassItem(String id, String name, int index) {
        Item it = item(id, T_GLASS, name, "深色雾面 · 云端毛玻璃",
                CLOUD_BASE + "glass/thumbs/" + id + ".jpg", index, false);
        it.sub = "毛玻璃";
        it.asset = "";
        it.zip = CLOUD_BASE + "glass/" + id + ".jpg";
        return it;
    }

    private static Item colorItem(String id, String name, String desc, String preview,
                                   int index, String color) {
        Item it = item(id, T_COLOR, "配色 · " + name, desc, preview, index, true);
        it.color = color;
        return it;
    }

    private static Item item(String id, String type, String name, String desc,
                             String preview, int index, boolean builtin) {
        Item it = new Item();
        it.id = id;
        it.type = type;
        it.name = name;
        it.desc = desc;
        it.preview = preview;
        it.index = index;
        it.builtin = builtin;
        return it;
    }

    /**
     * v361：主题商店「正在使用」的唯一判定入口。
     * 先读各 Store 的真实状态；只有自定义包（全局字体/图标/品牌字体）无法用 index 区分时，
     * 才用 appliedId 兜底。旧逻辑先信 appliedId，换了内置样式后旧 id 会把状态钉死。
     */
    public static boolean isApplied(Context c, Item it) {
        if (c == null || it == null || it.type == null) return false;
        String applied = appliedId(c, it.type);
        boolean sameApplied = applied != null && applied.length() > 0
                && it.id != null && applied.equals(it.id);
        try {
            if (T_SUITE.equals(it.type)) {
                if ("suite_iphone".equals(it.id)) return yumi.music.IphoneTheme.isApplied(c);
                SkinStore ss = new SkinStore(c);
                return new UiStyleStore(c).get() == yumi.music.MacTheme.UI_INDEX
                        && ss.getPlayStyle() == yumi.music.MacTheme.PLAY_INDEX
                        && ss.getCoverStyle() == yumi.music.MacTheme.COVER_INDEX
                        && new HomeIconStore(c).get() == yumi.music.MacTheme.HOME_INDEX
                        && new BrandFontStore(c).get() == yumi.music.MacTheme.FONT_INDEX
                        && new SplashStyleStore(c).get() == yumi.music.MacTheme.SPLASH_INDEX
                        && ss.getAccent() == yumi.music.MacTheme.COLOR;
            } else if (T_GLOBAL_FONT.equals(it.type)) {
                File f = GlobalFontStore.file(c);
                if (f != null && f.exists() && f.length() > 0) return sameApplied;
                return it.index < 0;
            } else if (T_UI.equals(it.type)) {
                // v425：云端 UI 可能复用 base index 0；不能仅凭 index 判定“正在使用”，
                // 否则新上架的云主题会在未下载时误显示为当前主题。
                if (!it.builtin && isCloud(it)) return sameApplied;
                UiStyleStore us = new UiStyleStore(c);
                if (us.getConfig() != null && us.getConfig().length() > 0) return sameApplied;
                return us.get() == it.index;
            } else if (T_PLAY.equals(it.type)) {
                if (!it.builtin && isCloud(it)) return sameApplied;
                SkinStore ss = new SkinStore(c);
                if (ss.getPlayConfig() != null && ss.getPlayConfig().length() > 0) return sameApplied;
                return ss.getPlayStyle() == it.index;
            } else if (T_COVER.equals(it.type)) {
                if (!it.builtin && isCloud(it)) return sameApplied;
                SkinStore ss = new SkinStore(c);
                if (ss.getCoverConfig() != null && ss.getCoverConfig().length() > 0) return sameApplied;
                return ss.getCoverStyle() == it.index;
            } else if (T_HOME.equals(it.type)) {
                HomeIconStore hs = new HomeIconStore(c);
                if (hs.customFile(c) != null) return sameApplied;
                return hs.get() == it.index;
            } else if (T_BRAND_FONT.equals(it.type)) {
                BrandFontStore bs = new BrandFontStore(c);
                if (bs.customFile(c) != null) return sameApplied;
                return bs.get() == it.index;
            } else if (T_SPLASH.equals(it.type)) {
                return new SplashStyleStore(c).get() == it.index;
            } else if (T_APP_ICON.equals(it.type)) {
                return LauncherIconManager.get(c) == it.index;
            } else if (T_GLASS.equals(it.type)) {
                SkinStore ss = new SkinStore(c);
                return ss.getGlassBg() > 0 && it.id != null && it.id.equals(ss.getGlassBgId());
            } else if (T_BACKGROUND.equals(it.type)) {
                SkinStore ss = new SkinStore(c);
                return ss.isCustomBg() && it.id != null && it.id.equals(ss.getCustomBgId());
            } else if (T_COLOR.equals(it.type)) {
                return new SkinStore(c).getAccent() == android.graphics.Color.parseColor(it.color);
            }
        } catch (Throwable ignored) { }
        return sameApplied;
    }

    /** 应用内置/已经下载好的条目（不联网）。 */
    public static boolean apply(Context c, Item it) {
        if (c == null || it == null) return false;
        if (isCloud(it) && !isDownloaded(c, it)) return false;
        try {
            if (T_SUITE.equals(it.type)) {
                if ("suite_iphone".equals(it.id)) yumi.music.IphoneTheme.applyPreset(c);
                else yumi.music.MacTheme.applyPreset(c);
            } else if (T_UI.equals(it.type)) {
                if (it.index == yumi.music.MacTheme.UI_INDEX) yumi.music.MacTheme.applyPreset(c);
                String cfg = it.uiConfig;
                if (cfg == null || cfg.length() == 0) cfg = packUiConfig(c, it);
                new UiStyleStore(c).set(it.index, cfg);
            } else if (T_PLAY.equals(it.type)) {
                String cfg = it.themeConfig;
                if (cfg == null || cfg.length() == 0) cfg = packThemeConfig(c, it);
                if (cfg != null && cfg.length() > 0) new SkinStore(c).setPlayStyle(it.index, cfg);
                else new SkinStore(c).setPlayStyle(it.index);
            } else if (T_COVER.equals(it.type)) {
                SkinStore cs = new SkinStore(c);
                String cfg = it.themeConfig;
                if (cfg == null || cfg.length() == 0) cfg = packThemeConfig(c, it);
                if (cfg != null && cfg.length() > 0) cs.setCoverStyle(it.index, cfg);
                else cs.setCoverStyle(it.index);
                // v390：封面主题自带静态/动态属性；应用旋转类主题时必须重新开启动态，
                // 否则上一次在别的主题里点过“静态”会一直把新主题也锁成静止。
                boolean spin = defaultCoverSpin(it.index);
                CloudThemeSpec spec = CloudThemeSpec.parse(cfg);
                if (spec != null && spec.isCover()) spin = spec.spin;
                cs.setCoverSpin(spin);
            } else if (T_HOME.equals(it.type)) {
                HomeIconStore hs = new HomeIconStore(c);
                hs.clearCustom(c);
                hs.set(it.index);
            } else if (T_BRAND_FONT.equals(it.type)) {
                BrandFontStore bs = new BrandFontStore(c);
                if (it.asset != null && it.asset.length() > 0) {
                    if (!copyAsset(c, it.asset, bs.customFile(c))) return false;
                } else if (isCloud(it)) {
                    // 下载包留在 skin_packs/<id>/，切回其他字体后再应用也能重新落盘。
                    File picked = findPack(c, it, "font.ttf", "brand.ttf");
                    if (picked != null) copy(picked, bs.customFile(c));
                    else if (bs.customFile(c) == null || !bs.customFile(c).exists()) bs.clearCustom(c);
                } else {
                    bs.clearCustom(c);
                }
                bs.set(it.index);
            } else if (T_SPLASH.equals(it.type)) {
                new SplashStyleStore(c).set(it.index);
            } else if (T_GLOBAL_FONT.equals(it.type)) {
                if (it.index < 0 && (it.asset == null || it.asset.length() == 0)) {
                    GlobalFontStore.clear(c);
                } else if (it.asset != null && it.asset.length() > 0) {
                    if (!copyAsset(c, it.asset, GlobalFontStore.file(c))) return false;
                } else if (it.zip.length() > 0) {
                    File f = new File(c.getFilesDir(), "store_global_font.ttf");
                    if (f.exists()) copy(f, GlobalFontStore.file(c));
                }
            } else if (T_APP_ICON.equals(it.type)) {
                if (it.asset != null && it.asset.length() > 0) {
                    copyAsset(c, it.asset, AppIconStore.file(c));
                } else if (isCloud(it)) {
                    File picked = findPack(c, it, "icon.png", "app_icon.png");
                    if (picked != null) copy(picked, AppIconStore.file(c));
                    else if (!AppIconStore.has(c)) AppIconStore.clear(c);
                } else {
                    AppIconStore.clear(c);
                }
                LauncherIconManager.apply(c, it.index);
            } else if (T_GLASS.equals(it.type)) {
                File picked = findPack(c, it, "glass.jpg", "glass_bg.jpg", "wallpaper.img",
                        "bg.jpg", "wallpaper.jpg", "bg.png");
                if (picked == null) return false;
                SkinStore ss = new SkinStore(c);
                File dst = ss.getGlassBgFile();
                copy(picked, dst);
                if (dst == null || !dst.exists() || dst.length() <= 0) return false;
                ss.setSkinId(0);
                ss.setCustomBg(false);
                ss.setFixedBg(0);
                ss.setGlassBg(1);
                ss.setGlassBgId(it.id);
            } else if (T_BACKGROUND.equals(it.type)) {
                SkinStore ss = new SkinStore(c);
                if (it.asset != null && it.asset.length() > 0) {
                    if (!copyAsset(c, it.asset, ss.getCustomBgFile())) return false;
                } else if (isCloud(it)) {
                    File picked = findPack(c, it, "wallpaper.img", "bg.jpg", "wallpaper.jpg",
                            "background.jpg", "bg.png");
                    if (picked != null) copy(picked, ss.getCustomBgFile());
                    else if (!(ss.getCustomBgFile().exists() && it.id != null
                            && it.id.equals(ss.getCustomBgId()))) return false;
                } else {
                    return false;
                }
                ss.setSkinId(0);
                ss.setGlassBg(0);
                ss.setFixedBg(0);
                ss.setCustomBg(true);
                ss.setCustomBgId(it.id);
            } else if (T_COLOR.equals(it.type)) {
                if (it.color == null || it.color.length() == 0) return false;
                new SkinStore(c).setAccent(android.graphics.Color.parseColor(it.color));
            } else {
                return false;
            }
            markApplied(c, it);
            markDirty();
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** v350：UI 条目带一个自定义 config，用于胶片样式的静态 / 动态双模式。 */
    public static boolean applyUiVariant(Context c, Item it, String config) {
        if (c == null || it == null || !T_UI.equals(it.type)) return false;
        try {
            new UiStyleStore(c).set(it.index, config);
            markDirty();
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** v350：播放页胶片条目的静态 / 动态双模式，配置存进 SkinStore。 */
    public static boolean applyPlayVariant(Context c, Item it, String config) {
        if (c == null || it == null || !T_PLAY.equals(it.type)) return false;
        try {
            new SkinStore(c).setPlayStyle(it.index, config);
            markDirty();
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private static File findPack(Context c, Item it, String... names) {
        if (c == null || it == null || it.id == null) return null;
        File dir = new File(c.getFilesDir(), "skin_packs/" + safe(it.id));
        return find(dir, names);
    }

    /** 下载 zip/单张壁纸 → 解压 → 按 pack.json 应用；网络/校验失败回调可读错误。 */
    public static void downloadAndApply(final Context c, final Item it, final Callback cb) {
        if (c == null || it == null || it.zip == null || it.zip.length() == 0) {
            if (cb != null) cb.onError(isCloud(it) ? "这个云端资源缺少下载地址，请先刷新目录" : "这个条目没有下载地址");
            return;
        }
        final Handler ui = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            public void run() {
                String err = null;
                try {
                    File dir = new File(c.getFilesDir(), "skin_packs/" + safe(it.id));
                    deleteRecursive(dir);
                    if (!dir.mkdirs() && !dir.exists()) throw new Exception("无法创建皮肤目录");

                    if ((T_BACKGROUND.equals(it.type) || T_GLASS.equals(it.type))
                            && isDirectImage(it.zip)) {
                        // v365：壁纸/毛玻璃是单张 jpg/png，下载后直接落到对应文件。
                        File img = new File(dir, "wallpaper.img");
                        download(it.zip, img);
                        SkinStore ss = new SkinStore(c);
                        if (T_GLASS.equals(it.type)) {
                            copy(img, ss.getGlassBgFile());
                            ss.setSkinId(0);
                            ss.setCustomBg(false);
                            ss.setFixedBg(0);
                            ss.setGlassBg(1);
                            ss.setGlassBgId(it.id);
                        } else {
                            copy(img, ss.getCustomBgFile());
                            ss.setSkinId(0);
                            ss.setGlassBg(0);
                            ss.setFixedBg(0);
                            ss.setCustomBg(true);
                            ss.setCustomBgId(it.id);
                        }
                        markDownloaded(c, it);
                    } else {
                        File zip = new File(dir, "pack.zip");
                        download(it.zip, zip);
                        unzip(zip, dir);
                        JSONObject pack = readPack(dir);
                        if (pack != null) {
                            String type = pack.optString("type", it.type);
                            int index = pack.optInt("index", it.index);
                            String themeCfg = themeString(pack);
                            CloudThemeSpec theme = CloudThemeSpec.parse(themeCfg);
                            if (T_UI.equals(type)) {
                                UiStyleStore us = new UiStyleStore(c);
                                Object uiObj = pack.opt("ui");
                                String cfg = uiObj instanceof JSONObject ? uiObj.toString() : pack.optString("ui", "");
                                us.set(index, cfg);
                                if (index == yumi.music.MacTheme.UI_INDEX
                                        || pack.optBoolean("mac", false)) {
                                    yumi.music.MacTheme.applyPreset(c);
                                }
                                File bg = find(dir, "bg.png", "background.png", "bg.jpg", "background.jpg");
                                File bgDst = cloudUiBgFile(c);
                                if (bg != null) copy(bg, bgDst);
                                else if (bgDst.exists()) bgDst.delete();
                            } else if (T_PLAY.equals(type)) {
                                SkinStore ps = new SkinStore(c);
                                if (theme != null && theme.isPlay()) ps.setPlayStyle(index, themeCfg);
                                else ps.setPlayStyle(index);
                            } else if (T_COVER.equals(type)) {
                                SkinStore cs = new SkinStore(c);
                                if (theme != null && theme.isCover()) {
                                    cs.setCoverStyle(index, themeCfg);
                                    cs.setCoverSpin(theme.spin);
                                } else {
                                    cs.setCoverStyle(index);
                                    cs.setCoverSpin(defaultCoverSpin(index));
                                }
                            }
                            else if (T_SPLASH.equals(type)) new SplashStyleStore(c).set(index);
                            else if (T_HOME.equals(type)) {
                                HomeIconStore hs = new HomeIconStore(c);
                                File icon = find(dir, "icon.png", "home.png");
                                if (icon != null) hs.setCustomFile(icon, c);
                                else { hs.clearCustom(c); hs.set(index); }
                            } else if (T_BRAND_FONT.equals(type)) {
                                BrandFontStore bs = new BrandFontStore(c);
                                File font = find(dir, "font.ttf", "brand.ttf");
                                if (font != null) bs.setCustomFile(font, c);
                                else { bs.clearCustom(c); bs.set(index); }
                            } else if (T_GLOBAL_FONT.equals(type)) {
                                File font = find(dir, "font.ttf", "global.ttf");
                                if (font != null) copy(font, GlobalFontStore.file(c));
                                else if (index < 0) GlobalFontStore.clear(c);
                            } else if (T_APP_ICON.equals(type)) {
                                File icon = find(dir, "icon.png", "app_icon.png");
                                if (icon != null) copy(icon, AppIconStore.file(c));
                                else AppIconStore.clear(c);
                                LauncherIconManager.apply(c, index);
                            } else if (T_BACKGROUND.equals(type)) {
                                File bg = find(dir, "bg.jpg", "wallpaper.jpg", "background.jpg", "bg.png");
                                if (bg == null) throw new Exception("背景包缺少 bg.jpg");
                                SkinStore ss = new SkinStore(c);
                                copy(bg, ss.getCustomBgFile());
                                ss.setSkinId(0);
                                ss.setGlassBg(0);
                                ss.setFixedBg(0);
                                ss.setCustomBg(true);
                                ss.setCustomBgId(it.id);
                            } else if (T_COLOR.equals(type)) {
                                String color = pack.optString("color", it.color);
                                if (color == null || color.length() == 0) throw new Exception("配色包缺少 color");
                                new SkinStore(c).setAccent(android.graphics.Color.parseColor(color));
                            } else if (T_SUITE.equals(type)) {
                                // v413：云端整套包只需一个 pack.json，套装内容仍由本机主题预设落下。
                                if ("suite_iphone".equals(it.id)) yumi.music.IphoneTheme.applyPreset(c);
                                else yumi.music.MacTheme.applyPreset(c);
                            } else {
                                throw new Exception("未知皮肤类型：" + type);
                            }
                            markDownloaded(c, it);
                        } else {
                            // 老包没有 pack.json：先标记已下载，再走内置应用逻辑。
                            markDownloaded(c, it);
                            if (!apply(c, it)) throw new Exception("包内没有 pack.json，且条目无法直接应用");
                        }
                    }
                    markDownloaded(c, it);
                    markApplied(c, it);
                    markDirty();
                } catch (Throwable t) {
                    err = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
                }
                final String fe = err;
                ui.post(new Runnable() {
                    public void run() {
                        if (fe == null) { if (cb != null) cb.onDone("已下载并应用，返回主界面生效"); }
                        else { if (cb != null) cb.onError("安装失败：" + fe); }
                    }
                });
            }
        }).start();
    }

    private static boolean isDirectImage(String url) {
        if (url == null) return false;
        String s = url.toLowerCase(java.util.Locale.ROOT);
        int q = s.indexOf('?');
        if (q >= 0) s = s.substring(0, q);
        return s.endsWith(".jpg") || s.endsWith(".jpeg") || s.endsWith(".png")
                || s.endsWith(".webp");
    }

    /** 云端 UI 自定义背景落盘位置。 */
    public static File cloudUiBgFile(Context c) {
        return new File(c.getFilesDir(), "cloud_ui_bg.png");
    }

    /** v425：取当前已应用云的包内资源（唱片蒙版等）。 */
    public static File appliedAssetPath(Context c, String type, String name) {
        if (c == null || type == null || name == null || name.length() == 0) return null;
        try {
            String id = appliedId(c, type);
            if (id == null || id.length() == 0) return null;
            File f = new File(new File(c.getFilesDir(), "skin_packs/" + safe(id)), name);
            return f.exists() && f.length() > 0 ? f : null;
        } catch (Throwable t) {
            return null;
        }
    }

    private static JSONObject readPack(File dir) {
        try {
            File f = new File(dir, "pack.json");
            if (!f.exists()) return null;
            byte[] b = new byte[(int) f.length()];
            FileInputStream in = new FileInputStream(f);
            in.read(b);
            in.close();
            return new JSONObject(new String(b, "UTF-8"));
        } catch (Throwable t) {
            return null;
        }
    }

    private static String packUiConfig(Context c, Item it) {
        JSONObject p = readPack(new File(c.getFilesDir(), "skin_packs/" + safe(it.id)));
        if (p == null) return "";
        Object ui = p.opt("ui");
        if (ui instanceof JSONObject) return ((JSONObject) ui).toString();
        String s = p.optString("ui", "");
        return s == null ? "" : s;
    }

    private static String themeString(JSONObject p) {
        if (p == null) return "";
        Object theme = p.opt("theme");
        if (theme instanceof JSONObject) return ((JSONObject) theme).toString();
        String s = p.optString("theme", "");
        if (s != null && s.length() > 0) return s;
        String kind = p.optString("kind", "");
        return kind.length() > 0 ? p.toString() : "";
    }

    private static String packThemeConfig(Context c, Item it) {
        JSONObject p = readPack(new File(c.getFilesDir(), "skin_packs/" + safe(it.id)));
        if (p == null) return "";
        Object theme = p.opt("theme");
        if (theme instanceof JSONObject) return ((JSONObject) theme).toString();
        String s = p.optString("theme", "");
        if (s != null && s.length() > 0) return s;
        // 也允许把 theme 字段直接平铺在 pack.json 里
        String kind = p.optString("kind", "");
        return kind.length() > 0 ? p.toString() : "";
    }

    private static File find(File dir, String... names) {
        for (String n : names) {
            File f = new File(dir, n);
            if (f.exists() && f.length() > 0) return f;
        }
        return null;
    }

    private static String safe(String s) {
        if (s == null) return "pack";
        return s.replaceAll("[^a-zA-Z0-9_-]", "_");
    }

    private static void download(String url, File out) throws Exception {
        HttpURLConnection conn = null;
        InputStream in = null;
        FileOutputStream fos = null;
        try {
            URL u = new URL(url);
            conn = (HttpURLConnection) u.openConnection();
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(15000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("Accept-Encoding", "identity");
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) throw new Exception("下载失败 HTTP " + code);
            String type = conn.getContentType();
            if (type != null && type.toLowerCase().contains("text/html")) {
                throw new Exception("下载失败：资源地址返回了网页");
            }
            in = conn.getInputStream();
            fos = new FileOutputStream(out);
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
        } finally {
            try { if (fos != null) fos.close(); } catch (Throwable ignored) { }
            try { if (in != null) in.close(); } catch (Throwable ignored) { }
            try { if (conn != null) conn.disconnect(); } catch (Throwable ignored) { }
        }
    }

    private static void unzip(File zip, File dir) throws Exception {
        ZipInputStream zin = new ZipInputStream(new FileInputStream(zip));
        ZipEntry e;
        byte[] buf = new byte[8192];
        while ((e = zin.getNextEntry()) != null) {
            String name = e.getName();
            if (name.contains("..")) continue;
            File f = new File(dir, name);
            if (e.isDirectory()) {
                f.mkdirs();
                continue;
            }
            File parent = f.getParentFile();
            if (parent != null) parent.mkdirs();
            FileOutputStream out = new FileOutputStream(f);
            int n;
            while ((n = zin.read(buf)) > 0) out.write(buf, 0, n);
            out.close();
            zin.closeEntry();
        }
        zin.close();
    }

    private static boolean copyAsset(Context c, String asset, File dst) {
        InputStream in = null;
        FileOutputStream out = null;
        try {
            in = c.getAssets().open(asset);
            out = new FileOutputStream(dst);
            byte[] b = new byte[8192];
            int n;
            while ((n = in.read(b)) > 0) out.write(b, 0, n);
            return true;
        } catch (Throwable t) {
            return false;
        } finally {
            try { if (in != null) in.close(); } catch (Throwable ignored) { }
            try { if (out != null) out.close(); } catch (Throwable ignored) { }
        }
    }

    private static void copy(File src, File dst) throws Exception {
        FileInputStream in = new FileInputStream(src);
        FileOutputStream out = new FileOutputStream(dst);
        byte[] b = new byte[8192];
        int n;
        while ((n = in.read(b)) > 0) out.write(b, 0, n);
        in.close();
        out.close();
    }

    private static void deleteRecursive(File f) {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) {
            File[] kids = f.listFiles();
            if (kids != null) for (File k : kids) deleteRecursive(k);
        }
        try { f.delete(); } catch (Throwable ignored) { }
    }
}
