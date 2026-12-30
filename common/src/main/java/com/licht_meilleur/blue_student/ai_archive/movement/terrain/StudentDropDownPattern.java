package com.licht_meilleur.blue_student.ai_archive.movement.terrain;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public final class StudentDropDownPattern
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

        if (!StudentTerrainUtil.hasHeadRoom(
                level, front
        )) {

            return null;
        }

        if (StudentTerrainUtil.hasSolidFloor(
                level, front
        )) {

            return null;
        }

        /*
         * 2～3段の飛び降り。
         */
        for (int drop = 2;
             drop <= context.maxDropDownHeight();
             drop++) {

            BlockPos landing =
                    front.below(drop);

            if (!StudentTerrainUtil.isStandable(
                    level, landing
            )) {

                continue;
            }

            /*
             * 落下経路に障害物がないか確認。
             */
            boolean fallClear = true;

            for (int i = 0; i < drop; i++) {

                if (!StudentTerrainUtil.hasHeadRoom(
                        level,
                        front.below(i)
                )) {

                    fallClear = false;
                    break;
                }
            }

            if (!fallClear) {

                return null;
            }

            /*
             * 着地後、前方へ2ブロック分
             * 移動可能か確認する。
             *
             * 狭い溝の底への落下を防止する。
             */
            /*
             * 着地地点が安全か確認する。
             */
            var landingPosition =
                    StudentTerrainUtil.centerOf(landing);

            if (!StudentTerrainUtil.isStableStandingPosition(
                    context.mob(),
                    landingPosition
            )) {
                return null;
            }

            /*
             * 着地後に前方・左・右へ
             * 移動できるか確認する。
             */
            boolean exitAvailable = false;

            Direction[] exitDirections = {
                    direction,
                    direction.getClockWise(),
                    direction.getCounterClockWise()
            };

            for (Direction exitDirection : exitDirections) {

                BlockPos exit =
                        landing.relative(exitDirection);

                if (!level.hasChunkAt(exit)) {
                    continue;
                }

                var exitPosition =
                        StudentTerrainUtil.centerOf(exit);

                /*
                 * 実際に身体を置ける足場か。
                 */
                if (!StudentTerrainUtil.isStableStandingPosition(
                        context.mob(),
                        exitPosition
                )) {
                    continue;
                }

                /*
                 * 着地点から退出地点まで
                 * 身体が通過できるか。
                 */
                if (!StudentTerrainUtil.hasClearBodyPath(
                        context.mob(),
                        landingPosition,
                        exitPosition
                )) {
                    continue;
                }

                exitAvailable = true;
                break;
            }

            if (!exitAvailable) {
                return null;
            }
        }

        return null;
    }
}