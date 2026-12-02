package com.licht_meilleur.blue_student.ai.action.terrain;

import com.licht_meilleur.blue_student.ai.debug.StudentAiDebug;
import com.licht_meilleur.blue_student.ai.debug.StudentJumpDebugRenderer;

import com.licht_meilleur.blue_student.ai.movement.terrain.StudentTerrainDecision;
import com.licht_meilleur.blue_student.ai.movement.terrain.jump.StudentJumpPlanner;
import com.licht_meilleur.blue_student.ai.movement.terrain.jump.StudentJumpTrajectory;

import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

public final class StudentJumpAction {

    private static final int MAX_ACTION_TICKS = 50;

    private static final int FAILURE_COOLDOWN = 20;

    private static final double ARRIVAL_DISTANCE = 0.45D;

    private final PathfinderMob mob;

    @Nullable
    private StudentJumpTrajectory trajectory;

    private int actionTicks;

    private boolean leftGround;

    private boolean previousDiscardFriction;

    private long nextAttemptTime;

    public StudentJumpAction(PathfinderMob mob) {

        this.mob = mob;
    }

    public boolean isActive() {

        return trajectory != null;
    }

    public boolean start(StudentTerrainDecision decision) {

        if (isActive() || !mob.onGround()) {

            return false;
        }

        long now = mob.level().getGameTime();

        if (now < nextAttemptTime) {

            return false;
        }

        /*
         * 現在位置から着地点への軌道を計算。
         */
        StudentJumpTrajectory planned =
                StudentJumpPlanner.plan(
                        mob,
                        decision.target()
                );

        if (planned == null) {

            stopGroundMovement();

            nextAttemptTime = now + FAILURE_COOLDOWN;

            log(
                    "NO_TRAJECTORY"

                            + " Origin=" + mob.position()

                            + " Target=" + decision.target()

                            + " Pattern=" + decision.reason()
            );

            return false;
        }

        trajectory = planned;

        actionTicks = 0;

        leftGround = false;

        previousDiscardFriction =
                mob.shouldDiscardFriction();

        /*
         * 通常移動AIによる加速を停止。
         */
        mob.getNavigation().stop();

        stopMovementInput();

        /*
         * バニラのLongJumpと同じ摩擦設定。
         */
        mob.setDiscardFriction(true);

        /*
         * 地面を蹴って自分自身を投射する。
         *
         * 初速設定はここで一度だけ行う。
         */
        mob.setDeltaMovement(
                planned.initialVelocity()
        );

        mob.needsSync = true;

        StudentJumpDebugRenderer.showPrediction(
                mob,
                planned
        );

        log(

                "LAUNCH"

                        + " Pattern=" + decision.reason()

                        + " Origin=" + planned.startPosition()

                        + " Target=" + planned.targetPosition()

                        + " Velocity=" + planned.initialVelocity()

                        + " Angle=" + planned.getLaunchAngle()

                        + " Height=" + planned.getJumpHeight()

                        + " Distance=" + planned.getHorizontalDistance()

                        + " ExpectedTicks=" + planned.flightTicks()
        );

        return true;
    }

    public void tick() {

        if (trajectory == null) {

            return;
        }

        actionTicks++;

        /*
         * 空中では速度を上書きしない。
         * 入力だけを停止する。
         */
        stopMovementInput();

        StudentJumpDebugRenderer.showActualPosition(mob);

        if (!mob.onGround()) {

            leftGround = true;
        }

        if (leftGround && mob.onGround()) {

            Vec3 target =
                    trajectory.targetPosition();

            double horizontalDistance =
                    Math.hypot(
                            mob.getX() - target.x,
                            mob.getZ() - target.z
                    );

            double verticalDistance =
                    Math.abs(
                            mob.getY() - target.y
                    );

            boolean success =

                    horizontalDistance <= ARRIVAL_DISTANCE

                            && verticalDistance <= 0.20D;

            finish(
                    success,
                    success
                            ? "arrived"
                            : "unexpected_landing"
            );

            return;
        }

        /*
         * 飛び立てなかった場合。
         */
        if (!leftGround && actionTicks >= 4) {

            finish(false, "failed_takeoff");

            return;
        }

        if (mob.isInLiquid()) {

            finish(false, "entered_liquid");

            return;
        }

        if (mob.horizontalCollision) {

            /*
             * 想定外の障害物との衝突。
             * 再投射は行わない。
             */
            finish(false, "horizontal_collision");

            return;
        }

        if (mob.verticalCollision
                && !mob.onGround()) {

            finish(false, "vertical_collision");

            return;
        }

        if (actionTicks >= MAX_ACTION_TICKS) {

            finish(false, "timeout");
        }
    }

    private void stopMovementInput() {

        mob.getMoveControl().setWait();

        mob.setSpeed(0.0F);

        mob.xxa = 0.0F;

        mob.yya = 0.0F;

        mob.zza = 0.0F;
    }

    private void stopGroundMovement() {

        mob.getNavigation().stop();

        stopMovementInput();

        if (mob.onGround()) {

            Vec3 motion =
                    mob.getDeltaMovement();

            mob.setDeltaMovement(
                    0.0D,
                    Math.min(motion.y, 0.0D),
                    0.0D
            );
        }
    }

    private void finish(
            boolean success,
            String reason
    ) {

        if (trajectory != null) {

            double predictionError =
                    mob.position().distanceTo(
                            trajectory.landingPosition()
                    );

            log(

                    (success ? "SUCCESS " : "FAILED ")

                            + reason

                            + " Predicted="
                            + trajectory.landingPosition()

                            + " Actual="
                            + mob.position()

                            + " Error="
                            + predictionError

                            + " ExpectedTicks="
                            + trajectory.flightTicks()

                            + " ActualTicks="
                            + actionTicks
            );
        }

        nextAttemptTime =
                mob.level().getGameTime()
                        + (success ? 0 : FAILURE_COOLDOWN);

        stop();
    }

    public void stop() {

        /*
         * 実際にジャンプしていた場合だけ
         * 元の摩擦設定を復元する。
         */
        if (trajectory != null) {

            mob.setDiscardFriction(
                    previousDiscardFriction
            );
        }

        trajectory = null;

        actionTicks = 0;

        leftGround = false;

        stopGroundMovement();
    }

    private void log(String message) {

        StudentAiDebug.log(

                StudentAiDebug.TERRAIN_JUMP,

                "[TERRAIN-LAUNCH] "

                        + mob.getName().getString()

                        + " "

                        + message
        );
    }
}