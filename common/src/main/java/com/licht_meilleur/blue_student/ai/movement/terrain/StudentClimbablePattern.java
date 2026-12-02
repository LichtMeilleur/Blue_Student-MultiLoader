package com.licht_meilleur.blue_student.ai.movement.terrain;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

public final class StudentClimbablePattern
        implements StudentTerrainPattern {

    private static final int SEARCH_FORWARD = 2;

    private static final int SEARCH_SIDE = 1;

    @Override
    public @Nullable StudentTerrainDecision analyze(
            StudentTerrainContext context
    ) {

        Level level = context.level();

        BlockPos origin =
                StudentTerrainUtil.feetPos(
                        context.currentPosition()
                );

        Direction forward =
                context.horizontalDirection();

        Direction side =
                forward.getClockWise();

        StudentTerrainDecision best = null;

        double bestDistance =
                Double.POSITIVE_INFINITY;

        /*
         * 正面と左右のはしごを探索する。
         */
        for (int f = 0; f <= SEARCH_FORWARD; f++) {

            for (int s = -SEARCH_SIDE;
                 s <= SEARCH_SIDE;
                 s++) {

                BlockPos candidate =
                        origin.relative(forward, f)
                                .relative(side, s);

                if (!StudentTerrainUtil.isClimbable(
                        level,
                        candidate
                )) {

                    continue;
                }

                /*
                 * 取り付き地点まで安全に接近できること。
                 */
                if (!StudentTerrainUtil.isStandable(
                        level,
                        candidate
                )) {

                    continue;
                }

                StudentTerrainDecision result =
                        findClimbExit(
                                context,
                                candidate,
                                forward
                        );

                if (result == null) {

                    continue;
                }

                double distance =
                        context.currentPosition()
                                .distanceToSqr(
                                        StudentTerrainUtil
                                                .centerOf(candidate)
                                );

                if (distance < bestDistance) {

                    bestDistance = distance;

                    best = result;
                }
            }
        }

        return best;
    }

    @Nullable
    private StudentTerrainDecision findClimbExit(
            StudentTerrainContext context,
            BlockPos base,
            Direction forward
    ) {

        Level level = context.level();

        int height = 0;

        /*
         * 連続したはしごの高さを調べる。
         */
        for (int i = 0;
             i < context.maxClimbHeight();
             i++) {

            BlockPos probe =
                    base.above(i);

            if (!StudentTerrainUtil.isClimbable(
                    level,
                    probe
            )) {

                break;
            }

            height++;
        }

        if (height <= 0) {

            return null;
        }

        BlockPos top =
                base.above(height);

        /*
         * 許容高さを超えるはしごは
         * 今回は使用しない。
         */
        if (StudentTerrainUtil.isClimbable(
                level,
                top
        )) {

            return null;
        }

        /*
         * 上端の空間を確認。
         */
        if (!StudentTerrainUtil.hasHeadRoom(
                level,
                top
        )) {

            return null;
        }

        /*
         * 進行方向を優先し、
         * 左右の出口も確認する。
         */
        Direction[] exitDirections = {

                forward,

                forward.getCounterClockWise(),

                forward.getClockWise(),

                forward.getOpposite()
        };

        for (Direction direction : exitDirections) {

            BlockPos exit =
                    top.relative(direction);

            if (!StudentTerrainUtil.isStandable(
                    level,
                    exit
            )) {

                continue;
            }

            Vec3 startPosition =
                    StudentTerrainUtil.centerOf(base);

            Vec3 exitPosition =
                    StudentTerrainUtil.centerOf(exit);

            return StudentTerrainDecision.climb(

                    startPosition,

                    exitPosition,

                    "climb_h" + height
                            + "_exit_" + direction
            );
        }

        return null;
    }
}