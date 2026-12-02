package com.licht_meilleur.blue_student.ai.action.terrain;

import com.licht_meilleur.blue_student.ai.debug.StudentAiDebug;

import com.licht_meilleur.blue_student.ai.movement.terrain.StudentTerrainDecision;
import com.licht_meilleur.blue_student.ai.movement.terrain.StudentTerrainUtil;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

public final class StudentClimbAction {

    /*
     * はしごへの接近速度。
     */
    private static final double APPROACH_SPEED = 1.0D;

    /*
     * 登攀時の垂直速度。
     */
    private static final double CLIMB_SPEED = 0.20D;

    /*
     * はしご中心への水平補正速度。
     */
    private static final double ALIGN_SPEED = 0.10D;

    /*
     * 上端から出口への移動速度。
     */
    private static final double EXIT_SPEED = 0.18D;

    private static final int MAX_ACTION_TICKS = 160;

    private static final double ARRIVAL_DISTANCE = 0.4D;

    private enum Phase {

        APPROACH,

        CLIMBING,

        EXIT
    }

    private final PathfinderMob mob;

    @Nullable
    private Vec3 climbBase;

    @Nullable
    private Vec3 exitPosition;

    @Nullable
    private Phase phase;

    private int actionTicks;

    public StudentClimbAction(PathfinderMob mob) {

        this.mob = mob;
    }

    public boolean isActive() {

        return phase != null;
    }

    /*
     * 登攀を開始する。
     */
    public boolean start(
            StudentTerrainDecision decision
    ) {

        if (isActive()
                || decision.actionStart() == null) {

            return false;
        }

        climbBase = decision.actionStart();

        exitPosition = decision.target();

        phase = Phase.APPROACH;

        actionTicks = 0;

        mob.getNavigation().stop();

        log("START"
                + " Base=" + climbBase
                + " Exit=" + exitPosition);

        return true;
    }

    /*
     * 毎tick実行する。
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

        switch (phase) {

            case APPROACH ->
                    tickApproach();

            case CLIMBING ->
                    tickClimbing();

            case EXIT ->
                    tickExit();
        }
    }

    /*
     * はしごの足元まで移動する。
     */
    private void tickApproach() {

        double distance =
                horizontalDistance(climbBase);

        /*
         * はしごへ取り付いたことを確認。
         */
        if (distance <= 0.3D
                && isTouchingClimbable()) {

            stopMoveControl();

            phase = Phase.CLIMBING;

            log("ATTACHED"
                    + " Position=" + mob.position());

            return;
        }

        mob.getMoveControl().setWantedPosition(

                climbBase.x,

                climbBase.y,

                climbBase.z,

                APPROACH_SPEED
        );
    }

    /*
     * はしごを登る。
     */
    private void tickClimbing() {

        /*
         * 上端に到達したら、
         * 出口への移動に切り替える。
         */
        if (mob.getY() >= exitPosition.y - 0.12D) {

            phase = Phase.EXIT;

            Vec3 motion =
                    mob.getDeltaMovement();

            mob.setDeltaMovement(

                    motion.x,

                    0.22D,

                    motion.z
            );

            log("TOP_REACHED"
                    + " Position=" + mob.position());

            return;
        }

        /*
         * はしごから外れた状態では
         * 上昇させない。
         */
        if (!isTouchingClimbable()) {

            finish(false, "lost_climbable");

            return;
        }

        stopMoveControl();

        /*
         * はしごの中心から横にずれないよう
         * 水平方向を補正する。
         */
        Vec3 correction =
                horizontalCorrection(
                        climbBase,
                        ALIGN_SPEED
                );

        mob.setDeltaMovement(

                correction.x,

                CLIMB_SPEED,

                correction.z
        );

        /*
         * 登攀中に落下距離を蓄積させない。
         */
        mob.fallDistance = 0.0F;
    }

    /*
     * はしごの上端から足場へ移動する。
     */
    private void tickExit() {

        double horizontal =
                horizontalDistance(exitPosition);

        double vertical =
                Math.abs(
                        exitPosition.y - mob.getY()
                );

        if (mob.onGround()

                && horizontal <= ARRIVAL_DISTANCE

                && vertical <= 0.35D) {

            finish(true, "arrived");

            return;
        }

        /*
         * 出口より大きく下へ落ちた場合。
         */
        if (mob.getY() < exitPosition.y - 0.8D) {

            finish(false, "exit_fall");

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
         * まだはしごに触れていて、
         * 足場の高さに達していない場合は
         * 上昇を継続する。
         */
        if (isTouchingClimbable()
                && mob.getY() < exitPosition.y + 0.15D) {

            verticalSpeed =
                    Math.max(
                            verticalSpeed,
                            CLIMB_SPEED
                    );
        }

        mob.setDeltaMovement(

                correction.x,

                verticalSpeed,

                correction.z
        );
    }

    /*
     * 実際に登攀可能ブロックに触れているか。
     */
    private boolean isTouchingClimbable() {

        BlockPos feet =
                BlockPos.containing(
                        mob.position()
                );

        return StudentTerrainUtil.isClimbable(
                mob.level(),
                feet
        );
    }

    /*
     * 水平距離。
     */
    private double horizontalDistance(
            Vec3 target
    ) {

        return Math.hypot(

                target.x - mob.getX(),

                target.z - mob.getZ()
        );
    }

    /*
     * 目的位置を通り過ぎない水平速度。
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

                Math.min(
                        distance,
                        maxSpeed
                )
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

                        + " Position="
                        + mob.position()

                        + " Ticks="
                        + actionTicks
        );

        stop();
    }

    public void stop() {

        phase = null;

        climbBase = null;

        exitPosition = null;

        actionTicks = 0;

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