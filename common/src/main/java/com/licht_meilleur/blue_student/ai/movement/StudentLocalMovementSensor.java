package com.licht_meilleur.blue_student.ai.movement;

import com.licht_meilleur.blue_student.ai.StudentCombatArea;
import com.licht_meilleur.blue_student.student.IStudentEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class StudentLocalMovementSensor {

    private static final double SAMPLE_INTERVAL = 0.5D;

    private StudentLocalMovementSensor() {
    }

    /*
     * 指定方向に何ブロック進めるか確認する。
     */
    public static double getClearDistance(

            PathfinderMob mob,

            IStudentEntity student,

            Vec3 direction,

            double maxDistance
    ) {

        if (!(mob.level() instanceof ServerLevel level)) {

            return 0.0D;
        }

        Vec3 horizontal =
                horizontalDirection(direction);

        if (horizontal.lengthSqr() < 1.0E-6D) {

            return 0.0D;
        }

        Vec3 origin = mob.position();

        double clearDistance = 0.0D;

        for (double distance = SAMPLE_INTERVAL;

             distance <= maxDistance + 0.001D;

             distance += SAMPLE_INTERVAL) {

            Vec3 position =
                    origin.add(
                            horizontal.scale(distance)
                    );

            /*
             * 警備範囲の外へ走らない。
             */
            Vec3 clamped =
                    StudentCombatArea.clampMovePosition(

                            student,

                            position
                    );

            if (clamped == null

                    || clamped.distanceToSqr(position)
                    > 0.01D) {

                break;
            }

            if (!isSafePosition(

                    level,

                    mob,

                    position
            )) {

                break;
            }

            clearDistance = distance;
        }

        return clearDistance;
    }

    /*
     * 身体が通れる空間と足元を確認。
     */
    private static boolean isSafePosition(

            ServerLevel level,

            PathfinderMob mob,

            Vec3 position
    ) {

        Vec3 offset =
                position.subtract(mob.position());

        AABB bounds =
                mob.getBoundingBox().move(offset);

        BlockPos min = BlockPos.containing(

                bounds.minX,

                bounds.minY - 0.1D,

                bounds.minZ
        );

        BlockPos max = BlockPos.containing(

                bounds.maxX,

                bounds.maxY,

                bounds.maxZ
        );

        /*
         * 未ロードの地形は探索しない。
         */
        for (int x = min.getX(); x <= max.getX(); x++) {

            for (int z = min.getZ(); z <= max.getZ(); z++) {

                if (!level.hasChunkAt(

                        new BlockPos(
                                x,
                                min.getY(),
                                z
                        )

                )) {

                    return false;
                }
            }
        }

        /*
         * 壁や頭上の障害物を確認。
         */
        if (!level.noCollision(mob, bounds)) {

            return false;
        }

        /*
         * 足元に床が存在するか確認。
         */
        AABB floorCheck = new AABB(

                bounds.minX + 0.05D,

                bounds.minY - 0.25D,

                bounds.minZ + 0.05D,

                bounds.maxX - 0.05D,

                bounds.minY + 0.01D,

                bounds.maxZ - 0.05D
        );

        if (level.noCollision(mob, floorCheck)) {

            return false;
        }

        BlockPos feet =
                BlockPos.containing(
                        position.add(0.0D, 0.05D, 0.0D)
                );

        BlockPos head =
                feet.above();

        BlockPos floor =
                BlockPos.containing(
                        position.add(0.0D, -0.1D, 0.0D)
                );

        if (!level.getFluidState(feet).isEmpty()

                || !level.getFluidState(head).isEmpty()) {

            return false;
        }

        var feetState = level.getBlockState(feet);

        var floorState = level.getBlockState(floor);

        /*
         * 危険な地形は通らない。
         */
        if (feetState.is(Blocks.FIRE)

                || feetState.is(Blocks.SOUL_FIRE)

                || feetState.is(Blocks.POWDER_SNOW)

                || floorState.is(Blocks.MAGMA_BLOCK)

                || floorState.is(Blocks.CACTUS)

                || floorState.is(Blocks.CAMPFIRE)

                || floorState.is(Blocks.SOUL_CAMPFIRE)) {

            return false;
        }

        return true;
    }

    public static Vec3 horizontalDirection(Vec3 direction) {

        Vec3 horizontal =
                new Vec3(
                        direction.x,
                        0.0D,
                        direction.z
                );

        if (horizontal.lengthSqr() < 1.0E-6D) {

            return Vec3.ZERO;
        }

        return horizontal.normalize();
    }

    public static Vec3 rotateDirection(

            Vec3 direction,

            double degrees
    ) {

        double radians = Math.toRadians(degrees);

        double cos = Math.cos(radians);

        double sin = Math.sin(radians);

        return horizontalDirection(

                new Vec3(

                        direction.x * cos
                                - direction.z * sin,

                        0.0D,

                        direction.x * sin
                                + direction.z * cos
                )
        );
    }
}