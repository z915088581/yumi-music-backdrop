package yumi.music;

import android.app.Activity;
import android.os.Build;
import android.view.View;
import android.view.WindowManager;

/** v326：全局沉浸。隐藏状态栏，内容铺到屏幕顶端；不隐藏底部导航。 */
public final class ImmersiveUtil {
    private ImmersiveUtil() { }

    public static void apply(Activity activity) {
        if (activity == null) return;
        try {
            activity.getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                    WindowManager.LayoutParams.FLAG_FULLSCREEN);
            View decor = activity.getWindow().getDecorView();
            int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_FULLSCREEN;
            if (Build.VERSION.SDK_INT >= 19) {
                flags |= View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY;
            }
            decor.setSystemUiVisibility(flags);
        } catch (Throwable ignored) { }
    }
}
