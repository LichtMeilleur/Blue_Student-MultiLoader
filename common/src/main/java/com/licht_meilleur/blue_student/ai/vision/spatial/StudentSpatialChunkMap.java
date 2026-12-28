package com.licht_meilleur.blue_student.ai.vision.spatial;

import net.minecraft.core.BlockPos;

import java.util.LinkedHashMap;
import java.util.Map;

public final class StudentSpatialChunkMap {

    private final int maxChunks;

    /*
     * 最も古く観測されたチャンクを先頭にする。
     */
    private final LinkedHashMap<
            StudentSpatialChunkPos,
            StudentSpatialChunk
            > chunks = new LinkedHashMap<>();

    private int knownBlockCount;

    private long createdChunkCount;

    private long evictedChunkCount;

    public StudentSpatialChunkMap(int maxChunks) {

        if (maxChunks < 1) {

            throw new IllegalArgumentException(
                    "maxChunks must be positive"
            );
        }

        this.maxChunks = maxChunks;
    }

    /*
     * 認識結果をチャンクへ書き込む。
     */
    public StudentSpatialChunk.WriteResult remember(
            BlockPos pos,
            short flags,
            long gameTime
    ) {

        if (!StudentBlockFlags.isKnown(flags)) {

            return StudentSpatialChunk.WriteResult.IGNORED;
        }

        StudentSpatialChunkPos chunkPos =
                StudentSpatialChunkPos.from(pos);

        StudentSpatialChunk chunk =
                chunks.get(chunkPos);

        if (chunk == null) {

            /*
             * 上限に達した場合は、
             * 最も古いチャンクを破棄する。
             */
            while (chunks.size() >= maxChunks) {

                evictOldest();
            }

            chunk = new StudentSpatialChunk(
                    chunkPos
            );

            chunks.put(
                    chunkPos,
                    chunk
            );

            createdChunkCount++;

        } else if (
                chunk.lastObservedTime() != gameTime
        ) {

            /*
             * 新しい観測を受けたチャンクを末尾へ移動。
             *
             * 同じtick内では何度も移動させない。
             */
            chunks.remove(chunkPos);

            chunks.put(
                    chunkPos,
                    chunk
            );
        }

        StudentSpatialChunk.WriteResult result =
                chunk.remember(

                        StudentSpatialChunkPos.localIndex(pos),

                        flags,

                        gameTime
                );

        if (result == StudentSpatialChunk.WriteResult.NEW) {

            knownBlockCount++;
        }

        return result;
    }

    /*
     * 記憶の検索。
     *
     * 存在しないチャンクを検索しても
     * 新しいチャンクは生成しない。
     */
    public short getFlags(BlockPos pos) {

        StudentSpatialChunk chunk =
                chunks.get(
                        StudentSpatialChunkPos.from(pos)
                );

        if (chunk == null) {

            return StudentBlockFlags.UNKNOWN;
        }

        return chunk.getFlags(
                StudentSpatialChunkPos.localIndex(pos)
        );
    }

    public long getAgeTicks(
            BlockPos pos,
            long gameTime
    ) {

        StudentSpatialChunk chunk =
                chunks.get(
                        StudentSpatialChunkPos.from(pos)
                );

        if (chunk == null) {

            return Long.MAX_VALUE;
        }

        return chunk.getAgeTicks(

                StudentSpatialChunkPos.localIndex(pos),

                gameTime
        );
    }

    private void evictOldest() {

        var iterator =
                chunks.entrySet().iterator();

        if (!iterator.hasNext()) {

            return;
        }

        var entry = iterator.next();

        knownBlockCount -=
                entry.getValue().knownCount();

        iterator.remove();

        evictedChunkCount++;
    }

    public Map<
            StudentSpatialChunkPos,
            StudentSpatialChunk
            > getChunksView() {

        return java.util.Collections.unmodifiableMap(
                chunks
        );
    }

    public int chunkCount() {

        return chunks.size();
    }

    public int maxChunks() {

        return maxChunks;
    }

    public int knownBlockCount() {

        return knownBlockCount;
    }

    public long createdChunkCount() {

        return createdChunkCount;
    }

    public long evictedChunkCount() {

        return evictedChunkCount;
    }

    public long estimatedPayloadBytes() {

        return (long) chunks.size()

                * StudentSpatialChunk.payloadBytes();
    }

    public double occupancy() {

        if (chunks.isEmpty()) {

            return 0.0D;
        }

        return (double) knownBlockCount

                / ((long) chunks.size()
                * StudentSpatialChunkPos.CELL_COUNT);
    }

    public void clear() {

        chunks.clear();

        knownBlockCount = 0;

        createdChunkCount = 0;

        evictedChunkCount = 0;
    }
}