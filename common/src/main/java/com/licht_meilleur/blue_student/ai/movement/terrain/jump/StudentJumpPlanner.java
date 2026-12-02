package com.licht_meilleur.blue_student.ai.movement.terrain.jump;

import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

public final class StudentJumpPlanner {

    private static final int MIN_FLIGHT_TICKS = 4;

    private static final int MAX_FLIGHT_TICKS = 30;

    private static final double MAX_SEARCH_DISTANCE = 8.0D;

    /*
     * 着地判定のため、
     * 目標よりわずかに低い地点まで投射する。
     */
    private static final double LANDING_MARGIN = 0.06D;

    private StudentJumpPlanner() {
    }

    @Nullable
    public static StudentJumpTrajectory plan(

            PathfinderMob mob,

            Vec3 target

    ) {

        if (!mob.onGround()
                || mob.isInLiquid()
                || mob.isPassenger()
                || mob.isNoGravity()) {

            return null;
        }

        /*
         * 通常と異なる重力処理を持つ効果は
         * 今回の試験実装では除外する。
         */
        if (mob.hasEffect(MobEffects.LEVITATION)
                || mob.hasEffect(MobEffects.SLOW_FALLING)) {

            return null;
        }

        StudentJumpProfile profile =
                StudentJumpProfile.capture(mob);

        if (profile.gravity() <= 0.0D
                || profile.jumpStrength() <= 0.0D) {

            return null;
        }

        Vec3 start = mob.position();

        Vec3 difference = target.subtract(start);

        double horizontalDistance =
                difference.horizontalDistance();

        if (horizontalDistance < 0.1D
                || horizontalDistance > MAX_SEARCH_DISTANCE) {

            return null;
        }

        if (difference.y > profile.getMaximumJumpHeight()) {

            return null;
        }

        Vec3 direction = new Vec3(
                difference.x,
                0.0D,
                difference.z
        ).normalize();

        StudentJumpTrajectory best = null;

        double bestScore =
                Double.POSITIVE_INFINITY;

        /*
         * 滞空時間を変えて、
         * 必要な初速を逆算する。
         */
        for (int ticks = MIN_FLIGHT_TICKS;
             ticks <= MAX_FLIGHT_TICKS;
             ticks++) {

            double horizontalSpeed =
                    horizontalDistance / ticks;

            double verticalSpeed =

                    (difference.y - LANDING_MARGIN) / ticks

                            + profile.gravity()
                            * (ticks - 1)
                            * 0.5D;

            /*
             * 身体能力を超える投射は禁止。
             */
            if (!profile.canLaunch(
                    horizontalSpeed,
                    verticalSpeed
            )) {

                continue;
            }

            /*
             * 着地点には下降しながら到達すること。
             */
            double finalVerticalSpeed =
                    verticalSpeed
                            - profile.gravity()
                            * (ticks - 1);

            if (finalVerticalSpeed >= 0.0D) {

                continue;
            }

            Vec3 velocity = new Vec3(

                    direction.x * horizontalSpeed,

                    verticalSpeed,

                    direction.z * horizontalSpeed
            );

            StudentJumpTrajectory trajectory =
                    StudentJumpSimulator.simulate(

                            mob,

                            start,

                            target,

                            velocity,

                            profile
                    );

            if (trajectory == null) {

                continue;
            }

            /*
             * なるべく低く、短時間で、
             * 小さな力で飛び越える軌道を優先。
             */
            double score =

                    trajectory.flightTicks() * 0.08D

                            + trajectory.getJumpHeight() * 0.5D

                            + trajectory.getLaunchSpeed() * 2.0D

                            + trajectory.landingPosition()
                            .distanceTo(target) * 4.0D;

            if (score < bestScore) {

                bestScore = score;

                best = trajectory;
            }
        }

        return best;
    }
}