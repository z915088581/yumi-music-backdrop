package yumi.music;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.os.Process;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * v421：全局崩溃保护。
 *
 * 主进程出现未捕获异常时，先把堆栈落盘，再拉起 :crash 独立进程的 CrashActivity。
 * CrashActivity 不读取主界面的任何状态，也不依赖 MacTheme / 皮肤 / 播放服务，
 * 所以主程序崩溃不会把弹窗一起带走。
 */
public final class CrashHandler {

    private static final String TAG = "YumiCrash";
    private static final String FILE_NAME = "last_crash.txt";
    private static volatile boolean installed = false;
    private static volatile boolean handling = false;
    private static Context appContext;

    private CrashHandler() {
    }

    public static void install(Context context) {
        if (context == null) return;
        try {
            appContext = context.getApplicationContext();
        } catch (Throwable t) {
            appContext = context;
        }
        if (installed || isCrashProcess()) return;
        installed = true;
        final Thread.UncaughtExceptionHandler previous =
                Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            public void uncaughtException(Thread thread, Throwable throwable) {
                if (handling) {
                    // 处理过程中再次抛异常，交给系统，避免死循环。
                    if (previous != null) previous.uncaughtException(thread, throwable);
                    return;
                }
                handling = true;
                try {
                    saveCrash(thread, throwable);
                } catch (Throwable ignored) {
                }
                try {
                    launchCrashActivity(thread, throwable);
                } catch (Throwable t) {
                    Log.e(TAG, "launch crash activity failed", t);
                }
                // 给 :crash 进程留出拉起时间，然后结束已经不可用的主进程。
                try {
                    Thread.sleep(260);
                } catch (Throwable ignored) {
                }
                try {
                    Process.killProcess(Process.myPid());
                } catch (Throwable ignored) {
                }
                try {
                    System.exit(10);
                } catch (Throwable ignored) {
                }
            }
        });
    }

    private static void launchCrashActivity(Thread thread, Throwable throwable) {
        if (appContext == null) return;
        Intent intent = new Intent(appContext, CrashActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        intent.putExtra("thread", thread == null ? "" : thread.getName());
        intent.putExtra("exception", throwable == null ? "" : throwable.getClass().getName());
        appContext.startActivity(intent);
    }

    private static void saveCrash(Thread thread, Throwable throwable) {
        if (appContext == null) return;
        FileOutputStream out = null;
        try {
            String time = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date());
            StringBuilder sb = new StringBuilder();
            sb.append("time: ").append(time).append('\n');
            sb.append("thread: ").append(thread == null ? "?" : thread.getName()).append('\n');
            sb.append("exception: ").append(throwable == null ? "?" : throwable.toString()).append('\n');
            sb.append(Log.getStackTraceString(throwable)).append('\n');
            File file = crashFile(appContext);
            out = new FileOutputStream(file, false);
            out.write(sb.toString().getBytes("UTF-8"));
            out.flush();
        } catch (Throwable ignored) {
        } finally {
            try {
                if (out != null) out.close();
            } catch (Throwable ignored) {
            }
        }
    }

    public static File crashFile(Context context) {
        return new File(context.getFilesDir(), FILE_NAME);
    }

    public static String readCrash(Context context) {
        try {
            File file = crashFile(context);
            if (!file.exists()) return "";
            java.io.FileInputStream in = new java.io.FileInputStream(file);
            try {
                byte[] buf = new byte[4096];
                StringBuilder sb = new StringBuilder();
                int n;
                while ((n = in.read(buf)) > 0) {
                    sb.append(new String(buf, 0, n, "UTF-8"));
                    if (sb.length() > 12000) break;
                }
                return sb.toString();
            } finally {
                in.close();
            }
        } catch (Throwable t) {
            return "";
        }
    }

    public static void clear(Context context) {
        try {
            File file = crashFile(context);
            if (file.exists()) file.delete();
        } catch (Throwable ignored) {
        }
    }

    /** :crash 进程本身不再安装主进程崩溃处理器，避免崩溃弹窗被主进程逻辑拖累。 */
    private static boolean isCrashProcess() {
        try {
            if (appContext == null) return false;
            int pid = Process.myPid();
            ActivityManager am = (ActivityManager) appContext.getSystemService(Context.ACTIVITY_SERVICE);
            if (am == null) return false;
            List<ActivityManager.RunningAppProcessInfo> list = am.getRunningAppProcesses();
            if (list == null) return false;
            for (ActivityManager.RunningAppProcessInfo info : list) {
                if (info != null && info.pid == pid) {
                    return info.processName != null && info.processName.endsWith(":crash");
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }
}
