package com.licht_meilleur.blue_student.ai.tactical;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.Vec3;

public final class StudentFacingController {

    private StudentFacingController() {
    }

    /*
     * 通常移動中の旋回速度。
     */
    private static final float MOVE_TURN_SPEED = 30.0F;

    /*
     * ガード時の旋回速度。
     */
    private static final float GUARD_TURN_SPEED = 45.0F;

    public static void faceMovement(
            PathfinderMob mob
    ) {

        Vec3 motion =
                mob.getDeltaMovement();

        Vec3 direction = new Vec3(
                motion.x,
                0.0D,
                motion.z
        );

        rotate(
                mob,
                direction,
                MOVE_TURN_SPEED
        );
    }

    public static void faceTarget(
            PathfinderMob mob,
            LivingEntity target
    ) {

        if (target == null
                || !target.isAlive()
                || target.level() != mob.level()) {

            return;
        }

        Vec3 direction =
                target.position()
                        .subtract(mob.position());

        rotate(
                mob,
                direction,
                GUARD_TURN_SPEED
        );
    }

    private static void rotate(
            PathfinderMob mob,
            Vec3 direction,
            float maxTurn
    ) {

        if (direction.horizontalDistanceSqr()
                < 1.0E-6D) {

            return;
        }

        float desiredYaw =
                (float) (
                        Math.toDegrees(
                                Math.atan2(
                                        direction.z,
                                        direction.x
                                )
                        ) - 90.0D
                );

        /*
         * 実際の身体方向を基準に回転する。
         */
        float currentYaw = mob.yBodyRot;

        float difference =
                Mth.wrapDegrees(
                        desiredYaw - currentYaw
                );

        float yaw =
                currentYaw
                        + Mth.clamp(
                        difference,
                        -maxTurn,
                        maxTurn
                );

        mob.setYRot(yaw);

        mob.setYHeadRot(yaw);

        mob.setYBodyRot(yaw);
    }

    public static boolean isFacingTarget(
            PathfinderMob mob,
            LivingEntity target,
            double tolerance
    ) {

        if (target == null
                || !target.isAlive()) {

            return false;
        }

        Vec3 direction =
                target.position()
                        .subtract(mob.position());

        if (direction.horizontalDistanceSqr()
                < 1.0E-6D) {

            return true;
        }

        float desiredYaw =
                (float) (
                        Math.toDegrees(
                                Math.atan2(
                                        direction.z,
                                        direction.x
                                )
                        ) - 90.0D
                );

        return Math.abs(
                Mth.wrapDegrees(
                        desiredYaw - mob.yBodyRot
                )
        ) <= tolerance;
    }
}