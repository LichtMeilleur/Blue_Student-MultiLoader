package com.licht_meilleur.blue_student.ai.movement.terrain.jump;

import net.minecraft.world.phys.Vec3;

import java.util.List;

public record StudentJumpTrajectory(

        Vec3 startPosition,

        Vec3 targetPosition,

        Vec3 initialVelocity,

        Vec3 landingPosition,

        List<Vec3> points,

        int flightTicks,

        double highestY

) {

    public StudentJumpTrajectory {

        points = List.copyOf(points);
    }

    public double getHorizontalDistance() {

        return Math.hypot(
                landingPosition.x - startPosition.x,
                landingPosition.z - startPosition.z
        );
    }

    public double getJumpHeight() {

        return highestY - startPosition.y;
    }

    public double getLaunchSpeed() {

        return initialVelocity.length();
    }

    public double getLaunchAngle() {

        return Math.toDegrees(
                Math.atan2(
                        initialVelocity.y,
                        initialVelocity.horizontalDistance()
                )
        );
    }
}