package com.licht_meilleur.blue_student.ai.movement.terrain;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class StudentTerrainUtil {

    private StudentTerrainUtil() {
    }

    public static BlockPos feetPos(
            Vec3 position
    ) {
        return BlockPos.containing(
                position.x,
                position.y + 0.05D,
                position.z
        );
    }

    public static Vec3 centerOf(
            BlockPos feet
    ) {
        return new Vec3(
                feet.getX() + 0.5D,
                feet.getY(),
                feet.getZ() + 0.5D
        );
    }

    public static boolean isClimbable(
            Level level,
            BlockPos pos
    ) {
        return level.getBlockState(pos)
                .is(BlockTags.CLIMBABLE);
    }

    public static boolean isEnterable(
            Level level,
            BlockPos pos
    ) {
        BlockState state = level.getBlockState(pos);

        if (isClimbable(level, pos)) {
            return true;
        }

        return state.getCollisionShape(level, pos).isEmpty()
                && level.getFluidState(pos).isEmpty();
    }

    public static boolean hasHeadRoom(
            Level level,
            BlockPos feet
    ) {
        return isEnterable(level, feet)
                && isEnterable(level, feet.above());
    }

    public static boolean hasSolidFloor(
            Level level,
            BlockPos feet
    ) {
        BlockPos floor = feet.below();

        return !level.getBlockState(floor)
                .getCollisionShape(level, floor)
                .isEmpty();
    }

    public static boolean isStandable(
            Level level,
            BlockPos feet
    ) {
        return hasHeadRoom(level, feet)
                && hasSolidFloor(level, feet);
    }

    public static BlockPos forward(
            BlockPos origin,
            Direction direction,
            int distance
    ) {
        return origin.relative(direction, distance);
    }

    /**
     * 指定した足元位置から見て、
     * 正面に登攀可能ブロックがあるか。
     *
     * ladder / vine など BlockTags.CLIMBABLE を使用。
     */
    public static boolean hasClimbableAhead(
            Level level,
            BlockPos feet,
            Direction direction
    ) {
        BlockPos front = feet.relative(direction);

        /*
         * 正面1列に climbable があるか確認。
         * 低い位置から少し上まで見ておく。
         */
        for (int dy = 0; dy <= 3; dy++) {
            if (isClimbable(level, front.above(dy))) {
                return true;
            }
        }

        return false;
    }
}