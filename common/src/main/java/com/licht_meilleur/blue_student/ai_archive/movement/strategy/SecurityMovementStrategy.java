package com.licht_meilleur.blue_student.ai_archive.movement.strategy;

import com.licht_meilleur.blue_student.ai_archive.movement.StudentMovementPurpose;

import net.minecraft.world.phys.Vec3;

import java.util.List;

public final class SecurityMovementStrategy
        implements StudentMovementStrategy {

    @Override
    public boolean supports(StudentMovementPurpose purpose) {

        return switch (purpose) {

            case MOVE_TO,

                 RETURN,

                 RALLY,

                 RECOVER,

                 FACILITY -> true;

            default -> false;
        };
    }

    @Override
    public List<StudentMovementCandidate> findCandidates(
            StudentMovementContext context
    ) {

        Vec3 destination =
                context.request().destination();

        if (destination == null) {

            return List.of();
        }

        if (!context.isPositionAllowed(destination)) {

            return List.of();
        }

        /*
         * 警備・集合では指示された座標を
         * 勝手に変更しない。
         *
         * 到達方法はRoutePlannerに任せる。
         */
        return List.of(

                new StudentMovementCandidate(

                        destination,

                        100.0D,

                        "fixed_destination"
                )
        );
    }
}