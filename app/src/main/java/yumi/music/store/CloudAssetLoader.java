package yumi.music.store;

import android.graphics.Bitmap;

/** v426：主题包内资源加载器（mask.png、自定义贴图等）。 */
public interface CloudAssetLoader {
    Bitmap load(String name);
}
