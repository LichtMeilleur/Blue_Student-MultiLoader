package com.licht_meilleur.blue_student.ai_archive.escape.controller;

import com.licht_meilleur.blue_student.ai_archive.movement.StudentLocalMovementSensor;
import com.licht_meilleur.blue_student.student.IStudentEntity;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;

public final class StudentReactiveEscapeController {

    private static final double LOOK_AHEAD = 4.0D;

    private static final double MIN_CLEAR_DISTANCE = 2.0D;

    private static final long CHECK_INTERVAL = 2L;

    /*
     * スタック判定。
     */
    private static final long STUCK_TICKS = 12L;

    private static final double PROGRESS_DISTANCE = 0.5D;

    /*
     * 敵が進行方向にいる場合の危険距離。
     */
    private static final double FRONT_DANGER_DISTANCE = 3.5D;

    /*
     * 進行方向を少しずつ確認する。
     */
    private static final int[] TURN_ANGLES = {
            30, 60, 90, 120, 150, 180
    };

    private Vec3 direction = Vec3.ZERO;

    private Vec3 progressPosition = Vec3.ZERO;

    private long lastProgressTime;

    private long nextCheckTime;

    /*
     * 左右の方向転換を安定させる。
     */
    private int preferredTurn = 1;

    public void reset(PathfinderMob mob) {

        direction = Vec3.ZERO;

        progressPosition = mob.position();

        lastProgressTime =
                mob.level().getGameTime();

        nextCheckTime = 0L;

        preferredTurn = 1;
    }

    /*
     * 通行方向を確認して移動する。
     *
     * true  : 反応型移動が可能
     * false : 通れる方向がない
     */
    public boolean tick(

            PathfinderMob mob,

            IStudentEntity student,

            List<? extends LivingEntity> threats,

            double speed
    ) {

        long now =
                mob.level().getGameTime();

        boolean stuck =
                checkStuck(mob, now);

        /*
         * 初回は敵から離れる方向を選択。
         */
        if (direction.lengthSqr() < 1.0E-6D) {

            direction =
                    getInitialDirection(mob, threats);

            nextCheckTime = 0L;
        }

        /*
         * 地形確認。
         */
        if (now >= nextCheckTime || stuck) {

            nextCheckTime =
                    now + CHECK_INTERVAL;

            double clearDistance =
                    StudentLocalMovementSensor
                            .getClearDistance(

                                    mob,

                                    student,

                                    direction,

                                    LOOK_AHEAD
                            );

            boolean frontDanger =
                    isThreatAhead(

                            mob,

                            direction,

                            threats
                    );

            /*
             * 前方が通れる限り、
             * 現在の方向を変更しない。
             */
            if (clearDistance < MIN_CLEAR_DISTANCE

                    || frontDanger

                    || stuck) {

                Vec3 nextDirection =
                        findDirection(

                                mob,

                                student,

                                threats
                        );

                if (nextDirection.lengthSqr()
                        < 1.0E-6D) {

                    stopMovement(mob);

                    return false;
                }

                direction = nextDirection;

                progressPosition = mob.position();

                lastProgressTime = now;
/*
                StudentAiDebug.log(StudentAiDebug.LEGACY_ESCAPE,

                        "[REACTIVE-ESCAPE] TURN "

                                + student.getStudentId()

                                + " Direction="

                                + direction

                                + " Reason="

                                + (
                                stuck
                                        ? "stuck"
                                        : frontDanger
                                          ? "enemy_ahead"
                                          : "obstacle"
                        )
                );

 */
            }
        }

        /*
         * 遠くの目的地は設定しない。
         *
         * 現在の進行方向に対して、
         * MoveControlへ短距離の移動指示を出す。
         */
        double clearDistance =
                StudentLocalMovementSensor
                        .getClearDistance(

                                mob,

                                student,

                                direction,

                                MIN_CLEAR_DISTANCE
                        );

        if (clearDistance < 1.0D) {

            nextCheckTime = 0L;

            stopMovement(mob);

            return false;
        }

        Vec3 wanted =
                mob.position().add(

                        direction.scale(
                                clearDistance
                        )
                );

        mob.getMoveControl().setWantedPosition(

                wanted.x,

                wanted.y,

                wanted.z,

                speed
        );

        return true;
    }

    /*
     * 現在の方向を基準に、
     * 通れる道を順番に確認。
     *
     * 最適解を探すのではなく、
     * 最初に通れる方向を採用する。
     */
    private Vec3 findDirection(

            PathfinderMob mob,

            IStudentEntity student,

            List<? extends LivingEntity> threats
    ) {

        for (int angle : TURN_ANGLES) {

            Vec3 first =
                    StudentLocalMovementSensor
                            .rotateDirection(

                                    direction,

                                    angle * preferredTurn
                            );

            if (canUseDirection(

                    mob,

                    student,

                    first,

                    threats
            )) {

                return first;
            }

            Vec3 second =
                    StudentLocalMovementSensor
                            .rotateDirection(

                                    direction,

                                    -angle * preferredTurn
                            );

            if (canUseDirection(

                    mob,

                    student,

                    second,

                    threats
            )) {

                preferredTurn = -preferredTurn;

                return second;
            }
        }

        return Vec3.ZERO;
    }

    private boolean canUseDirection(

            PathfinderMob mob,

            IStudentEntity student,

            Vec3 candidate,

            List<? extends LivingEntity> threats
    ) {

        if (isThreatAhead(

                mob,

                candidate,

                threats
        )) {

            return false;
        }

        return StudentLocalMovementSensor
                .getClearDistance(

                        mob,

                        student,

                        candidate,

                        LOOK_AHEAD

                ) >= MIN_CLEAR_DISTANCE;
    }

    /*
     * 進行方向に敵が回り込んでいるか。
     *
     * 後方の敵の移動には反応しない。
     */
    private boolean isThreatAhead(

            PathfinderMob mob,

            Vec3 direction,

            List<? extends LivingEntity> threats
    ) {

        for (LivingEntity enemy : threats) {

            if (!enemy.isAlive()

                    || mob.distanceToSqr(enemy)

                    > FRONT_DANGER_DISTANCE
                    * FRONT_DANGER_DISTANCE) {

                continue;
            }

            if (!mob.getSensing().hasLineOfSight(enemy)) {

                continue;
            }

            Vec3 toEnemy =
                    StudentLocalMovementSensor
                            .horizontalDirection(

                                    enemy.position()
                                            .subtract(mob.position())
                            );

            /*
             * 前方およそ60度以内。
             */
            if (direction.dot(toEnemy) > 0.5D) {

                return true;
            }
        }

        return false;
    }

    /*
     * 最初だけ敵から離れる方向を計算する。
     */
    private Vec3 getInitialDirection(

            PathfinderMob mob,

            List<? extends LivingEntity> threats
    ) {

        LivingEntity nearest =
                threats.stream()

                        .filter(LivingEntity::isAlive)

                        .filter(enemy ->
                                mob.getSensing()
                                        .hasLineOfSight(enemy)
                        )

                        .min(

                                Comparator.comparingDouble(
                                        mob::distanceToSqr
                                )
                        )

                        .orElse(null);

        if (nearest != null) {

            Vec3 away =
                    StudentLocalMovementSensor
                            .horizontalDirection(

                                    mob.position()
                                            .subtract(nearest.position())
                            );

            if (away.lengthSqr() > 1.0E-6D) {

                return away;
            }
        }

        Vec3 movement =
                StudentLocalMovementSensor
                        .horizontalDirection(
                                mob.getDeltaMovement()
                        );

        if (movement.lengthSqr() > 1.0E-6D) {

            return movement;
        }

        float yaw = mob.getYRot();

        double radians = Math.toRadians(yaw);

        return new Vec3(

                -Math.sin(radians),

                0.0D,

                Math.cos(radians)
        );
    }

    private boolean checkStuck(

            PathfinderMob mob,

            long now
    ) {

        if (mob.position().distanceToSqr(

                progressPosition

        ) >= PROGRESS_DISTANCE * PROGRESS_DISTANCE) {

            progressPosition = mob.position();

            lastProgressTime = now;

            return false;
        }

        return now - lastProgressTime >= STUCK_TICKS;
    }

    public void stopMovement(PathfinderMob mob) {

        mob.getMoveControl().setWantedPosition(

                mob.getX(),

                mob.getY(),

                mob.getZ(),

                0.0D
        );

        mob.setSpeed(0.0F);
    }

    public Vec3 getDirection() {

        return direction;
    }
}