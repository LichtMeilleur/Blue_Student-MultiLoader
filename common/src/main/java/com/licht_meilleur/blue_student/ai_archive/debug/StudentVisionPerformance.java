package com.licht_meilleur.blue_student.ai_archive.debug;

import com.licht_meilleur.blue_student.ai_archive.vision.memory.StudentSpatialMemory;

import java.util.Arrays;
import java.util.Locale;

public final class StudentVisionPerformance {

    private long scans;

    private long scanTotalNanos;

    private long scanMaxNanos;

    private long memoryTotalNanos;

    private long memoryMaxNanos;

    private long totalMaxNanos;

    private long observedBlocks;

    private long voxelChecks;

    private long newBlocks;

    private long changedBlocks;

    private long refreshedBlocks;

    private long createdChunks;

    private long evictedChunks;

    /*
     * 最大256回分の処理時間を保存。
     *
     * 100tickごとの集計には十分な容量。
     */
    private final long[] samples =
            new long[256];

    private int sampleCount;

    public void record(

            long scanNanos,

            long memoryNanos,

            int observed,

            long checks,

            StudentSpatialMemory.UpdateResult update

    ) {

        scans++;

        scanTotalNanos += scanNanos;

        scanMaxNanos = Math.max(
                scanMaxNanos,
                scanNanos
        );

        memoryTotalNanos += memoryNanos;

        memoryMaxNanos = Math.max(
                memoryMaxNanos,
                memoryNanos
        );

        long total =
                scanNanos + memoryNanos;

        totalMaxNanos = Math.max(
                totalMaxNanos,
                total
        );

        observedBlocks += observed;

        voxelChecks += checks;

        newBlocks += update.newBlocks();

        changedBlocks += update.changedBlocks();

        refreshedBlocks += update.refreshedBlocks();

        createdChunks += update.createdChunks();

        evictedChunks += update.evictedChunks();

        if (sampleCount < samples.length) {

            samples[sampleCount++] = total;
        }
    }

    public boolean hasSamples() {

        return scans > 0;
    }

    public String format(String studentName) {

        if (scans == 0) {

            return "[VISION-PERFORMANCE] No samples";
        }

        return String.format(

                Locale.ROOT,

                "[VISION-PERFORMANCE]"
                        + " Student=%s"
                        + " Scans=%d"
                        + " ScanAvg=%.3fms"
                        + " ScanMax=%.3fms"
                        + " MemoryAvg=%.3fms"
                        + " MemoryMax=%.3fms"
                        + " TotalAvg=%.3fms"
                        + " TotalMax=%.3fms"
                        + " P95=%.3fms"
                        + " TotalTime=%.3fms"
                        + " AvgObserved=%d"
                        + " AvgChecks=%d"
                        + " NewBlocks=%d"
                        + " ChangedBlocks=%d"
                        + " RefreshedBlocks=%d"
                        + " CreatedChunks=%d"
                        + " EvictedChunks=%d",

                studentName,

                scans,

                toMillis(scanTotalNanos) / scans,

                toMillis(scanMaxNanos),

                toMillis(memoryTotalNanos) / scans,

                toMillis(memoryMaxNanos),

                toMillis(
                        scanTotalNanos + memoryTotalNanos
                ) / scans,

                toMillis(totalMaxNanos),

                getP95Millis(),

                toMillis(
                        scanTotalNanos + memoryTotalNanos
                ),

                observedBlocks / scans,

                voxelChecks / scans,

                newBlocks,

                changedBlocks,

                refreshedBlocks,

                createdChunks,

                evictedChunks
        );
    }

    private double getP95Millis() {

        if (sampleCount == 0) {

            return 0.0D;
        }

        long[] sorted =
                Arrays.copyOf(
                        samples,
                        sampleCount
                );

        Arrays.sort(sorted);

        int index =
                (int) Math.ceil(
                        sampleCount * 0.95D
                ) - 1;

        index = Math.max(
                0,
                index
        );

        return toMillis(
                sorted[index]
        );
    }

    private static double toMillis(long nanos) {

        return nanos / 1_000_000.0D;
    }

    public void reset() {

        scans = 0L;

        scanTotalNanos = 0L;

        scanMaxNanos = 0L;

        memoryTotalNanos = 0L;

        memoryMaxNanos = 0L;

        totalMaxNanos = 0L;

        observedBlocks = 0L;

        voxelChecks = 0L;

        newBlocks = 0L;

        changedBlocks = 0L;

        refreshedBlocks = 0L;

        createdChunks = 0L;

        evictedChunks = 0L;

        sampleCount = 0;
    }
}