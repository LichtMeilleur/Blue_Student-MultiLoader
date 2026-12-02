package com.licht_meilleur.blue_student.ai.movement.strategy;

import com.licht_meilleur.blue_student.ai.movement.terrain.StudentTerrainUtil;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class StudentMovementPositionFinder {

    private static final int MAX_SEARCH_RADIUS = 8;

    private static final int MAX_VERTICAL_SEARCH = 5;

    private StudentMovementPositionFinder() {
    }

    /*
     * 指定地点の周囲から安全な足場を探索する。
     */
    public static List<Vec3> findPositions(

            StudentMovementContext context,

            Vec3 center,

            int horizontalRadius,

            int searchUp,

            int searchDown,

            int maxResults

    ) {

        horizontalRadius = Math.max(

                0,

                Math.min(
                        MAX_SEARCH_RADIUS,
                        horizontalRadius
                )
        );

        searchUp = Math.max(

                0,

                Math.min(
                        MAX_VERTICAL_SEARCH,
                        searchUp
                )
        );

        searchDown = Math.max(

                0,

                Math.min(
                        MAX_VERTICAL_SEARCH,
                        searchDown
                )
        );

        BlockPos origin = BlockPos.containing(center);

        List<Vec3> results = new ArrayList<>();

        for (int dx = -horizontalRadius;
             dx <= horizontalRadius;
             dx++) {

            for (int dz = -horizontalRadius;
                 dz <= horizontalRadius;
                 dz++) {

                if (dx * dx + dz * dz
                        > horizontalRadius * horizontalRadius) {

                    continue;
                }

                for (int dy = -searchDown;
                     dy <= searchUp;
                     dy++) {

                    BlockPos feet = origin.offset(

                            dx,

                            dy,

                            dz
                    );

                    if (!isSafePosition(context, feet)) {

                        continue;
                    }

                    Vec3 position =
                            StudentTerrainUtil.centerOf(feet);

                    results.add(position);
                }
            }
        }

        /*
         * 指定地点に近く、
         * 過去の失敗記憶が少ない場所を優先。
         */
        results.sort(

                Comparator.comparingDouble(

                        position ->

                                position.distanceToSqr(center)

                                        + context.getMemoryPenalty(
                                        position
                                )
                )
        );

        int limit = Math.min(

                results.size(),

                Math.max(0, maxResults)
        );

        return List.copyOf(
                results.subList(0, limit)
        );
    }

    /*
     * 安全に立つことができる地点か。
     */
    public static boolean isSafePosition(

            StudentMovementContext context,

            BlockPos feet

    ) {

        Level level = context.level();

        if (!level.hasChunkAt(feet)

                || !level.hasChunkAt(feet.above())

                || !level.hasChunkAt(feet.below())) {

            return false;
        }

        if (!StudentTerrainUtil.isStandable(

                level,

                feet

        )) {

            return false;
        }

        Vec3 position =
                StudentTerrainUtil.centerOf(feet);

        if (!context.isPositionAllowed(position)) {

            return false;
        }

        /*
         * 直近の移動失敗地点は除外する。
         */
        if (context.memory().isFailedPosition(

                position,

                context.gameTime()

        )) {

            return false;
        }

        /*
         * 実際の身体サイズで衝突判定。
         */
        if (!level.noCollision(

                context.mob(),

                context.mob().getBoundingBox().move(

                        position.subtract(
                                context.position()
                        )
                )

        )) {

            return false;
        }

        if (isDangerousBlock(level, feet)

                || isDangerousBlock(level, feet.above())

                || isDangerousBlock(level, feet.below())) {

            return false;
        }

        return true;
    }

    public static boolean isDangerousBlock(

            Level level,

            BlockPos pos

    ) {

        BlockState state = level.getBlockState(pos);

        return !level.getFluidState(pos).isEmpty()

                || state.is(Blocks.LAVA)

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

    public static Vec3 horizontalDirection(Vec3 vector) {

        return new Vec3(

                vector.x,

                0.0D,

                vector.z

        ).normalize();
    }

    public static Vec3 rotateHorizontal(

            Vec3 direction,

            double angle

    ) {

        double radians = Math.toRadians(angle);

        double cos = Math.cos(radians);

        double sin = Math.sin(radians);

        return new Vec3(

                direction.x * cos
                        - direction.z * sin,

                0.0D,

                direction.x * sin
                        + direction.z * cos

        ).normalize();
    }
}