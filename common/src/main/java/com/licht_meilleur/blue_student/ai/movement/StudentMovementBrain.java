package com.licht_meilleur.blue_student.ai.movement;

import com.licht_meilleur.blue_student.ai.movement.action.terrain.StudentJumpAction;
import com.licht_meilleur.blue_student.ai.movement.action.terrain.StudentPreciseWalkAction;
import com.licht_meilleur.blue_student.ai.movement.action.terrain.StudentClimbAction;
import com.licht_meilleur.blue_student.ai.movement.route.StudentRouteCandidate;
import com.licht_meilleur.blue_student.ai.movement.route.StudentRoutePlanner;
import com.licht_meilleur.blue_student.ai.noncombat.follow.StudentFollowBrain;
import com.licht_meilleur.blue_student.ai_archive.movement.terrain.StudentTerrainUtil;
import com.licht_meilleur.blue_student.entity.ShirokoEntity;
import com.licht_meilleur.blue_student.student.StudentAiMode;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import java.util.*;

public final class StudentMovementBrain {
    private static final int REPATH_INTERVAL = 10;
    private static final int PRECISE_RETRY_INTERVAL = 20;
    private static final int JUMP_RETRY_INTERVAL = 20;
    private static final int REPORT_INTERVAL = 40;
    private final PathfinderMob mob;
    private final StudentRoutePlanner routePlanner;
    private final StudentPreciseWalkAction preciseWalkAction;
    private final StudentJumpAction jumpAction;
    private final StudentClimbAction climbAction;
    private final ArrayDeque<BlockPos> preciseSteps = new ArrayDeque<>();
    private Vec3 preciseTarget;
    private boolean terrainNavigationActive;
    private long nextWarpAttemptTime;
    private static final int WARP_RETRY_INTERVAL = 20;
    private long nextRepathTime, nextReportTime, nextPreciseAttemptTime,
            nextJumpAttemptTime, nextClimbAttemptTime;

    public StudentMovementBrain(PathfinderMob mob) {
        this.mob = mob;
        this.routePlanner = new StudentRoutePlanner(mob);
        this.preciseWalkAction = new StudentPreciseWalkAction(mob);
        this.jumpAction = new StudentJumpAction(mob);
        this.climbAction = new StudentClimbAction(mob);
    }

    public void tick(Vec3 destination, double speed, boolean destinationChanged) {
        if (isSpecialMoving()) {
            tickSpecialMovement();
            return;
        }
        long now = mob.level().getGameTime();
        // 目的地を指定する機能と移動機能を分離。
        // 追従・警備・トランシーバーに共通の地形Navigationを使用する。
        boolean terrainNavigation = mob instanceof ShirokoEntity;
        if (terrainNavigation != terrainNavigationActive) {
            clearPrecise();
            terrainNavigationActive = terrainNavigation;
            nextRepathTime = 0L;
            nextPreciseAttemptTime = 0L;
        }
        // 再合流は独立した行動。空中の特殊移動中には実行しない。
        if (mob instanceof ShirokoEntity student
                && tryRejoinWarp(student, now)) {
            return;
        }
        if (preciseWalkAction.isActive()) {
            if (mob instanceof ShirokoEntity student) {
                var result = preciseWalkAction.tick(position -> isRecognizedWalkPosition(student, position));
                if (result == StudentPreciseWalkAction.Status.ARRIVED) {
                    preciseWalkAction.stop();
                    // 移動中に目的地が大きく変化した場合は次の一歩を再検討。
                    if (preciseTarget == null || preciseTarget.distanceToSqr(destination) > 4.0D
                            || destinationChanged || preciseSteps.isEmpty()) {
                        clearPrecise();
                        nextRepathTime = 0L;
                    } else if (!startNextPrecise(student)) {
                        clearPrecise();
                        nextPreciseAttemptTime = now + PRECISE_RETRY_INTERVAL;
                        nextRepathTime = 0L;
                    }
                } else if (result == StudentPreciseWalkAction.Status.FAILED) {
                    clearPrecise();
                    nextPreciseAttemptTime = now + PRECISE_RETRY_INTERVAL;
                    nextRepathTime = 0L;
                }
            } else {
                clearPrecise();
            }
            return;
        }
        if (now < nextRepathTime && !destinationChanged) return;
        nextRepathTime = now + REPATH_INTERVAL;
        if (terrainNavigation && mob instanceof ShirokoEntity student) {
            moveWithTerrain(student, destination, speed);
        } else {
            navigateNormally(destination, speed);
        }
    }

    /**
     * 同一次元・FOLLOW中だけの安全な再合流。
     * 着地済みオーナーの同じ高さにある候補を探す。
     * 崖下を検索してワープ先にすることはない。
     */
    private boolean tryRejoinWarp(ShirokoEntity student, long now) {
        if (now < nextWarpAttemptTime
                || student.hasTransceiverCommand()
                || student.getEffectiveAiMode() != StudentAiMode.FOLLOW
                || student.isLifeLockedForGoal()
                || !student.isAlive() || student.isRemoved()
                || student.level().isClientSide()
                || student.isPassenger() || !student.onGround()) {
            return false;
        }
        Player owner = student.getOwnerPlayer();
        if (!StudentFollowBrain.shouldRejoinByWarp(student, owner)) return false;
        nextWarpAttemptTime = now + WARP_RETRY_INTERVAL;

        // 負座標での微小誤差も考慮。候補はオーナーと同じ高さのみ。
        BlockPos center = StudentTerrainUtil.feetPos(owner.position());
        Vec3 best = null;
        double bestScore = Double.POSITIVE_INFINITY;
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                int radius = Math.max(Math.abs(dx), Math.abs(dz));
                if (radius < 2) continue;
                BlockPos feet = new BlockPos(center.getX() + dx, center.getY(), center.getZ() + dz);
                if (!mob.level().hasChunkAt(feet)
                        || !mob.level().hasChunkAt(feet.below())
                        || !mob.level().hasChunkAt(feet.above())
                        || !mob.level().getWorldBorder().isWithinBounds(feet)) continue;
                Vec3 pos = StudentTerrainUtil.centerOf(feet);
                // 実際の身体AABB・全9点の支持面・危険ブロック・液体を確認。
                if (!StudentTerrainUtil.isStableStandingPosition(mob, pos)) continue;
                if (pos.distanceToSqr(owner.position()) < 2.0D * 2.0D) continue;
                double score = pos.distanceToSqr(owner.position());
                if (score < bestScore) {
                    bestScore = score;
                    best = pos;
                }
            }
        }
        if (best == null) {
            System.out.println("[STUDENT-REJOIN] WAIT_NO_SAFE_LANDING Owner=" + owner.position());
            return false;
        }
        if (!StudentFollowBrain.shouldRejoinByWarp(student, owner)
                || !StudentTerrainUtil.isStableStandingPosition(mob, best)) return false;

        clearPrecise();
        mob.getNavigation().stop();
        Vec3 from = mob.position();
        // 同一次元内の座標変更。強制転送時も既存のEntityと所有者を保持。
        mob.setPos(best.x, best.y, best.z);
        mob.setDeltaMovement(Vec3.ZERO);
        mob.fallDistance = 0.0F;
        nextRepathTime = now + REPATH_INTERVAL;
        System.out.println("[STUDENT-REJOIN] WARP From=" + from + " To=" + best
                + " Owner=" + owner.position());
        return true;
    }

    private void moveWithTerrain(ShirokoEntity student, Vec3 destination, double speed) {
        boolean followingOwner = student.getEffectiveAiMode() == StudentAiMode.FOLLOW
                && !student.hasTransceiverCommand();
        // 固定地点はプレイヤーの飛行状態や位置とは無関係。
        // 追従専門思考と同じ条件で、空中の目標かどうかを判断する。
        // 梯子を登るオーナーは高度を追う。
        boolean directAllowed = true;
        if (followingOwner) {
            Player owner = student.getOwnerPlayer();
            if (owner == null || !owner.isAlive() || owner.isSpectator() || owner.level() != mob.level()) {
                mob.getNavigation().stop();
                return;
            }
            directAllowed = !StudentFollowBrain.usesGroundProjection(owner);
        }
        if (!mob.onGround() && !mob.isInLiquid()) return;
        long now = mob.level().getGameTime();
        boolean allowJump = now >= nextJumpAttemptTime;
        boolean allowClimb = now >= nextClimbAttemptTime;
        // createPathは現在の経路を再利用する場合があるため、
        // 比較前に旧Navigationだけ解除する。速度や座標は上書きしない。
        mob.getNavigation().stop();
        List<StudentRouteCandidate> candidates = routePlanner.plan(student, directAllowed, destination, speed,
                now >= nextPreciseAttemptTime, allowJump, allowClimb);
        if (allowJump) nextJumpAttemptTime = now + JUMP_RETRY_INTERVAL;
        if (allowClimb) nextClimbAttemptTime = now + 20L;

        for (StudentRouteCandidate candidate : candidates) {
            boolean started = switch (candidate.action()) {
                case WALK -> routePlanner.startWalk(student, candidate, destination, speed);
                case JUMP -> candidate.trajectory() != null
                        && jumpAction.start(candidate.trajectory(), "compared_terrain_jump");
                case CLIMB -> candidate.climb() != null
                        && climbAction.start(candidate.climb().entry(), candidate.climb().exit());
                case PRECISE_WALK -> {
                    clearPrecise();
                    preciseTarget = destination;
                    preciseSteps.addAll(candidate.preciseSteps());
                    boolean ok = startNextPrecise(student);
                    if (!ok) {
                        clearPrecise();
                        nextPreciseAttemptTime = now + PRECISE_RETRY_INTERVAL;
                    }
                    yield ok;
                }
            };
            if (started) {
                reportSelection(destination, candidates, candidate);
                return;
            }
        }
        mob.getNavigation().stop();
        mob.getLookControl().setLookAt(destination.x, mob.getEyeY(), destination.z);
        reportSelection(destination, candidates, null);
    }

    private boolean startNextPrecise(ShirokoEntity student) {
        BlockPos next = preciseSteps.pollFirst();
        if (next == null || !isRecognizedWalkPosition(student,
                new Vec3(next.getX() + 0.5D, next.getY() + 1.0D, next.getZ() + 0.5D))) {
            return false;
        }
        return preciseWalkAction.start(next);
    }

    private void clearPrecise() {
        preciseWalkAction.stop();
        preciseSteps.clear();
        preciseTarget = null;
    }

    private void reportSelection(Vec3 target, List<StudentRouteCandidate> candidates, StudentRouteCandidate selected) {
        long now = mob.level().getGameTime();
        // 特殊移動の選択は毎回記録。通常歩行・待機のログは間引く。
        if (now < nextReportTime && (selected == null || selected.action() == StudentRouteCandidate.Action.WALK)) return;
        nextReportTime = now + REPORT_INTERVAL;
        StringJoiner summary = new StringJoiner(", ");
        for (var c : candidates) {
            summary.add(String.format(Locale.ROOT, "%s[R%d]:%.1f(t=%.1f)",
                    c.action(), c.region(), c.score(), c.estimatedTicks()));
        }
        String purpose = mob instanceof ShirokoEntity student
                ? (student.hasTransceiverCommand() ? "RALLY" : student.getEffectiveAiMode().name())
                : "NORMAL";
        String targetMode = "XYZ";
        if ("FOLLOW".equals(purpose) && mob instanceof ShirokoEntity student) {
            Player owner = student.getOwnerPlayer();
            if (owner != null && StudentFollowBrain.usesGroundProjection(owner)) {
                targetMode = "HORIZONTAL";
            }
        }
        System.out.println("[STUDENT-ROUTE] Student=" + mob.getName().getString()
                + " Purpose=" + purpose + " TargetMode=" + targetMode
                + " Origin=" + mob.position() + " Target=" + target
                + " Selected=" + (selected == null ? "WAIT_SAFE_POSITION"
                : selected.action() + "[R" + selected.region() + "] " + selected.destination())
                + " Candidates=" + summary);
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

    private boolean isRecognizedWalkPosition(
            ShirokoEntity student,
            Vec3 position
    ) {
        var analysis = student.getLatestTerrainAnalysis();
        if (analysis == null) {
            return false;
        }
        BlockPos floor = BlockPos.containing(
                position.x,
                position.y - 0.05D,
                position.z
        );
        return analysis.connectedArea().contains(floor);
    }

    public boolean isMoving() {
        return jumpAction.isActive()
                || climbAction.isActive()
                || preciseWalkAction.isActive()
                || !mob.getNavigation().isDone();
    }

    public void stop() {
        if (jumpAction.isActive()) {
            jumpAction.stop();
        }
        if (climbAction.isActive()) {
            climbAction.stop();
        }
        clearPrecise();
        mob.getNavigation().stop();
        nextRepathTime = 0L;
        nextPreciseAttemptTime = 0L;
        nextJumpAttemptTime = 0L;
        nextClimbAttemptTime = 0L;
        terrainNavigationActive = false;
    }

    public boolean isJumping() {
        return jumpAction.isActive();
    }

    public void tickJump() {
        if (!jumpAction.isActive()) {
            return;
        }
        jumpAction.tick();
        if (!jumpAction.isActive()) {
            nextRepathTime = 0L;
        }
    }

    public boolean isSpecialMoving() {
        return jumpAction.isActive()
                || climbAction.isActive();
    }

    public void tickSpecialMovement() {
        if (jumpAction.isActive()) {
            tickJump();
            return;
        }
        if (climbAction.isActive()) {
            climbAction.tick();
            if (!climbAction.isActive()) {
                nextRepathTime = 0L;
            }
        }
    }
}
