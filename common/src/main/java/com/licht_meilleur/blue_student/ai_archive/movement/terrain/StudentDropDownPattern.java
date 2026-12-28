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
            boolean exitAvailable = true;

            for (int i = 1; i <= 2; i++) {

                BlockPos exit =
                        landing.relative(direction, i);

                if (!StudentTerrainUtil.isStandable(
                        level, exit
                )) {

                    exitAvailable = false;
                    break;
                }
            }

            if (!exitAvailable) {

                return null;
            }

            return StudentTerrainDecision.drop(
                    StudentTerrainUtil.centerOf(landing),

                    "safe_drop_" + drop
            );
        }

        return null;
    }
}