package com.licht_meilleur.blue_student.ai_archive.movement;

import com.licht_meilleur.blue_student.entity.AliceEntity;
import com.licht_meilleur.blue_student.entity.HinaEntity;
import com.licht_meilleur.blue_student.student.StudentForm;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class StudentFlightMovement {

    private static final double HOVER_HEIGHT = 1.5D;

    private static final double MOVE_SPEED = 0.35D;

    private static final double VERTICAL_SPEED = 0.18D;

    private StudentFlightMovement() {
    }

    public static boolean isFlying(
            PathfinderMob mob
    ) {

        if (mob instanceof HinaEntity hina) {

            return hina.isFlying()
                    && !hina.isFlyLanding();
        }

        if (mob instanceof AliceEntity alice) {

            return alice.getForm() == StudentForm.BR;
        }

        return false;
    }

    public static Vec3 getDestination(
            PathfinderMob mob,
            BlockPos position
    ) {

        Vec3 center =
                Vec3.atBottomCenterOf(position);

        if (isFlying(mob)) {

            return center.add(
                    0.0D,
                    HOVER_HEIGHT,
                    0.0D
            );
        }

        return center;
    }

    public static void moveToward(
            PathfinderMob mob,
            Vec3 destination
    ) {

        mob.getNavigation().stop();

        Vec3 current = mob.position();

        Vec3 offset =
                destination.subtract(current);

        Vec3 horizontal = new Vec3(
                offset.x,
                0.0D,
                offset.z
        );

        double distance =
                horizontal.length();

        Vec3 velocityXZ = Vec3.ZERO;

        if (distance > 0.15D) {

            double speed = Math.min(
                    MOVE_SPEED,
                    distance * 0.25D
            );

            velocityXZ =
                    horizontal.normalize()
                            .scale(speed);
        }

        double velocityY = Mth.clamp(
                offset.y * 0.20D,
                -VERTICAL_SPEED,
                VERTICAL_SPEED
        );

        /*
         * 進行方向に障害物がある場合は
         * 水平方向への移動を抑える。
         */
        if (velocityXZ.lengthSqr() > 1.0E-6D) {

            Vec3 from = current.add(
                    0.0D,
                    mob.getBbHeight() * 0.5D,
                    0.0D
            );

            Vec3 to = from.add(
                    velocityXZ.normalize()
                            .scale(1.5D)
            );

            HitResult hit = mob.level().clip(
                    new ClipContext(
                            from,
                            to,
                            ClipContext.Block.COLLIDER,
                            ClipContext.Fluid.NONE,
                            mob
                    )
            );

            if (hit.getType()
                    == HitResult.Type.BLOCK) {

                velocityXZ = Vec3.ZERO;

                /*
                 * 障害物の上へ移動を試みる。
                 */
                if (current.y < destination.y + 3.0D) {
                    velocityY = 0.15D;
                }
            }
        }

        mob.setNoGravity(true);

        mob.setDeltaMovement(
                velocityXZ.x,
                velocityY,
                velocityXZ.z
        );

        mob.fallDistance = 0.0F;
    }

    public static void stop(
            PathfinderMob mob
    ) {

        mob.getNavigation().stop();

        if (isFlying(mob)) {

            mob.setDeltaMovement(Vec3.ZERO);

            mob.fallDistance = 0.0F;
        }
    }
}