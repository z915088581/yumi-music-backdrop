package yumi.music.store;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * v426：封面场景。
 * 云端可以下发一组图层，按顺序画在正方形画布上：
 * rect / circle / ring / line / polygon / image / text / group。
 */
public class CloudScene {

    public int width = 1000;
    public int height = 1000;
    public CloudPaint background = null;
    public CloudNode root = null;

    public static CloudScene parse(JSONObject o) {
        if (o == null) return null;
        CloudScene s = new CloudScene();
        s.width = Math.max(1, o.optInt("w", o.optInt("width", 1000)));
        s.height = Math.max(1, o.optInt("h", o.optInt("height", 1000)));
        s.background = CloudPaint.parse(o.opt("background"));
        CloudNode root = new CloudNode();
        root.type = CloudNode.T_FRAME;
        root.w = 1f;
        root.h = 1f;
        root.background = s.background;
        root.children = new java.util.ArrayList<CloudNode>();
        JSONArray layers = o.optJSONArray("layers");
        if (layers == null) layers = o.optJSONArray("children");
        if (layers != null) {
            for (int i = 0; i < layers.length(); i++) {
                JSONObject lo = layers.optJSONObject(i);
                CloudNode n = CloudNode.parse(lo);
                if (n != null) root.children.add(n);
            }
        }
        s.root = root;
        return s;
    }
}
