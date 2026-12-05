package yumi.music;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

/**
 * 开机自启（v153）：
 * 收到 BOOT_COMPLETED 后，检查设置里的"开机自启"开关，开启则拉起 MainActivity。
 * 注意：部分车机厂商系统会限制自启，若无反应需在车机"应用管理/自启动管理"里允许 YUMI 自启。
 */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) return;
        if (!Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) return;

        SharedPreferences sp = context.getSharedPreferences("yumi_skin", Context.MODE_PRIVATE);
        boolean on = sp.getBoolean("boot_start", false);
        if (!on) return;

        try {
            Intent i = new Intent(context, yumi.music.app.YumiActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(i);
        } catch (Throwable t) {
            YLog.log("BOOT start fail: " + t);
        }
    }
}
