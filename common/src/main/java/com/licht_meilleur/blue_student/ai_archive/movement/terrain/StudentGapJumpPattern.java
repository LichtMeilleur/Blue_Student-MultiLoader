package com.licht_meilleur.blue_student.ai_archive.movement.terrain;

import com.licht_meilleur.blue_student.ai.terrain.jump.StudentJumpPlanner;
import com.licht_meilleur.blue_student.ai.terrain.jump.StudentJumpTrajectory;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

public final class StudentGapJumpPattern
        implements StudentTerrainPattern {

    @Override
    public @Nullable StudentTerrainDecision analyze(
            StudentTerrainContext context
    ) {

        Level level = context.level();

        BlockPos origin =
                StudentTerrainUtil.feetPos(
                        context.currentPosition()
                );

        Direction direction =
                context.horizontalDirection();

        BlockPos front =
                origin.relative(direction);

        /*
         * 通常の歩行・段差移動を優先。
         */
        if (StudentTerrainUtil.isStandable(level, front)

                || StudentTerrainUtil.isStandable(
                level,
                front.above()
        )

                || StudentTerrainUtil.isStandable(
                level,
                front.below()
        )) {

            return null;
        }

        if (!StudentTerrainUtil.hasHeadRoom(
                level,
                front
        )) {

            return null;
        }

        boolean foundLanding = false;

        for (int width = 1;
             width <= context.maxJumpGapWidth();
             width++) {

            BlockPos gap =
                    origin.relative(direction, width);

            if (!level.hasChunkAt(gap)) {

                return StudentTerrainDecision.blocked(

                        context.currentPosition(),

                        "unloaded_gap"
                );
            }

            /*
             * 溝が途中で終わっている場合。
             */
            if (StudentTerrainUtil.hasSolidFloor(
                    level,
                    gap
            )) {

                break;
            }

            if (!StudentTerrainUtil.hasHeadRoom(
                    level,
                    gap
            )) {

                break;
            }

            BlockPos landingBase =
                    origin.relative(
                            direction,
                            width + 1
                    );

            /*
             * 最初は同じ高さを優先。
             * 次に1段下を確認。
             */
            int minHeight = -1;

            int maxHeight =
                    context.maxJumpUpHeight();

            for (int index = 0;
                 index <= maxHeight + 1;
                 index++) {

                int height =
                        index == 0
                                ? 0
                                : index == 1
                                  ? minHeight
                                  : index - 1;

                BlockPos landing =
                        landingBase.offset(
                                0,
                                height,
                                0
                        );

                if (!level.hasChunkAt(landing)) {

                    continue;
                }

                if (!StudentTerrainUtil.isStandable(
                        level,
                        landing
                )) {

                    continue;
                }

                /*
                 * 着地点の先へ移動可能か。
                 */
                BlockPos exit =
                        landing.relative(direction);

                if (!level.hasChunkAt(exit)) {

                    continue;
                }

                boolean exitAvailable =

                        StudentTerrainUtil.isStandable(
                                level,
                                exit
                        )

                                || StudentTerrainUtil.isStandable(
                                level,
                                exit.above()
                        )

                                || StudentTerrainUtil.isStandable(
                                level,
                                exit.below()
                        );

                if (!exitAvailable) {

                    continue;
                }

                foundLanding = true;

                Vec3 target =
                        StudentTerrainUtil.centerOf(
                                landing
                        );

                /*
                 * 身体能力と実際の衝突形状から
                 * 到達可能かを判断。
                 */
                StudentJumpTrajectory trajectory;

                if (context.currentPosition().distanceToSqr(
                        context.mob().position()
                ) < 1.0E-8D) {

                    /*
                     * 実際の現在位置からジャンプ。
                     */
                    trajectory =
                            StudentJumpPlanner.plan(
                                    context.mob(),
                                    target
                            );

                } else {

                    /*
                     * 仮想生徒の位置からジャンプ。
                     */
                    trajectory =
                            StudentJumpPlanner.plan(
                                    context.mob(),
                                    context.currentPosition(),
                                    target
                            );
                }

                if (trajectory == null) {

                    continue;
                }

                return StudentTerrainDecision.jump(

                        target,

                        "gap_jump_w" + width
                                + "_dy" + height
                );
            }
        }

        /*
         * 着地点はあるが、
         * 安全なジャンプ軌道が存在しない。
         */
        if (foundLanding) {

            return StudentTerrainDecision.blocked(

                    context.currentPosition(),

                    "gap_no_safe_trajectory"
            );
        }

        /*
         * 溝ではなく段差・崖の可能性があるので
         * 後続のDropDownPatternへ任せる。
         */
        return null;
    }
}