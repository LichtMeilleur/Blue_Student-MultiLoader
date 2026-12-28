package com.licht_meilleur.blue_student.ai_archive.movement.terrain;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public final class StudentFlatTerrainPattern
        implements StudentTerrainPattern {

    @Override
    public @Nullable StudentTerrainDecision analyze(
            StudentTerrainContext context
    ) {
        Level level = context.level();
        BlockPos currentFeet =
                StudentTerrainUtil.feetPos(
                        context.currentPosition()
                );

        Direction direction =
                context.horizontalDirection();

        BlockPos front =
                StudentTerrainUtil.forward(
                        currentFeet,
                        direction,
                        1
                );

        /*
         * 同じ高さに進める。
         */
        if (StudentTerrainUtil.isStandable(level, front)) {
            return StudentTerrainDecision.walk(
                    StudentTerrainUtil.centerOf(front),
                    "flat_walk"
            );
        }

        /*
         * 1段上がれる。
         */
        BlockPos stepUp = front.above();
        if (StudentTerrainUtil.isStandable(level, stepUp)) {
            return StudentTerrainDecision.jump(
                    StudentTerrainUtil.centerOf(stepUp),
                    "step_up_1"
            );
        }

        /*
         * 1段下に降りられる。
         */
        BlockPos stepDown = front.below();
        if (StudentTerrainUtil.isStandable(level, stepDown)) {
            return StudentTerrainDecision.walk(
                    StudentTerrainUtil.centerOf(stepDown),
                    "step_down_1"
            );
        }

        return null;
    }
}