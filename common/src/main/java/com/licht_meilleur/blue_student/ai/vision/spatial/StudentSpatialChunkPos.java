package com.licht_meilleur.blue_student.ai.vision.spatial;

import net.minecraft.core.BlockPos;

public record StudentSpatialChunkPos(
        int x,
        int y,
        int z
) {

    public static final int SIZE = 8;

    public static final int SHIFT = 3;

    public static final int MASK = SIZE - 1;

    public static final int CELL_COUNT =
            SIZE * SIZE * SIZE;

    public static StudentSpatialChunkPos from(
            BlockPos pos
    ) {

        return new StudentSpatialChunkPos(
                pos.getX() >> SHIFT,
                pos.getY() >> SHIFT,
                pos.getZ() >> SHIFT
        );
    }

    public static int localIndex(
            BlockPos pos
    ) {

        int localX = pos.getX() & MASK;
        int localY = pos.getY() & MASK;
        int localZ = pos.getZ() & MASK;

        return localX
                | (localY << SHIFT)
                | (localZ << (SHIFT * 2));
    }

    public BlockPos worldPosition(int index) {

        int localX = index & MASK;

        int localY =
                (index >> SHIFT) & MASK;

        int localZ =
                (index >> (SHIFT * 2)) & MASK;

        return new BlockPos(
                (x << SHIFT) + localX,
                (y << SHIFT) + localY,
                (z << SHIFT) + localZ
        );
    }

    public int minX() {
        return x << SHIFT;
    }

    public int minY() {
        return y << SHIFT;
    }

    public int minZ() {
        return z << SHIFT;
    }
}