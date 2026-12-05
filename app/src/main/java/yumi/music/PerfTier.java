package yumi.music;

import android.app.ActivityManager;
import android.content.Context;
import android.os.Build;

/**
 * v370：按设备信息自动选择三档性能配置。
 * LOW 低配：老系统/小内存车机，省掉持续动画和大位图。
 * MID 中配：2GB 左右车机，保留毛玻璃但降低刷新频率。
 * HIGH 高配：4GB 以上手机/车机，走原有完整动效。
 */
public final class PerfTier {
    public static final int LOW = 0;
    public static final int MID = 1;
    public static final int HIGH = 2;

    public static final class Result {
        public final int tier;
        public final String reason;
        public final int sdk;
        public final int memoryClass;
        public final long totalRamMb;
        public final long maxHeapMb;
        public final int cores;

        Result(int tier, String reason, int sdk, int memoryClass, long totalRamMb,
               long maxHeapMb, int cores) {
            this.tier = tier;
            this.reason = reason;
            this.sdk = sdk;
            this.memoryClass = memoryClass;
            this.totalRamMb = totalRamMb;
            this.maxHeapMb = maxHeapMb;
            this.cores = cores;
        }
    }

    private PerfTier() { }

    public static String label(int tier) {
        if (tier == LOW) return "低配";
        if (tier == MID) return "中配";
        return "高配";
    }

    public static Result detect(Context ctx) {
        int sdk = Build.VERSION.SDK_INT;
        int memoryClass = 0;
        long totalRamMb = 0;
        long maxHeapMb = Math.max(0, Runtime.getRuntime().maxMemory() / (1024L * 1024L));
        int cores = 1;
        boolean lowRamDevice = false;
        try {
            cores = Math.max(1, Runtime.getRuntime().availableProcessors());
        } catch (Throwable ignored) { }
        try {
            ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) {
                memoryClass = am.getMemoryClass();
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(mi);
                totalRamMb = mi.totalMem > 0 ? mi.totalMem / (1024L * 1024L) : 0;
                if (sdk >= 19) lowRamDevice = am.isLowRamDevice();
            }
        } catch (Throwable ignored) { }

        int score = 0;
        if (sdk <= 19) score -= 5;
        else if (sdk <= 22) score -= 1;
        else if (sdk <= 25) score += 1;
        else if (sdk <= 28) score += 2;
        else score += 3;

        if (totalRamMb > 0) {
            if (totalRamMb <= 1024) score -= 3;
            else if (totalRamMb <= 2048) score += 0;
            else if (totalRamMb <= 3072) score += 1;
            else score += 2;
        }
        if (memoryClass > 0) {
            if (memoryClass <= 64) score -= 2;
            else if (memoryClass <= 128) score -= 1;
            else if (memoryClass >= 384) score += 2;
            else if (memoryClass >= 256) score += 1;
        }
        if (maxHeapMb > 0) {
            if (maxHeapMb <= 128) score -= 1;
            else if (maxHeapMb >= 384) score += 1;
        }
        if (cores <= 2) score -= 1;
        else if (cores >= 8) score += 2;
        else if (cores >= 6) score += 1;
        if (lowRamDevice) score -= 2;

        int tier;
        if (sdk <= 19 || lowRamDevice
                || (totalRamMb > 0 && totalRamMb <= 1024)
                || (memoryClass > 0 && memoryClass <= 96)) {
            tier = LOW;
        } else if (score >= 4
                && (memoryClass >= 256 || maxHeapMb >= 256 || totalRamMb >= 4096)) {
            tier = HIGH;
        } else {
            tier = MID;
        }
        String reason = "Android " + sdk + " / " + (totalRamMb > 0 ? totalRamMb + "MB" : "?")
                + " RAM / " + cores + "核 / heap" + maxHeapMb + "MB";
        return new Result(tier, reason, sdk, memoryClass, totalRamMb, maxHeapMb, cores);
    }
}
