package com.licht_meilleur.blue_student.ai.movement.terrain;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public final class StudentJumpToClimbPattern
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

        /*
         * 目の前が普通に歩けるなら、
         * これはジャンプしてはしごへ行く状況ではない。
         */
        BlockPos front = origin.relative(direction);

        if (StudentTerrainUtil.isStandable(level, front)
                || StudentTerrainUtil.isStandable(level, front.above())
                || StudentTerrainUtil.isStandable(level, front.below())) {

            return null;
        }

        /*
         * 最大ジャンプ幅まで、
         * 「溝の先に立てる足場があり、
         * その正面にはしごがあるか」を探す。
         */
        for (int width = 1;
             width <= context.maxJumpGapWidth();
             width++) {

            /*
             * origin と landing の間が
             * 本当に“溝”として成立しているか確認。
             */
            boolean validGap = true;

            for (int i = 1; i <= width; i++) {

                BlockPos gap =
                        origin.relative(direction, i);

                /*
                 * 溝の途中に床がある、
                 * または頭がぶつかるなら
                 * それ以上先も不成立。
                 */
                if (!StudentTerrainUtil.hasHeadRoom(level, gap)
                        || StudentTerrainUtil.hasSolidFloor(level, gap)) {

                    validGap = false;
                    break;
                }
            }

            if (!validGap) {
                break;
            }

            /*
             * 着地点。
             */
            BlockPos landing =
                    origin.relative(direction, width + 1);

            if (!StudentTerrainUtil.isStandable(level, landing)) {
                continue;
            }

            /*
             * 着地点の正面に
             * はしご・ツタ等があるか。
             */
            if (!StudentTerrainUtil.hasClimbableAhead(
                    level,
                    landing,
                    direction
            )) {
                continue;
            }

            /*
             * 着地後にその場で詰まらないよう、
             * 最低限の余裕を確認。
             */
            if (!StudentTerrainUtil.hasHeadRoom(level, landing)) {
                continue;
            }

            return StudentTerrainDecision.jump(
                    StudentTerrainUtil.centerOf(landing),
                    "jump_to_climb_w" + width
            );
        }

        return null;
    }
}