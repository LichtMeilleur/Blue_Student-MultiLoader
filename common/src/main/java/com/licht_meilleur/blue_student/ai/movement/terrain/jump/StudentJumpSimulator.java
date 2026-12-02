package com.licht_meilleur.blue_student.ai.movement.terrain.jump;

import com.licht_meilleur.blue_student.ai.movement.terrain.StudentTerrainUtil;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public final class StudentJumpSimulator {

    private static final int MAX_SIMULATION_TICKS = 40;

    private static final double COLLISION_EPSILON = 0.00001D;

    private static final double LANDING_TOLERANCE = 0.40D;

    private StudentJumpSimulator() {
    }

    @Nullable
    public static StudentJumpTrajectory simulate(

            PathfinderMob mob,

            Vec3 start,

            Vec3 target,

            Vec3 initialVelocity,

            StudentJumpProfile profile

    ) {

        Level level = mob.level();

        Vec3 position = start;

        Vec3 velocity = initialVelocity;

        double highestY = start.y;

        /*
         * 実際の生徒の身体サイズを利用する。
         */
        AABB box = mob.getBoundingBox().move(
                start.subtract(mob.position())
        );

        List<Vec3> points = new ArrayList<>();

        points.add(start);

        for (int tick = 1;
             tick <= MAX_SIMULATION_TICKS;
             tick++) {

            /*
             * LivingEntity.aiStep() の微小速度処理。
             *
             * 初速を与えた最初のtickは
             * この処理より後になるため除外する。
             */
            if (tick > 1) {

                velocity = new Vec3(

                        Math.abs(velocity.x) < 0.003D
                                ? 0.0D : velocity.x,

                        Math.abs(velocity.y) < 0.003D
                                ? 0.0D : velocity.y,

                        Math.abs(velocity.z) < 0.003D
                                ? 0.0D : velocity.z
                );
            }

            /*
             * 今回の移動範囲。
             */
            AABB sweptBox =
                    box.expandTowards(velocity);

            if (!isSafeSimulationArea(
                    level,
                    sweptBox
            )) {

                return null;
            }

            /*
             * Minecraft標準の衝突計算。
             *
             * 予測中は実際のEntityを動かさない。
             */
            Vec3 resolvedMovement =
                    Entity.collideBoundingBox(

                            mob,

                            velocity,

                            box,

                            level,

                            level.getEntityCollisions(
                                    mob,
                                    sweptBox
                            )
                    );

            boolean horizontalCollision =

                    Math.abs(
                            velocity.x - resolvedMovement.x
                    ) > COLLISION_EPSILON

                            || Math.abs(
                            velocity.z - resolvedMovement.z
                    ) > COLLISION_EPSILON;

            boolean verticalCollision =

                    Math.abs(
                            velocity.y - resolvedMovement.y
                    ) > COLLISION_EPSILON;

            /*
             * 壁・着地点の側面に衝突。
             */
            if (horizontalCollision) {

                return null;
            }

            /*
             * 上昇中に天井へ衝突。
             */
            if (verticalCollision
                    && velocity.y > 0.0D) {

                return null;
            }

            position = position.add(resolvedMovement);

            box = box.move(resolvedMovement);

            points.add(position);

            highestY = Math.max(
                    highestY,
                    position.y
            );

            /*
             * 下降中に足場へ衝突した。
             */
            if (verticalCollision
                    && velocity.y < 0.0D) {

                if (!isValidLanding(
                        mob,
                        position,
                        target,
                        box,
                        highestY,
                        profile
                )) {

                    return null;
                }

                return new StudentJumpTrajectory(

                        start,

                        target,

                        initialVelocity,

                        position,

                        points,

                        tick,

                        highestY
                );
            }

            /*
             * 着地点より大きく下へ落下した場合。
             */
            if (position.y < target.y - 1.0D
                    && velocity.y < 0.0D) {

                return null;
            }

            /*
             * DiscardFriction中の空中物理。
             *
             * 水平速度は維持し、
             * 垂直方向には重力だけを適用。
             */
            velocity = velocity.add(
                    0.0D,
                    -profile.gravity(),
                    0.0D
            );
        }

        return null;
    }

    /*
     * 着地地点の安全性。
     */
    private static boolean isValidLanding(

            PathfinderMob mob,

            Vec3 position,

            Vec3 target,

            AABB box,

            double highestY,

            StudentJumpProfile profile

    ) {

        double horizontalDistance =
                Math.hypot(
                        position.x - target.x,
                        position.z - target.z
                );

        if (horizontalDistance > LANDING_TOLERANCE) {

            return false;
        }

        if (Math.abs(position.y - target.y) > 0.15D) {

            return false;
        }

        /*
         * ジャンプ最高地点からの落下距離。
         */
        if (highestY - position.y
                > profile.safeFallDistance()) {

            return false;
        }

        Level level = mob.level();

        BlockPos feet =
                StudentTerrainUtil.feetPos(position);

        if (!StudentTerrainUtil.isStandable(
                level,
                feet
        )) {

            return false;
        }

        if (!level.noCollision(mob, box)) {

            return false;
        }

        /*
         * 実際に足元を支える衝突形状があるか。
         */
        Vec3 downward = new Vec3(
                0.0D,
                -0.10D,
                0.0D
        );

        Vec3 support =
                Entity.collideBoundingBox(
                        mob,
                        downward,
                        box,
                        level,
                        List.of()
                );

        if (support.y <= -0.099D) {

            return false;
        }

        return !isDangerousBlock(
                level,
                feet.below()
        );
    }

    /*
     * 未読み込みチャンク・液体・危険ブロックを避ける。
     */
    private static boolean isSafeSimulationArea(
            Level level,
            AABB box
    ) {

        BlockPos min = BlockPos.containing(
                box.minX,
                box.minY - 0.05D,
                box.minZ
        );

        BlockPos max = BlockPos.containing(
                box.maxX,
                box.maxY,
                box.maxZ
        );

        for (BlockPos pos :
                BlockPos.betweenClosed(min, max)) {

            if (!level.hasChunkAt(pos)) {

                return false;
            }

            if (!level.getFluidState(pos).isEmpty()) {

                return false;
            }

            if (isDangerousBlock(level, pos)) {

                return false;
            }

            /*
             * 登攀ブロックに入ると
             * 通常のジャンプ物理と異なるため除外。
             */
            if (StudentTerrainUtil.isClimbable(
                    level,
                    pos
            )) {

                return false;
            }
        }

        return true;
    }

    private static boolean isDangerousBlock(
            Level level,
            BlockPos pos
    ) {

        var state = level.getBlockState(pos);

        return state.is(Blocks.LAVA)
                || state.is(Blocks.FIRE)
                || state.is(Blocks.SOUL_FIRE)
                || state.is(Blocks.CACTUS)
                || state.is(Blocks.MAGMA_BLOCK)
                || state.is(Blocks.CAMPFIRE)
                || state.is(Blocks.SOUL_CAMPFIRE)
                || state.is(Blocks.SWEET_BERRY_BUSH)
                || state.is(Blocks.POWDER_SNOW)
                || state.is(Blocks.COBWEB);
    }
}