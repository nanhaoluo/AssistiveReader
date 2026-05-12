package top.cartol.ecochain.reader.runtime;

import android.app.ActivityManager;
import android.content.Context;

public class DevicePerformanceProfile {
    public enum Level {
        CONSERVATIVE,
        BALANCED,
        AGGRESSIVE
    }

    private static final long GIGABYTE = 1024L * 1024L * 1024L;

    private final Level level;
    private final int cpuCores;
    private final long totalMemoryBytes;
    private final long liveBoxIntervalMs;
    private final long monitorIntervalMs;
    private final long stableFrameRequiredMs;
    private final long minRecognitionIntervalMs;
    private final int detectorThreads;
    private final int analysisWidth;
    private final int analysisHeight;

    private DevicePerformanceProfile(Level level,
                                     int cpuCores,
                                     long totalMemoryBytes,
                                     long liveBoxIntervalMs,
                                     long monitorIntervalMs,
                                     long stableFrameRequiredMs,
                                     long minRecognitionIntervalMs,
                                     int detectorThreads,
                                     int analysisWidth,
                                     int analysisHeight) {
        this.level = level;
        this.cpuCores = cpuCores;
        this.totalMemoryBytes = totalMemoryBytes;
        this.liveBoxIntervalMs = liveBoxIntervalMs;
        this.monitorIntervalMs = monitorIntervalMs;
        this.stableFrameRequiredMs = stableFrameRequiredMs;
        this.minRecognitionIntervalMs = minRecognitionIntervalMs;
        this.detectorThreads = detectorThreads;
        this.analysisWidth = analysisWidth;
        this.analysisHeight = analysisHeight;
    }

    public static DevicePerformanceProfile from(Context context) {
        int cores = Math.max(1, Runtime.getRuntime().availableProcessors());
        ActivityManager activityManager = (ActivityManager) context.getApplicationContext()
                .getSystemService(Context.ACTIVITY_SERVICE);
        long totalMemory = 0L;
        boolean lowRam = false;
        if (activityManager != null) {
            ActivityManager.MemoryInfo memoryInfo = new ActivityManager.MemoryInfo();
            activityManager.getMemoryInfo(memoryInfo);
            totalMemory = memoryInfo.totalMem;
            lowRam = activityManager.isLowRamDevice();
        }

        if (!lowRam && cores >= 8 && totalMemory >= 5L * GIGABYTE) {
            return new DevicePerformanceProfile(Level.AGGRESSIVE, cores, totalMemory,
                    50L, 420L, 620L, 900L, 4, 1280, 720);
        }
        if (!lowRam && cores >= 6 && totalMemory >= 3L * GIGABYTE) {
            return new DevicePerformanceProfile(Level.BALANCED, cores, totalMemory,
                    70L, 560L, 760L, 1200L, 3, 1280, 720);
        }
        return new DevicePerformanceProfile(Level.CONSERVATIVE, cores, totalMemory,
                110L, 780L, 950L, 1600L, 2, 960, 540);
    }

    public Level getLevel() {
        return level;
    }

    public int getCpuCores() {
        return cpuCores;
    }

    public long getTotalMemoryBytes() {
        return totalMemoryBytes;
    }

    public long getLiveBoxIntervalMs() {
        return liveBoxIntervalMs;
    }

    public long getMonitorIntervalMs() {
        return monitorIntervalMs;
    }

    public long getStableFrameRequiredMs() {
        return stableFrameRequiredMs;
    }

    public long getMinRecognitionIntervalMs() {
        return minRecognitionIntervalMs;
    }

    public int getDetectorThreads() {
        return detectorThreads;
    }

    public int getAnalysisWidth() {
        return analysisWidth;
    }

    public int getAnalysisHeight() {
        return analysisHeight;
    }

    public String describe() {
        long memoryGb = totalMemoryBytes <= 0 ? 0 : Math.max(1, Math.round(totalMemoryBytes / (double) GIGABYTE));
        return level.name() + " | CPU " + cpuCores + "核 | 内存约 " + memoryGb + "GB";
    }
}
