package com.licht_meilleur.blue_student.ai.vision.spatial;

public final class StudentSpatialChunk {

    public enum WriteResult {

        IGNORED,

        NEW,

        CHANGED,

        REFRESHED
    }

    private final StudentSpatialChunkPos position;

    /*
     * 0 = UNKNOWN
     *
     * Javaの配列は最初から0で初期化されるため、
     * 白紙マップとしてそのまま利用できる。
     */
    private final short[] flags =
            new short[StudentSpatialChunkPos.CELL_COUNT];

    /*
     * 最後に直接認識したゲームtick。
     */
    private final int[] lastSeenTicks =
            new int[StudentSpatialChunkPos.CELL_COUNT];

    private int knownCount;

    private long lastObservedTime;

    private long revision;

    public StudentSpatialChunk(
            StudentSpatialChunkPos position
    ) {

        this.position = position;
    }

    public WriteResult remember(
            int index,
            short newFlags,
            long gameTime
    ) {

        if (!StudentBlockFlags.isKnown(newFlags)) {
            return WriteResult.IGNORED;
        }

        short previous = flags[index];

        flags[index] = newFlags;

        lastSeenTicks[index] = (int) gameTime;

        lastObservedTime = gameTime;

        if (!StudentBlockFlags.isKnown(previous)) {

            knownCount++;

            revision++;

            return WriteResult.NEW;
        }

        if (previous != newFlags) {

            revision++;

            return WriteResult.CHANGED;
        }

        return WriteResult.REFRESHED;
    }

    public long revision() {

        return revision;
    }

    public short getFlags(int index) {

        return flags[index];
    }

    public boolean isKnown(int index) {

        return StudentBlockFlags.isKnown(
                flags[index]
        );
    }

    public long getAgeTicks(
            int index,
            long currentTime
    ) {

        if (!isKnown(index)) {

            return Long.MAX_VALUE;
        }

        /*
         * intの符号をまたいでも、
         * 短期記憶の経過tickを取得できる。
         */
        return Integer.toUnsignedLong(
                (int) currentTime
                        - lastSeenTicks[index]
        );
    }

    public StudentSpatialChunkPos position() {

        return position;
    }

    public int knownCount() {

        return knownCount;
    }

    public long lastObservedTime() {

        return lastObservedTime;
    }

    /*
     * 配列のデータ部分だけの容量。
     */
    public static int payloadBytes() {

        return StudentSpatialChunkPos.CELL_COUNT

                * (Short.BYTES + Integer.BYTES);
    }
}