package com.licht_meilleur.blue_student.ai.movement.action.terrain;

import com.licht_meilleur.blue_student.ai_archive.debug.StudentAiDebug;

import com.licht_meilleur.blue_student.ai_archive.movement.terrain.StudentTerrainDecision;
import com.licht_meilleur.blue_student.ai_archive.movement.terrain.StudentTerrainUtil;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

public final class StudentClimbAction {

    private static final double APPROACH_SPEED = 1.0D;

    private static final double CLIMB_SPEED = 0.20D;

    private static final double ALIGN_SPEED = 0.10D;

    private static final double EXIT_SPEED = 0.18D;

    /*
     * 足場上での低速な位置調整。
     */
    private static final double STABILIZE_SPEED = 0.065D;

    /*
     * 安定化処理を追加したため、
     * 全体の制限時間を少し延長する。
     */
    private static final int MAX_ACTION_TICKS = 200;

    private static final int MAX_STABILIZE_TICKS = 50;

    /*
     * 最終到着判定。
     *
     * 従来の0.4マスから0.10マスへ変更。
     */
    private static final double ARRIVAL_DISTANCE = 0.10D;

    private static final double ARRIVAL_VERTICAL = 0.05D;

    /*
     * 安定状態を連続確認するtick数。
     */
    private static final int REQUIRED_STABLE_TICKS = 3;

    private enum Phase {

        APPROACH,

        JUMP_GRAB,

        CLIMBING,

        EXIT,

        STABILIZE
    }

    private final PathfinderMob mob;
    private final StudentJumpGrabAction jumpGrab;

    @Nullable
    private Vec3 climbBase;

    @Nullable
    private Vec3 exitPosition;

    @Nullable
    private Phase phase;

    private int actionTicks;

    private int stabilizeTicks;

    private int stableTicks;

    private boolean descending;

    private static final double DESCEND_SPEED = 0.15D;

    public StudentClimbAction(PathfinderMob mob) {

        this.mob = mob;
        this.jumpGrab = new StudentJumpGrabAction(mob);
    }

    public boolean isActive() {

        return phase != null;
    }

    /*
     * 登攀開始。
     */
    public boolean start(
            StudentTerrainDecision decision
    ) {

        if (decision.grabPlan() != null) {
            return startJumpGrab(decision);
        }

        if (decision.actionStart() == null) {

            return false;
        }

        return start(

                decision.actionStart(),

                decision.target()
        );
    }


    private boolean startJumpGrab(StudentTerrainDecision decision) {
        if (isActive() || decision.grabPlan() == null) {
            return false;
        }
        if (!jumpGrab.start(decision.grabPlan(), decision.target())) {
            return false;
        }

        descending = false;
        climbBase = decision.grabPlan().entry();
        exitPosition = decision.target();
        phase = Phase.JUMP_GRAB;
        actionTicks = 0;
        stabilizeTicks = 0;
        stableTicks = 0;
        log("START Direction=JUMP_GRAB Entry=" + climbBase + " Exit=" + exitPosition);
        return true;
    }

    private void tickJumpGrab() {
        switch (jumpGrab.tick(exitPosition)) {
            case FLYING -> { }
            case FAILED -> finish(false, "jump_grab_failed");
            case GRABBED -> {
                // 同tickで登攀に接続する。地上に立ち直す必要はない。
                phase = Phase.CLIMBING;
                actionTicks = 0;
                log("HANDOFF Intent=ASCEND Position=" + mob.position());
                tickClimbing();
            }
        }
    }

    /*
     * 上り・下り共通の登攀開始。
     */
    public boolean start(
            Vec3 base,
            Vec3 exit
    ) {

        if (isActive()

                || !mob.onGround()

                || mob.isInLiquid()

                || mob.isPassenger()) {

            return false;
        }

        if (Math.abs(exit.y - base.y) < 0.5D) {

            return false;
        }

        if (!StudentTerrainUtil.isStableStandingPosition(
                mob,
                exit
        )) {

            return false;
        }

        boolean descending =
                exit.y < base.y;

        BlockPos ladder =
                BlockPos.containing(base);

        /*
         * 下りの場合は入口の一段下に
         * 梯子が存在する。
         */
        if (descending) {

            ladder = ladder.below();
        }

        if (!mob.level().hasChunkAt(ladder)

                || !StudentTerrainUtil.isClimbable(
                mob.level(),
                ladder
        )) {

            return false;
        }

        this.descending = descending;

        climbBase = base;

        exitPosition = exit;

        phase = Phase.APPROACH;

        actionTicks = 0;

        stabilizeTicks = 0;

        stableTicks = 0;

        mob.getNavigation().stop();

        log(

                "START"

                        + " Direction="
                        + (descending ? "DOWN" : "UP")

                        + " Entry=" + base

                        + " Exit=" + exit
        );

        return true;
    }

    /*
     * 毎tickの登攀処理。
     */
    public void tick() {

        if (!isActive()

                || climbBase == null

                || exitPosition == null) {

            return;
        }

        actionTicks++;

        if (actionTicks >= MAX_ACTION_TICKS) {

            finish(false, "timeout");

            return;
        }

        /*
         * 登攀中に通常Navigationが
         * 介入しないようにする。
         */
        mob.getNavigation().stop();

        switch (phase) {

            case APPROACH ->
                    tickApproach();

            case JUMP_GRAB ->
                    tickJumpGrab();

            case CLIMBING ->
                    tickClimbing();

            case EXIT ->
                    tickExit();

            case STABILIZE ->
                    tickStabilize();
        }
    }

    /*
     * 梯子・ツタへの接近。
     */
    private void tickApproach() {

        double distance =
                horizontalDistance(climbBase);

        if (distance <= 0.3D

                && isTouchingClimbable()) {

            stopMoveControl();

            mob.setDeltaMovement(Vec3.ZERO);

            phase = Phase.CLIMBING;

            log(
                    "ATTACHED"

                            + " Position=" + mob.position()
            );

            return;
        }

        /*
         * 梯子の上端から下り始める。
         */
        if (descending) {

            if (mob.getY() < climbBase.y - 0.8D

                    && !isTouchingClimbable()) {

                finish(false, "missed_ladder");

                return;
            }

            stopMoveControl();

            Vec3 correction =
                    horizontalCorrection(
                            climbBase,
                            ALIGN_SPEED
                    );

            Vec3 nextPosition =
                    mob.position().add(correction);

            if (!StudentTerrainUtil.hasBodySpace(
                    mob,
                    nextPosition
            )) {

                finish(false, "entry_blocked");

                return;
            }

            /*
             * 重力による下降は維持する。
             */
            mob.setDeltaMovement(

                    correction.x,

                    Math.min(
                            0.0D,
                            mob.getDeltaMovement().y
                    ),

                    correction.z
            );

            return;
        }

        /*
         * 下から登る場合は従来方式。
         */
        mob.getMoveControl().setWantedPosition(

                climbBase.x,

                climbBase.y,

                climbBase.z,

                APPROACH_SPEED
        );
    }

    /*
     * 必要な高さまで登攀する。
     *
     * 必ずしも梯子の最上端まで登らない。
     */
    private void tickClimbing() {


        if (descending) {

            tickDescending();

            return;
        }

        /*
         * 出口の高さまで到達した。
         */
        if (mob.getY() >= exitPosition.y - 0.12D) {

            if (!StudentTerrainUtil
                    .isStableStandingPosition(
                            mob,
                            exitPosition
                    )) {

                finish(false, "exit_changed");

                return;
            }

            phase = Phase.EXIT;

            stopMoveControl();

            Vec3 correction =
                    horizontalCorrection(

                            exitPosition,

                            EXIT_SPEED
                    );

            /*
             * 上端で停止せず、
             * そのまま退出方向へ移動を始める。
             */
            mob.setDeltaMovement(

                    correction.x,

                    0.22D,

                    correction.z
            );

            log(

                    "EXIT_BEGIN"

                            + " Position=" + mob.position()

                            + " Target=" + exitPosition
            );

            return;
        }

        /*
         * 梯子から外れた状態で
         * 上昇させない。
         */
        if (!isTouchingClimbable()) {

            finish(false, "lost_climbable");

            return;
        }

        stopMoveControl();

        Vec3 correction =
                horizontalCorrection(

                        climbBase,

                        ALIGN_SPEED
                );

        /*
         * 次の登攀位置に身体が収まるか。
         */
        Vec3 nextPosition =
                mob.position().add(

                        correction.x,

                        CLIMB_SPEED,

                        correction.z
                );

        if (!StudentTerrainUtil.hasBodySpace(
                mob,
                nextPosition
        )) {

            finish(false, "climb_space_blocked");

            return;
        }

        mob.setDeltaMovement(

                correction.x,

                CLIMB_SPEED,

                correction.z
        );

        mob.fallDistance = 0.0F;
    }


    /*
     * 梯子に沿って下降する。
     */
    private void tickDescending() {

        if (mob.getY() <= exitPosition.y + 0.12D) {

            if (mob.getY() < exitPosition.y - 0.35D) {

                finish(false, "descended_too_far");

                return;
            }

            phase = Phase.EXIT;

            tickDescendingExit();

            return;
        }

        if (!isTouchingClimbable()) {

            finish(false, "lost_climbable");

            return;
        }

        stopMoveControl();

        Vec3 correction =
                horizontalCorrection(

                        climbBase,

                        ALIGN_SPEED
                );

        double verticalSpeed =
                -Math.min(

                        DESCEND_SPEED,

                        mob.getY() - exitPosition.y
                );

        Vec3 nextPosition =
                mob.position().add(

                        correction.x,

                        verticalSpeed,

                        correction.z
                );

        if (!StudentTerrainUtil.hasBodySpace(
                mob,
                nextPosition
        )) {

            finish(false, "descent_space_blocked");

            return;
        }

        mob.setDeltaMovement(

                correction.x,

                verticalSpeed,

                correction.z
        );

        /*
         * 梯子に接触中だけ落下距離をリセット。
         */
        mob.fallDistance = 0.0F;
    }

    /*
     * ========================================
     * 梯子から安全な足場へ退出する。
     * ========================================
     */
    private void tickExit() {


        if (descending) {

            tickDescendingExit();

            return;
        }

        double horizontal =
                horizontalDistance(exitPosition);

        double vertical =

                Math.abs(

                        exitPosition.y

                                - mob.getY()
                );

        /*
         * ここではまだ成功としない。
         *
         * 足場に接触したら安定化へ移行する。
         */
        if (mob.onGround()

                && horizontal <= 0.55D

                && vertical <= 0.15D) {

            phase = Phase.STABILIZE;

            stabilizeTicks = 0;

            stableTicks = 0;

            log(

                    "STABILIZE_BEGIN"

                            + " Position=" + mob.position()

                            + " Target=" + exitPosition
            );

            /*
             * 次tickを待たずに
             * 安定化処理を開始する。
             */
            tickStabilize();

            return;
        }

        if (mob.getY() < exitPosition.y - 0.8D) {

            finish(false, "exit_fall");

            return;
        }

        if (!StudentTerrainUtil
                .isStableStandingPosition(
                        mob,
                        exitPosition
                )) {

            finish(false, "exit_became_unsafe");

            return;
        }

        stopMoveControl();

        Vec3 correction =
                horizontalCorrection(

                        exitPosition,

                        EXIT_SPEED
                );

        Vec3 velocity =
                mob.getDeltaMovement();

        double verticalSpeed = velocity.y;

        /*
         * まだ梯子に触れている場合のみ、
         * 退出に必要な上昇を補助する。
         */
        if (isTouchingClimbable()

                && mob.getY()
                < exitPosition.y + 0.15D) {

            verticalSpeed = Math.max(

                    verticalSpeed,

                    CLIMB_SPEED
            );
        }

        /*
         * 足場より低い位置から、
         * 足場の側面へ無理に進まない。
         */
        if (mob.getY() < exitPosition.y - 0.03D

                && isTouchingClimbable()) {

            correction = Vec3.ZERO;
        }

        mob.setDeltaMovement(

                correction.x,

                verticalSpeed,

                correction.z
        );
    }


    /*
     * 梯子の下端から足場へ退出する。
     */
    private void tickDescendingExit() {

        double horizontal =
                horizontalDistance(exitPosition);

        double vertical =
                Math.abs(
                        mob.getY() - exitPosition.y
                );

        if (mob.onGround()

                && horizontal <= 0.55D

                && vertical <= 0.15D) {

            phase = Phase.STABILIZE;

            stabilizeTicks = 0;

            stableTicks = 0;

            tickStabilize();

            return;
        }

        if (mob.getY() < exitPosition.y - 0.35D) {

            finish(false, "descent_exit_fall");

            return;
        }

        if (!StudentTerrainUtil.isStableStandingPosition(
                mob,
                exitPosition
        )) {

            finish(false, "descent_exit_unsafe");

            return;
        }

        stopMoveControl();

        Vec3 correction =
                horizontalCorrection(

                        exitPosition,

                        EXIT_SPEED
                );

        if (!StudentTerrainUtil.hasBodySpace(

                mob,

                mob.position().add(correction)

        )) {

            finish(false, "descent_exit_blocked");

            return;
        }

        double verticalSpeed =
                mob.getDeltaMovement().y;

        /*
         * 梯子に触れている間は、
         * 退出高度を維持する。
         */
        if (isTouchingClimbable()) {

            verticalSpeed = 0.0D;

            mob.fallDistance = 0.0F;
        }

        mob.setDeltaMovement(

                correction.x,

                verticalSpeed,

                correction.z
        );
    }

    /*
     * ========================================
     * 足場上での身体の安定化。
     * ========================================
     *
     * 接地しているだけでは成功にしない。
     */
    private void tickStabilize() {

        stabilizeTicks++;

        if (stabilizeTicks >= MAX_STABILIZE_TICKS) {

            finish(false, "stabilize_timeout");

            return;
        }

        if (!StudentTerrainUtil
                .isStableStandingPosition(
                        mob,
                        exitPosition
                )) {

            finish(false, "stabilize_target_unsafe");

            return;
        }

        double horizontal =
                horizontalDistance(exitPosition);

        double vertical =
                Math.abs(
                        exitPosition.y - mob.getY()
                );

        // 一時的な接地フラグの変化でEXITへ戻さない。
        // 地面との衝突が再確認されるよう、ごく小さい下向き速度を保つ。
        if (!mob.onGround()) {
            stableTicks = 0;
            if (mob.getY() < exitPosition.y - 0.35D) {
                finish(false, "stabilize_fall");
                return;
            }
            stopMoveControl();
            mob.setDeltaMovement(0.0D,
                    Math.min(-0.08D, mob.getDeltaMovement().y), 0.0D);
            return;
        }

        stopMoveControl();

        boolean stableSupport =
                StudentTerrainUtil
                        .isStableStandingPosition(

                                mob,

                                mob.position()
                        );

        /*
         * 身体全体が安全な足場に乗り、
         * 中央へ到達したことを確認する。
         */
        if (stableSupport

                && horizontal <= ARRIVAL_DISTANCE

                && vertical <= ARRIVAL_VERTICAL) {

            mob.setDeltaMovement(0.0D, -0.08D, 0.0D);

            stableTicks++;

            if (stableTicks >= REQUIRED_STABLE_TICKS) {

                log(

                        "STABILIZED"

                                + " Position=" + mob.position()

                                + " CenterError=" + horizontal

                                + " StableTicks=" + stableTicks
                );

                finish(true, "stable_arrival");
            }

            return;
        }

        stableTicks = 0;

        /*
         * 足場の端から中央へ向かって、
         * 低速で一歩ずつ身体を移動する。
         */
        Vec3 correction =
                horizontalCorrection(

                        exitPosition,

                        STABILIZE_SPEED
                );

        Vec3 nextPosition =
                mob.position().add(correction);


        /*
         * 足場の支持を完全に失う方向には
         * 移動しない。
         */
        if (!StudentTerrainUtil.hasPartialSafeSupport(

                mob,

                nextPosition

        )) {

            finish(false, "stabilize_no_support");

            return;
        }

        /*
         * 中央へ向かう移動中も、
         * 壁などと衝突しないか確認する。
         */
        if (!StudentTerrainUtil.hasClearBodyPath(

                mob,

                mob.position(),

                nextPosition

        )) {

            finish(false, "stabilize_space_blocked");

            return;
        }

        /*
         * 部分的に支持されている状態から
         * 安定した位置へ移動するため、
         * 現在の位置では完全支持を必須にしない。
         */
        mob.setDeltaMovement(

                correction.x,

                Math.min(
                        -0.08D,
                        mob.getDeltaMovement().y
                ),

                correction.z
        );
    }

    /*
     * 登攀可能ブロックに触れているか。
     */
    private boolean isTouchingClimbable() {

        BlockPos feet =
                BlockPos.containing(
                        mob.position()
                );

        return mob.level().hasChunkAt(feet)

                && StudentTerrainUtil.isClimbable(

                mob.level(),

                feet
        );
    }

    private double horizontalDistance(
            Vec3 target
    ) {

        return Math.hypot(

                target.x - mob.getX(),

                target.z - mob.getZ()
        );
    }

    /*
     * 指定位置を通り過ぎない水平速度。
     */
    private Vec3 horizontalCorrection(

            Vec3 target,

            double maxSpeed

    ) {

        Vec3 offset = new Vec3(

                target.x - mob.getX(),

                0.0D,

                target.z - mob.getZ()
        );

        double distance = offset.length();

        if (distance < 0.0001D) {

            return Vec3.ZERO;
        }

        return offset.normalize().scale(

                Math.min(distance, maxSpeed)
        );
    }

    private void stopMoveControl() {

        mob.getMoveControl().setWantedPosition(

                mob.getX(),

                mob.getY(),

                mob.getZ(),

                0.0D
        );

        mob.setSpeed(0.0F);
    }

    private void finish(

            boolean success,

            String reason

    ) {

        log(

                (success ? "SUCCESS " : "FAILED ")

                        + reason

                        + " Position=" + mob.position()

                        + " Ticks=" + actionTicks
        );

        if (success) {

            mob.setDeltaMovement(Vec3.ZERO);
        }

        stop();
    }

    public void stop() {

        jumpGrab.stop();
        phase = null;

        climbBase = null;

        exitPosition = null;

        actionTicks = 0;

        stabilizeTicks = 0;

        stableTicks = 0;

        mob.getNavigation().stop();

        stopMoveControl();
    }

    private void log(String message) {

        StudentAiDebug.log(

                StudentAiDebug.TERRAIN_CLIMB,

                "[TERRAIN-CLIMB] "

                        + mob.getName().getString()

                        + " "

                        + message
        );
    }
}
