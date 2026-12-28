package com.licht_meilleur.blue_student.ai_archive.movement;

import com.licht_meilleur.blue_student.ai_archive.movement.route.StudentRouteAction;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

public final class StudentMovementMemory {

    /*
     * 通過地点を記憶する時間。
     */
    private static final int VISITED_MEMORY_TICKS = 120;

    /*
     * 移動失敗地点を記憶する時間。
     */
    private static final int FAILED_MEMORY_TICKS = 200;

    /*
     * 成功した特殊移動を記憶する時間。
     */
    private static final int TERRAIN_MEMORY_TICKS = 600;

    /*
     * 記憶容量の上限。
     */
    private static final int MAX_MEMORY_SIZE = 128;

    private final Map<BlockPos, Long> visitedPositions =
            new HashMap<>();

    private final Map<BlockPos, Long> failedPositions =
            new HashMap<>();

    private final Map<TerrainKey, TerrainMemory> terrainHistory =
            new HashMap<>();

    @Nullable
    private Level currentLevel;

    @Nullable
    private Vec3 lastRecordedPosition;

    private Vec3 lastMovementDirection =
            Vec3.ZERO;

    /*
     * 特殊移動の開始地点・終了地点・種類。
     */
    public record TerrainKey(

            BlockPos start,

            BlockPos destination,

            StudentRouteAction action

    ) {
    }

    public record TerrainMemory(

            boolean success,

            long expiryTime

    ) {
    }

    /*
     * 毎tick更新する。
     */
    public void tick(

            Level level,

            Vec3 position,

            long now

    ) {

        /*
         * 次元が変わった場合は地形記憶を初期化。
         */
        if (currentLevel != level) {

            clear();

            currentLevel = level;
        }

        visitedPositions.entrySet().removeIf(
                entry -> entry.getValue() <= now
        );

        failedPositions.entrySet().removeIf(
                entry -> entry.getValue() <= now
        );

        terrainHistory.entrySet().removeIf(
                entry -> entry.getValue().expiryTime() <= now
        );

        if (lastRecordedPosition == null) {

            lastRecordedPosition = position;

            rememberVisited(position, now);

            return;
        }

        Vec3 difference =
                position.subtract(
                        lastRecordedPosition
                );

        /*
         * 小さな位置変化は記録しない。
         */
        if (difference.lengthSqr() < 0.25D) {

            return;
        }

        Vec3 horizontal = new Vec3(

                difference.x,

                0.0D,

                difference.z
        );

        if (horizontal.lengthSqr() > 0.0001D) {

            lastMovementDirection =
                    horizontal.normalize();
        }

        lastRecordedPosition = position;

        rememberVisited(position, now);
    }

    public void rememberVisited(

            Vec3 position,

            long now

    ) {

        visitedPositions.put(

                BlockPos.containing(position),

                now + VISITED_MEMORY_TICKS
        );

        trimPositionMemory(visitedPositions);
    }

    public void rememberFailure(

            Vec3 position,

            long now

    ) {

        failedPositions.put(

                BlockPos.containing(position),

                now + FAILED_MEMORY_TICKS
        );

        trimPositionMemory(failedPositions);
    }

    public boolean isRecentlyVisited(

            Vec3 position,

            long now

    ) {

        Long expiry = visitedPositions.get(
                BlockPos.containing(position)
        );

        return expiry != null && expiry > now;
    }

    public boolean isFailedPosition(

            Vec3 position,

            long now

    ) {

        Long expiry = failedPositions.get(
                BlockPos.containing(position)
        );

        return expiry != null && expiry > now;
    }

    /*
     * 特殊地形移動の結果を記録する。
     */
    public void rememberTerrain(

            Vec3 start,

            Vec3 destination,

            StudentRouteAction action,

            boolean success,

            long now

    ) {

        TerrainKey key = new TerrainKey(

                BlockPos.containing(start),

                BlockPos.containing(destination),

                action
        );

        terrainHistory.put(

                key,

                new TerrainMemory(

                        success,

                        now + TERRAIN_MEMORY_TICKS
                )
        );

        while (terrainHistory.size() > MAX_MEMORY_SIZE) {

            TerrainKey oldest =
                    terrainHistory.entrySet()
                            .stream()
                            .min(

                                    Map.Entry.comparingByValue(

                                            java.util.Comparator.comparingLong(
                                                    TerrainMemory::expiryTime
                                            )
                                    )
                            )
                            .map(Map.Entry::getKey)
                            .orElse(null);

            if (oldest == null) {

                break;
            }

            terrainHistory.remove(oldest);
        }
    }

    @Nullable
    public TerrainMemory getTerrainMemory(

            Vec3 start,

            Vec3 destination,

            StudentRouteAction action,

            long now

    ) {

        TerrainKey key = new TerrainKey(

                BlockPos.containing(start),

                BlockPos.containing(destination),

                action
        );

        TerrainMemory memory =
                terrainHistory.get(key);

        if (memory == null

                || memory.expiryTime() <= now) {

            return null;
        }

        return memory;
    }

    /*
     * 移動先の評価に使用する減点値。
     */
    public double getPositionPenalty(

            Vec3 position,

            long now

    ) {

        double penalty = 0.0D;

        if (isRecentlyVisited(position, now)) {

            penalty += 4.0D;
        }

        if (isFailedPosition(position, now)) {

            penalty += 30.0D;
        }

        return penalty;
    }

    public Vec3 getLastMovementDirection() {

        return lastMovementDirection;
    }

    private void trimPositionMemory(
            Map<BlockPos, Long> memory
    ) {

        while (memory.size() > MAX_MEMORY_SIZE) {

            BlockPos oldest =
                    memory.entrySet()
                            .stream()
                            .min(
                                    Map.Entry.comparingByValue()
                            )
                            .map(Map.Entry::getKey)
                            .orElse(null);

            if (oldest == null) {

                break;
            }

            memory.remove(oldest);
        }
    }

    /*
     * 通常の行動変更では呼ばない。
     *
     * 次元変更や明示的な完全初期化時だけ使用。
     */
    public void clear() {

        visitedPositions.clear();

        failedPositions.clear();

        terrainHistory.clear();

        lastRecordedPosition = null;

        lastMovementDirection = Vec3.ZERO;

        currentLevel = null;
    }
}