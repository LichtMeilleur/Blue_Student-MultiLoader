package com.licht_meilleur.blue_student.ai_archive.movement.waypoint;

import com.licht_meilleur.blue_student.ai_archive.movement.route.StudentRouteStep;

import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public record StudentWaypoint(

        Vec3 position,

        StudentWaypointType type,

        double arrivalDistance,

        @Nullable StudentRouteStep plannedStep,

        String reason

) {

    public static StudentWaypoint of(

            Vec3 position,

            StudentWaypointType type,

            String reason

    ) {

        return new StudentWaypoint(

                position,

                type,

                0.65D,

                null,

                reason
        );
    }

    public static StudentWaypoint fromStep(

            StudentRouteStep step,

            StudentWaypointType type

    ) {

        return new StudentWaypoint(

                step.destination(),

                type,

                0.65D,

                step,

                step.reason()
        );
    }

    public static StudentWaypoint finalDestination(

            Vec3 position,

            double arrivalDistance

    ) {

        return new StudentWaypoint(

                position,

                StudentWaypointType.FINAL_DESTINATION,

                arrivalDistance,

                null,

                "final_destination"
        );
    }

    public boolean isFinalDestination() {

        return type ==
                StudentWaypointType.FINAL_DESTINATION;
    }
}