package com.licht_meilleur.blue_student.ai_archive.movement.terrain;

import net.minecraft.core.Direction;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public record StudentTerrainContext(

        PathfinderMob mob,

        Level level,

        Vec3 currentPosition,

        Vec3 desiredDirection,

        int maxJumpGapWidth,

        int maxJumpUpHeight,

        int maxDropDownHeight,

        int maxClimbHeight
) {

    public Direction horizontalDirection() {

        double dx = desiredDirection.x;
        double dz = desiredDirection.z;

        if (Math.abs(dx) > Math.abs(dz)) {
            return dx >= 0.0D
                    ? Direction.EAST
                    : Direction.WEST;
        }

        return dz >= 0.0D
                ? Direction.SOUTH
                : Direction.NORTH;
    }
}