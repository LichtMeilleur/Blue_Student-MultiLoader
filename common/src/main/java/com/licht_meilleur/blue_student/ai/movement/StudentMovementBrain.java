package com.licht_meilleur.blue_student.ai.movement;

import com.licht_meilleur.blue_student.ai.noncombat.follow.StudentFollowBrain;

import com.licht_meilleur.blue_student.ai_archive.movement.StudentMovementMemory;
import com.licht_meilleur.blue_student.ai_archive.movement.action.StudentRouteExecutor;
import com.licht_meilleur.blue_student.ai_archive.movement.route.StudentRouteAction;
import com.licht_meilleur.blue_student.ai_archive.movement.terrain.StudentTerrainUtil;

import com.licht_meilleur.blue_student.entity.ShirokoEntity;
import com.licht_meilleur.blue_student.student.StudentAiMode;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public final class StudentMovementBrain {

    private static final int REPATH_INTERVAL = 10;

    private static final int RETRY_INTERVAL = 20;

    private static final int WARP_RETRY_INTERVAL = 20;

    private static final double ARRIVAL_DISTANCE = 0.5D;

    private final PathfinderMob mob;

    /*
     * アーカイブ前の移動機能を再利用する。
     * 旧MovementBrainや追従マーカーは利用しない。
     */
    private final StudentRouteExecutor routeExecutor;

    private final StudentMovementMemory movementMemory;

    private long nextRepathTime;

    private long nextRetryTime;

    private long nextWarpAttemptTime;

    private long lastExecutorTick = Long.MIN_VALUE;

    public StudentMovementBrain(PathfinderMob mob) {

        this.mob = mob;

        this.movementMemory =
                new StudentMovementMemory();

        this.routeExecutor =
                new StudentRouteExecutor(mob);

        this.routeExecutor.setMovementMemory(
                movementMemory
        );

        this.routeExecutor.setTerrainPermissions(
                true,
                true,
                true
        );
    }

    /*
     * ========================================
     * 総括脳からの移動要求。
     * ========================================
     */

    public void tick(
            Vec3 destination,
            double speed,
            boolean destinationChanged
    ) {

        long now = mob.level().getGameTime();

        /*
         * まずシロコで検証する。
         */
        if (!(mob instanceof ShirokoEntity student)) {

            if (destinationChanged
                    || now >= nextRepathTime) {

                nextRepathTime =
                        now + REPATH_INTERVAL;

                navigateNormally(
                        destination,
                        speed
                );
            }

            return;
        }

        /*
         * ジャンプ・登攀・下降などの途中では、
         * 新しい移動方法へ切り替えない。
         */
        if (routeExecutor.isTerrainMoving()) {

            tickExecutor();

            return;
        }

        /*
         * 長距離追従時の安全な再合流。
         */
        if (tryRejoinWarp(student, now)) {
            return;
        }

        /*
         * 目的地は専門思考から受け取る。
         * オーナーの移動マーカーは使用しない。
         */
        if (destinationChanged
                || now >= nextRepathTime
                || routeExecutor.getDestination() == null) {

            nextRepathTime =
                    now + REPATH_INTERVAL;

            routeExecutor.moveTo(
                    destination,
                    speed,
                    ARRIVAL_DISTANCE
            );
        }

        /*
         * 一度失敗しても追従を諦めない。
         * 一定時間後に再探索する。
         */
        if (routeExecutor.hasFailed()
                && now >= nextRetryTime) {

            nextRetryTime =
                    now + RETRY_INTERVAL;

            routeExecutor.requestReplan();

            System.out.println(
                    "[STUDENT-MOVEMENT] RETRY"
                            + " Position=" + mob.position()
                            + " Target=" + destination
            );
        }

        tickExecutor();
    }

    /*
     * 経路実行器は毎tick更新する。
     * 同じtickに複数回更新されることを防ぐ。
     */

    private void tickExecutor() {

        long now = mob.level().getGameTime();

        if (lastExecutorTick == now) {
            return;
        }

        lastExecutorTick = now;

        movementMemory.tick(
                mob.level(),
                mob.position(),
                now
        );

        routeExecutor.tick();
    }

    private void navigateNormally(
            Vec3 destination,
            double speed
    ) {

        boolean accepted =
                mob.getNavigation().moveTo(
                        destination.x,
                        destination.y,
                        destination.z,
                        speed
                );

        if (!accepted) {
            mob.getNavigation().stop();
        }
    }

    /*
     * ========================================
     * 安全な再合流。
     * ========================================
     */

    private boolean tryRejoinWarp(
            ShirokoEntity student,
            long now
    ) {

        if (now < nextWarpAttemptTime
                || student.hasTransceiverCommand()
                || student.getEffectiveAiMode()
                != StudentAiMode.FOLLOW
                || student.isLifeLockedForGoal()
                || !student.isAlive()
                || student.isRemoved()
                || student.level().isClientSide()
                || student.isPassenger()
                || !student.onGround()
                || routeExecutor.isTerrainMoving()) {

            return false;
        }

        Player owner = student.getOwnerPlayer();

        if (owner == null
                || !StudentFollowBrain.shouldRejoinByWarp(
                student,
                owner
        )) {

            return false;
        }

        nextWarpAttemptTime =
                now + WARP_RETRY_INTERVAL;

        BlockPos center =
                StudentTerrainUtil.feetPos(
                        owner.position()
                );

        Vec3 best = null;

        double bestScore =
                Double.POSITIVE_INFINITY;

        /*
         * オーナーと同じ高さの、
         * 周辺2～3マスを確認する。
         */
        for (int dx = -3; dx <= 3; dx++) {

            for (int dz = -3; dz <= 3; dz++) {

                int radius =
                        Math.max(
                                Math.abs(dx),
                                Math.abs(dz)
                        );

                if (radius < 2) {
                    continue;
                }

                BlockPos feet = new BlockPos(
                        center.getX() + dx,
                        center.getY(),
                        center.getZ() + dz
                );

                if (!mob.level().hasChunkAt(feet)
                        || !mob.level().hasChunkAt(feet.above())
                        || !mob.level().hasChunkAt(feet.below())
                        || !mob.level().getWorldBorder()
                        .isWithinBounds(feet)) {

                    continue;
                }

                Vec3 position =
                        StudentTerrainUtil.centerOf(feet);

                if (!StudentTerrainUtil
                        .isStableStandingPosition(
                                mob,
                                position
                        )) {

                    continue;
                }

                double score =
                        position.distanceToSqr(
                                owner.position()
                        );

                if (score < 4.0D) {
                    continue;
                }

                if (score < bestScore) {

                    bestScore = score;

                    best = position;
                }
            }
        }

        if (best == null) {

            System.out.println(
                    "[STUDENT-REJOIN] WAIT_NO_SAFE_LANDING"
                            + " Owner=" + owner.position()
            );

            return false;
        }

        if (!StudentFollowBrain.shouldRejoinByWarp(
                student,
                owner
        ) || !StudentTerrainUtil.isStableStandingPosition(
                mob,
                best
        )) {

            return false;
        }

        routeExecutor.stop();

        mob.getNavigation().stop();

        Vec3 previous = mob.position();

        mob.setPos(
                best.x,
                best.y,
                best.z
        );

        mob.setDeltaMovement(Vec3.ZERO);

        mob.fallDistance = 0.0F;

        nextRepathTime = 0L;

        System.out.println(
                "[STUDENT-REJOIN] WARP"
                        + " From=" + previous
                        + " To=" + best
        );

        return true;
    }

    /*
     * ========================================
     * 状態確認。
     * ========================================
     */

    public boolean isMoving() {

        return routeExecutor.isMoving()
                || routeExecutor.isPreciseWalking()
                || !mob.getNavigation().isDone();
    }

    public boolean isSpecialMoving() {

        return routeExecutor.isTerrainMoving();
    }

    public boolean isJumping() {

        var step = routeExecutor.getActiveStep();

        return routeExecutor.isTerrainMoving()
                && step != null
                && step.action() == StudentRouteAction.JUMP;
    }

    public void tickJump() {

        if (isJumping()) {
            tickExecutor();
        }
    }

    public void tickSpecialMovement() {

        if (routeExecutor.isTerrainMoving()) {
            tickExecutor();
        }
    }

    /*
     * ========================================
     * 移動停止。
     * ========================================
     */

    public void stop() {

        routeExecutor.stop();

        mob.getNavigation().stop();

        nextRepathTime = 0L;

        nextRetryTime = 0L;
    }
}