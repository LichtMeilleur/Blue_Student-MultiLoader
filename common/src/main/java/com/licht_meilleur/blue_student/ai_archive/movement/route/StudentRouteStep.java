package com.licht_meilleur.blue_student.ai_archive.movement.route;

import com.licht_meilleur.blue_student.ai_archive.movement.terrain.StudentTerrainDecision;

import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

public record StudentRouteStep(

        StudentRouteAction action,

        Vec3 destination,

        @Nullable Path path,

        @Nullable StudentTerrainDecision terrainDecision,

        String reason

) {

    public static StudentRouteStep navigate(

            Vec3 destination,

            Path path,

            String reason

    ) {

        return new StudentRouteStep(

                StudentRouteAction.NAVIGATE,

                destination,

                path,

                null,

                reason
        );
    }

    public static StudentRouteStep terrain(
            StudentTerrainDecision decision
    ) {

        StudentRouteAction action =
                switch (decision.action()) {

                    case JUMP ->
                            StudentRouteAction.JUMP;

                    case CLIMB ->
                            StudentRouteAction.CLIMB;

                    case DROP ->
                            StudentRouteAction.DROP;

                    default ->
                            StudentRouteAction.BLOCKED;
                };

        return new StudentRouteStep(

                action,

                decision.target(),

                null,

                decision,

                decision.reason()
        );
    }

    public static StudentRouteStep blocked(
            Vec3 position,
            String reason
    ) {

        return new StudentRouteStep(

                StudentRouteAction.BLOCKED,

                position,

                null,

                null,

                reason
        );
    }

    public boolean isTerrainAction() {

        return action == StudentRouteAction.JUMP

                || action == StudentRouteAction.CLIMB

                || action == StudentRouteAction.DROP;
    }
}