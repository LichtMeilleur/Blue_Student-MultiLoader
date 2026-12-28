package com.licht_meilleur.blue_student.ai.vision.memory;

import com.licht_meilleur.blue_student.ai.vision.StudentVisionSnapshot;

import com.licht_meilleur.blue_student.ai.vision.spatial.StudentSpatialChunk;
import com.licht_meilleur.blue_student.ai.vision.spatial.StudentSpatialChunkMap;

import net.minecraft.core.BlockPos;

import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Objects;

public final class StudentSpatialMemory {

    /*
     * 記憶できる空間チャンクの上限。
     */
    public static final int DEFAULT_MAX_CHUNKS = 1024;

    private final StudentSpatialChunkMap chunkMap =
            new StudentSpatialChunkMap(
                    DEFAULT_MAX_CHUNKS
            );

    /*
     * 記憶している次元。
     */
    @Nullable
    private String dimensionId;

    /*
     * 最後に記憶へ反映した視覚認識時刻。
     */
    private long lastObservationTime =
            Long.MIN_VALUE;

    /*
     * 記憶更新結果。
     */
    public record UpdateResult(

            int newBlocks,

            int changedBlocks,

            int refreshedBlocks,

            long createdChunks,

            long evictedChunks

    ) {
    }

    /*
     * ========================================
     * 次元の管理。
     * ========================================
     */

    public boolean ensureDimension(
            String currentDimension
    ) {

        if (Objects.equals(
                dimensionId,
                currentDimension
        )) {

            return false;
        }

        /*
         * 異なる次元の座標情報を混在させない。
         */
        clear();

        dimensionId = currentDimension;

        return true;
    }

    /*
     * ========================================
     * 視覚認識結果を記憶する。
     * ========================================
     */

    @Nullable
    public UpdateResult remember(

            StudentVisionSnapshot snapshot,

            String currentDimension

    ) {

        ensureDimension(currentDimension);

        /*
         * 同じSnapshotを何度も記憶しない。
         *
         * 視覚認識は毎tick実行されるわけでは
         * ないため、重複更新を防止する。
         */
        if (snapshot.gameTime()
                <= lastObservationTime) {

            return null;
        }

        int newBlocks = 0;

        int changedBlocks = 0;

        int refreshedBlocks = 0;

        long beforeCreated =
                chunkMap.createdChunkCount();

        long beforeEvicted =
                chunkMap.evictedChunkCount();

        /*
         * 実際に認識されたブロックのみ保存する。
         */
        for (Map.Entry<BlockPos, Short> entry
                : snapshot.observedBlocks().entrySet()) {

            StudentSpatialChunk.WriteResult result =

                    chunkMap.remember(

                            entry.getKey(),

                            entry.getValue(),

                            snapshot.gameTime()
                    );

            switch (result) {

                case NEW -> newBlocks++;

                case CHANGED -> changedBlocks++;

                case REFRESHED -> refreshedBlocks++;

                case IGNORED -> {
                }
            }
        }

        lastObservationTime =
                snapshot.gameTime();

        return new UpdateResult(

                newBlocks,

                changedBlocks,

                refreshedBlocks,

                chunkMap.createdChunkCount()
                        - beforeCreated,

                chunkMap.evictedChunkCount()
                        - beforeEvicted
        );
    }

    /*
     * ========================================
     * 記憶情報の取得。
     * ========================================
     */

    public short getFlags(BlockPos pos) {

        return chunkMap.getFlags(pos);
    }

    public long getAgeTicks(

            BlockPos pos,

            long gameTime

    ) {

        return chunkMap.getAgeTicks(

                pos,

                gameTime
        );
    }

    public StudentSpatialChunkMap getChunkMap() {

        return chunkMap;
    }

    @Nullable
    public String getDimensionId() {

        return dimensionId;
    }

    public long getLastObservationTime() {

        return lastObservationTime;
    }

    /*
     * ========================================
     * 記憶の消去。
     * ========================================
     */

    public void clear() {

        chunkMap.clear();

        dimensionId = null;

        lastObservationTime =
                Long.MIN_VALUE;
    }

    /*
     * 身体周辺で直接確認した情報を記憶する。
     *
     * 視覚認識とは異なる認識経路。
     */
    public void rememberBodyBlock(

            BlockPos position,

            short flags,

            long gameTime,

            String currentDimension

    ) {

        ensureDimension(currentDimension);

        chunkMap.remember(

                position,

                flags,

                gameTime
        );
    }
}