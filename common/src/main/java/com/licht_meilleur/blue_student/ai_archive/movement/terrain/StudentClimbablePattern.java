package com.licht_meilleur.blue_student.ai_archive.movement.terrain;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

public final class StudentClimbablePattern
        implements StudentTerrainPattern {

    private static final int SEARCH_FORWARD = 2;

    private static final int SEARCH_SIDE = 1;

    /*
     * 登攀後の退出候補。
     */
    public record ClimbExit(

            Vec3 position,

            int height,

            int stableNeighbors

    ) {
    }

    @Override
    public @Nullable StudentTerrainDecision analyze(
            StudentTerrainContext context
    ) {

        PathfinderMob mob = context.mob();

        Level level = context.level();

        BlockPos origin =
                StudentTerrainUtil.feetPos(
                        context.currentPosition()
                );

        Direction forward =
                context.horizontalDirection();

        Direction side =
                forward.getClockWise();

        Vec3 desiredDirection = new Vec3(
                forward.getStepX(),
                0.0D,
                forward.getStepZ()
        );

        StudentTerrainDecision best = null;

        double bestScore =
                Double.NEGATIVE_INFINITY;

        /*
         * 接近可能な登攀設備を検索。
         */
        for (int f = 0; f <= SEARCH_FORWARD; f++) {

            for (int s = -SEARCH_SIDE;
                 s <= SEARCH_SIDE;
                 s++) {

                BlockPos candidate =
                        origin.relative(forward, f)
                                .relative(side, s);

                if (!level.hasChunkAt(candidate)

                        || !StudentTerrainUtil.isClimbable(
                        level, candidate
                )) {

                    continue;
                }

                Vec3 basePosition =
                        StudentTerrainUtil.centerOf(
                                candidate
                        );

                if (!StudentTerrainUtil.isStandable(
                        level, candidate
                )) {

                    continue;
                }

                if (!StudentTerrainUtil.hasStableSupport(
                        mob, basePosition
                )) {

                    continue;
                }

                if (!StudentTerrainUtil.hasClearBodyPath(
                        mob,
                        context.currentPosition(),
                        basePosition
                )) {

                    continue;
                }

                List<ClimbExit> exits =
                        findClimbExits(

                                mob,

                                candidate,

                                context.maxClimbHeight(),

                                position -> true
                        );

                for (ClimbExit exit : exits) {

                    Vec3 offset =
                            exit.position().subtract(
                                    basePosition
                            );

                    Vec3 horizontal = new Vec3(
                            offset.x,
                            0.0D,
                            offset.z
                    ).normalize();

                    double directionScore =
                            horizontal.dot(
                                    desiredDirection
                            );

                    double approachDistance =
                            context.currentPosition()
                                    .distanceTo(
                                            basePosition
                                    );

                    /*
                     * 進行方向・足場の余裕・
                     * 登攀距離を比較する。
                     */
                    double score =

                            directionScore * 4.0D

                                    + exit.stableNeighbors()
                                    * 2.0D

                                    + exit.height() * 0.3D

                                    - approachDistance;

                    if (score <= bestScore) {

                        continue;
                    }

                    bestScore = score;

                    best = StudentTerrainDecision.climb(

                            basePosition,

                            exit.position(),

                            "climb_h" + exit.height()
                                    + "_stable_exit"
                    );
                }
            }
        }

        return best;
    }

    /*
     * ========================================
     * 共通の登攀退出候補探索。
     * ========================================
     *
     * 最上端だけでなく途中の高さも確認する。
     *
     * 梯子・ツタを共通して扱う。
     */
    public static List<ClimbExit> findClimbExits(

            PathfinderMob mob,

            BlockPos base,

            int maxClimbHeight,

            Predicate<Vec3> positionAllowed

    ) {

        Level level = mob.level();

        List<ClimbExit> exits =
                new ArrayList<>();

        Vec3 previous =
                StudentTerrainUtil.centerOf(base);

        if (!StudentTerrainUtil.hasBodySpace(
                mob, previous
        )) {

            return List.of();
        }

        for (int height = 1;

             height <= maxClimbHeight;

             height++) {

            BlockPos climbBlock =
                    base.above(height - 1);

            /*
             * 登攀可能な構造が途切れたら終了。
             */
            if (!level.hasChunkAt(climbBlock)

                    || !StudentTerrainUtil.isClimbable(
                    level,
                    climbBlock
            )) {

                break;
            }

            BlockPos exitLevel =
                    base.above(height);

            Vec3 climbPosition =
                    StudentTerrainUtil.centerOf(
                            exitLevel
                    );

            if (!positionAllowed.test(climbPosition)) {

                break;
            }

            /*
             * 梯子に沿って身体を上昇させる
             * 空間が存在するか。
             */
            if (!StudentTerrainUtil.hasClearBodyPath(
                    mob,
                    previous,
                    climbPosition
            )) {

                break;
            }

            previous = climbPosition;

            /*
             * この高さの前後左右を確認する。
             */
            for (Direction direction :
                    Direction.Plane.HORIZONTAL) {

                BlockPos exitBlock =
                        exitLevel.relative(direction);

                Vec3 exitPosition =
                        StudentTerrainUtil.centerOf(
                                exitBlock
                        );

                if (!positionAllowed.test(
                        exitPosition
                )) {

                    continue;
                }

                /*
                 * 安全に立てる身体空間と
                 * 足元の支持面が必要。
                 */
                if (!StudentTerrainUtil
                        .isStableStandingPosition(
                                mob,
                                exitPosition
                        )) {

                    continue;
                }

                /*
                 * 梯子から出口までの身体空間。
                 */
                if (!StudentTerrainUtil
                        .hasClearBodyPath(
                                mob,
                                climbPosition,
                                exitPosition
                        )) {

                    continue;
                }

                int stableNeighbors =
                        StudentTerrainUtil
                                .countStableNeighbors(
                                        mob,
                                        exitPosition
                                );

                exits.add(

                        new ClimbExit(

                                exitPosition,

                                height,

                                stableNeighbors
                        )
                );
            }
        }

        /*
         * 安全に移動できる周囲の足場が
         * 多い出口を優先する。
         */
        exits.sort(

                Comparator.comparingInt(

                        ClimbExit::stableNeighbors

                ).reversed()
        );

        return List.copyOf(exits);
    }
}