package com.licht_meilleur.blue_student.ai_archive.core;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class StudentMemory {

    /*
     * 移動に失敗した地点を
     * 160tick（8秒間）記憶する。
     */
    private static final long FAILED_POSITION_TTL = 160L;

    private static final long RECENT_POSITION_TTL = 60L;

    private static final int MAX_REMEMBERED_POSITIONS = 64;

    private final Map<BlockPos, Long>
            failedPositions = new HashMap<>();

    private final Map<BlockPos, Long>
            recentPositions = new HashMap<>();

    @Nullable
    private UUID currentTarget;

    @Nullable
    private Vec3 lastKnownEnemyPosition;

    @Nullable
    private Vec3 movementDestination;

    @Nullable
    private Vec3 progressCheckPosition;

    private long lastProgressTime;

    private long movementStartTime;

    private long lastFireRequestTime = -1L;

    private long lastSeenEnemyTime = -1L;

    private long lastFailureTime = -1L;

    private int consecutiveMoveFailures;

    public void tick(long now) {

        failedPositions.entrySet().removeIf(
                entry -> entry.getValue() <= now
        );

        recentPositions.entrySet().removeIf(
                entry -> entry.getValue() <= now
        );

        /*
         * 十分な時間が経過したら、
         * 以前の失敗を引きずらない。
         */
        if (lastFailureTime >= 0L
                && now - lastFailureTime > FAILED_POSITION_TTL) {

            consecutiveMoveFailures = 0;
        }
    }

    public boolean observe(StudentPerception perception) {

        UUID targetId = perception.hasTarget()
                ? perception.target().getUUID()
                : null;

        boolean changed =
                !java.util.Objects.equals(
                        currentTarget,
                        targetId
                );

        if (changed) {

            currentTarget = targetId;

            lastKnownEnemyPosition = null;

            lastSeenEnemyTime = -1L;

            consecutiveMoveFailures = 0;

            clearMovement();
        }

        if (perception.hasTarget()
                && perception.targetVisible()) {

            lastKnownEnemyPosition =
                    perception.target().position();

            lastSeenEnemyTime =
                    perception.gameTime();
        }

        return changed;
    }

    public void beginMovement(
            Vec3 destination,
            Vec3 currentPosition,
            long now
    ) {

        movementDestination = destination;

        progressCheckPosition = currentPosition;

        movementStartTime = now;

        lastProgressTime = now;
    }

    public void updateMovementProgress(
            Vec3 currentPosition,
            long now
    ) {

        if (movementDestination == null) {
            return;
        }

        if (progressCheckPosition == null) {

            progressCheckPosition =
                    currentPosition;

            lastProgressTime = now;

            return;
        }

        /*
         * 経路が障害物を迂回する場合もあるため、
         * 目的地との直線距離ではなく、
         * 実際に移動できているかで判断する。
         */
        if (currentPosition.distanceToSqr(
                progressCheckPosition
        ) >= 0.35D * 0.35D) {

            progressCheckPosition =
                    currentPosition;

            lastProgressTime = now;
        }
    }

    public boolean isMovementStalled(
            long now
    ) {

        return movementDestination != null
                && now - lastProgressTime >= 24L;
    }

    public boolean isMovementTimedOut(
            long now
    ) {

        return movementDestination != null
                && now - movementStartTime >= 100L;
    }

    public boolean hasReachedDestination(
            Vec3 position
    ) {

        return movementDestination != null
                && movementDestination.distanceToSqr(
                position
        ) <= 0.65D * 0.65D;
    }

    public void markMovementSuccess(
            long now
    ) {

        if (movementDestination != null) {

            remember(
                    recentPositions,
                    BlockPos.containing(
                            movementDestination
                    ),
                    now + RECENT_POSITION_TTL
            );
        }

        consecutiveMoveFailures = 0;

        clearMovement();
    }

    public void markMovementFailure(
            long now
    ) {

        if (movementDestination != null) {

            rememberFailedPosition(
                    BlockPos.containing(
                            movementDestination
                    ),
                    now
            );
        }

        consecutiveMoveFailures =
                Math.min(
                        consecutiveMoveFailures + 1,
                        10
                );

        lastFailureTime = now;

        clearMovement();
    }

    public void rememberFailedPosition(
            BlockPos position,
            long now
    ) {

        remember(
                failedPositions,
                position,
                now + FAILED_POSITION_TTL
        );
    }

    public boolean isFailedPosition(
            BlockPos position,
            long now
    ) {

        Long expire = failedPositions.get(position);

        return expire != null
                && expire > now;
    }

    public boolean isRecentPosition(
            BlockPos position,
            long now
    ) {

        Long expire = recentPositions.get(position);

        return expire != null
                && expire > now;
    }

    private void remember(
            Map<BlockPos, Long> map,
            BlockPos position,
            long expire
    ) {

        if (map.size() >= MAX_REMEMBERED_POSITIONS) {

            map.entrySet()
                    .stream()
                    .min(
                            Map.Entry.comparingByValue()
                    )
                    .ifPresent(
                            entry -> map.remove(
                                    entry.getKey()
                            )
                    );
        }

        map.put(
                position.immutable(),
                expire
        );
    }

    public void recordFireRequest(
            long now
    ) {

        lastFireRequestTime = now;
    }

    public void clearMovement() {

        movementDestination = null;

        progressCheckPosition = null;

        movementStartTime = 0L;

        lastProgressTime = 0L;
    }

    public int getConsecutiveMoveFailures() {

        return consecutiveMoveFailures;
    }

    public long getLastFireRequestTime() {

        return lastFireRequestTime;
    }

    public long getLastSeenEnemyTime() {

        return lastSeenEnemyTime;
    }

    @Nullable
    public Vec3 getMovementDestination() {

        return movementDestination;
    }

    @Nullable
    public Vec3 getLastKnownEnemyPosition() {

        return lastKnownEnemyPosition;
    }
}