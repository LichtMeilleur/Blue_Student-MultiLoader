package com.licht_meilleur.blue_student.ai.tactical;

import com.licht_meilleur.blue_student.ai.StudentCombatArea;
import com.licht_meilleur.blue_student.student.IStudentEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public final class StudentCombatMovement {

    private StudentCombatMovement() {
    }

    public record MoveCandidate(
            Vec3 position,
            Path path,
            double score
    ) {
    }

    @Nullable
    public static MoveCandidate findCombatPosition(
            PathfinderMob mob,
            IStudentEntity student,
            LivingEntity target,
            StudentCombatIntent intent,
            double weaponRange
    ) {
        Vec3 origin = mob.position();

        Vec3 away = origin.subtract(
                target.position()
        );

        away = new Vec3(
                away.x,
                0.0D,
                away.z
        );

        if (away.lengthSqr() < 1.0E-6D) {
            away = new Vec3(0, 0, 1);
        }

        away = away.normalize();

        Vec3 right = new Vec3(
                -away.z,
                0.0D,
                away.x
        );

        Vec3[] directions = {

                away,

                away.add(right).normalize(),

                away.subtract(right).normalize(),

                right,

                right.scale(-1),

                away.scale(-1)
                        .add(right).normalize(),

                away.scale(-1)
                        .subtract(right).normalize(),

                away.scale(-1)
        };

        double currentDistance =
                mob.distanceTo(target);

        MoveCandidate best = null;

        for (Vec3 direction : directions) {

            for (double radius : new double[]{2.0D, 4.0D}) {

                Vec3 desired =
                        origin.add(
                                direction.scale(radius)
                        );

                desired =
                        StudentCombatArea.clampMovePosition(
                                student,
                                desired
                        );

                BlockPos base =
                        BlockPos.containing(desired);

                for (int dy : new int[]{0, 1, -1}) {

                    BlockPos feet = base.offset(
                            0,
                            dy,
                            0
                    );

                    if (!isSafePosition(mob, feet)) {
                        continue;
                    }

                    Vec3 candidate =
                            Vec3.atBottomCenterOf(feet);

                    double moveDistance =
                            origin.distanceTo(candidate);

                    if (moveDistance < 0.8D) {
                        continue;
                    }

                    Vec3 clamped =
                            StudentCombatArea.clampMovePosition(
                                    student,
                                    candidate
                            );

                    if (candidate.distanceToSqr(clamped)
                            > 0.01D) {
                        continue;
                    }

                    double enemyDistance =
                            candidate.distanceTo(
                                    target.position()
                            );

                    boolean canShoot =
                            enemyDistance <= weaponRange
                                    && hasFiringLine(
                                    mob,
                                    candidate,
                                    target
                            );

                    double score = scorePosition(
                            intent,
                            currentDistance,
                            enemyDistance,
                            moveDistance,
                            direction.dot(away),
                            canShoot
                    );

                    if (score == Double.NEGATIVE_INFINITY) {
                        continue;
                    }

                    if (best != null
                            && score <= best.score()) {
                        continue;
                    }

                    /*
                     * 実際に到達可能か確認。
                     */
                    Path path =
                            mob.getNavigation()
                                    .createPath(feet, 0);

                    if (path == null
                            || !path.canReach()) {
                        continue;
                    }

                    best = new MoveCandidate(
                            candidate,
                            path,
                            score
                    );
                }
            }
        }

        return best;
    }

    private static double scorePosition(
            StudentCombatIntent intent,
            double currentDistance,
            double enemyDistance,
            double moveDistance,
            double directionAlignment,
            boolean canShoot
    ) {

        double distanceGain =
                enemyDistance - currentDistance;

        double score = 0.0D;

        switch (intent) {

            case RETREAT -> {

                /*
                 * 実際に敵から離れられる
                 * 場所だけを後退先にする。
                 */
                if (distanceGain < 0.6D) {
                    return Double.NEGATIVE_INFINITY;
                }

                score += distanceGain * 2.0D;
            }

            case STRAFE -> {

                /*
                 * 横移動では射線を失わないことを優先。
                 */
                if (!canShoot) {
                    return Double.NEGATIVE_INFINITY;
                }

                score +=
                        (1.0D - Math.abs(directionAlignment))
                                * 4.0D;

                score -= Math.abs(distanceGain);
            }

            case APPROACH -> {

                if (!canShoot
                        && distanceGain >= -0.5D) {
                    return Double.NEGATIVE_INFINITY;
                }

                score -= distanceGain * 2.0D;
            }

            default -> {
                return Double.NEGATIVE_INFINITY;
            }
        }

        /*
         * 移動先で射撃できる場所を高く評価。
         */
        if (canShoot) {
            score += 5.0D;
        }

        /*
         * 必要以上に遠くへ移動しない。
         */
        score -= moveDistance * 0.5D;

        return score;
    }

    public static boolean hasFiringLine(
            PathfinderMob mob,
            Vec3 feet,
            LivingEntity target
    ) {
        Vec3 from = feet.add(
                0.0D,
                mob.getEyeHeight(),
                0.0D
        );

        HitResult hit = mob.level().clip(
                new ClipContext(
                        from,
                        target.getEyePosition(),
                        ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE,
                        mob
                )
        );

        return hit.getType() == HitResult.Type.MISS;
    }

    public static boolean isSafePosition(
            PathfinderMob mob,
            BlockPos feet
    ) {
        var level = mob.level();

        BlockPos head = feet.above();
        BlockPos floor = feet.below();

        if (!level.hasChunkAt(feet)) {
            return false;
        }

        if (!level.getBlockState(feet)
                .getCollisionShape(level, feet)
                .isEmpty()) {
            return false;
        }

        if (!level.getBlockState(head)
                .getCollisionShape(level, head)
                .isEmpty()) {
            return false;
        }

        if (level.getBlockState(floor)
                .getCollisionShape(level, floor)
                .isEmpty()) {
            return false;
        }

        if (!level.getFluidState(feet).isEmpty()
                || !level.getFluidState(head).isEmpty()
                || !level.getFluidState(floor).isEmpty()) {
            return false;
        }

        var floorState = level.getBlockState(floor);

        return !floorState.is(Blocks.MAGMA_BLOCK)
                && !floorState.is(Blocks.CAMPFIRE)
                && !floorState.is(Blocks.SOUL_CAMPFIRE)
                && !floorState.is(Blocks.CACTUS);
    }
}