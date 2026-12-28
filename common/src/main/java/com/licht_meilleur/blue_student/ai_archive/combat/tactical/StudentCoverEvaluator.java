package com.licht_meilleur.blue_student.ai_archive.combat.tactical;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class StudentCoverEvaluator {

    private StudentCoverEvaluator() {
    }

    /*
     * 遮蔽物として認識する最大距離。
     */
    private static final double MAX_COVER_DISTANCE =
            2.5D;

    public record CoverResult(

            boolean canFire,

            boolean lowerBodyProtected,

            boolean upperBodyProtected,

            double score

    ) {

        public boolean isUsefulFiringCover() {

            return canFire
                    && (
                    lowerBodyProtected
                            || upperBodyProtected
            );
        }
    }

    public static CoverResult evaluate(
            PathfinderMob mob,
            LivingEntity enemy,
            Vec3 feetPosition
    ) {

        if (enemy == null
                || !enemy.isAlive()) {

            return new CoverResult(
                    false,
                    false,
                    false,
                    0.0D
            );
        }

        Vec3 enemyEye =
                enemy.getEyePosition();

        /*
         * 生徒の射撃位置。
         */
        Vec3 eyePosition =
                feetPosition.add(
                        0.0D,
                        mob.getEyeHeight(),
                        0.0D
                );

        /*
         * 下半身と上半身への射線を確認。
         */
        Vec3 lowerBody =
                feetPosition.add(
                        0.0D,
                        mob.getBbHeight() * 0.30D,
                        0.0D
                );

        Vec3 upperBody =
                feetPosition.add(
                        0.0D,
                        mob.getBbHeight() * 0.65D,
                        0.0D
                );

        boolean canFire =
                isClearLine(
                        mob,
                        eyePosition,
                        enemyEye
                );

        boolean lowerProtected =
                hasNearbyBlockingCover(
                        mob,
                        enemyEye,
                        lowerBody
                );

        boolean upperProtected =
                hasNearbyBlockingCover(
                        mob,
                        enemyEye,
                        upperBody
                );

        double score = 0.0D;

        if (lowerProtected) {
            score += 0.45D;
        }

        if (upperProtected) {
            score += 0.55D;
        }

        /*
         * 射撃できない場所は
         * 射撃拠点として減点する。
         */
        if (!canFire) {
            score *= 0.25D;
        }

        return new CoverResult(
                canFire,
                lowerProtected,
                upperProtected,
                score
        );
    }

    public static boolean hasUsefulCover(
            PathfinderMob mob,
            LivingEntity enemy
    ) {

        return evaluate(
                mob,
                enemy,
                mob.position()
        ).isUsefulFiringCover();
    }

    private static boolean isClearLine(
            PathfinderMob mob,
            Vec3 from,
            Vec3 to
    ) {

        HitResult hit =
                mob.level().clip(
                        new ClipContext(
                                from,
                                to,
                                ClipContext.Block.COLLIDER,
                                ClipContext.Fluid.NONE,
                                mob
                        )
                );

        return hit.getType()
                == HitResult.Type.MISS;
    }

    private static boolean hasNearbyBlockingCover(
            PathfinderMob mob,
            Vec3 enemyEye,
            Vec3 bodyPosition
    ) {

        HitResult hit =
                mob.level().clip(
                        new ClipContext(
                                enemyEye,
                                bodyPosition,
                                ClipContext.Block.COLLIDER,
                                ClipContext.Fluid.NONE,
                                mob
                        )
                );

        if (hit.getType()
                != HitResult.Type.BLOCK) {

            return false;
        }

        /*
         * 遠くにある壁ではなく、
         * 生徒の近くにある遮蔽物だけ評価。
         */
        return hit.getLocation()
                .distanceToSqr(bodyPosition)
                <= MAX_COVER_DISTANCE
                * MAX_COVER_DISTANCE;
    }
}