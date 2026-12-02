package com.licht_meilleur.blue_student.ai.movement.strategy;

import com.licht_meilleur.blue_student.ai.movement.brain.StudentMovementPurpose;

import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class FollowMovementStrategy
        implements StudentMovementStrategy {

    private static final double[] ANGLES = {

            0.0D,

            -45.0D, 45.0D,

            -90.0D, 90.0D,

            -135.0D, 135.0D,

            180.0D
    };

    @Override
    public boolean supports(StudentMovementPurpose purpose) {

        return purpose == StudentMovementPurpose.FOLLOW;
    }

    @Override
    public List<StudentMovementCandidate> findCandidates(
            StudentMovementContext context
    ) {

        if (!context.hasValidReference()) {

            return List.of();
        }

        Vec3 referencePosition =
                context.reference().position();

        double preferredDistance = Math.max(

                0.5D,

                context.request().preferredDistance()
        );

        Vec3 direction =
                context.directionAwayFromReference();

        if (direction.lengthSqr() < 0.0001D) {

            direction = new Vec3(

                    0.0D,

                    0.0D,

                    1.0D
            );
        }

        List<StudentMovementCandidate> candidates =
                new ArrayList<>();

        Set<Vec3> checked = new HashSet<>();

        /*
         * 到着時に少し余裕ができるよう、
         * 希望距離より内側を探索する。
         */
        double radius = preferredDistance * 0.7D;

        for (double angle : ANGLES) {

            Vec3 rotated =
                    StudentMovementPositionFinder.rotateHorizontal(

                            direction,

                            angle
                    );

            Vec3 center = referencePosition.add(

                    rotated.scale(radius)
            );

            List<Vec3> positions =
                    StudentMovementPositionFinder.findPositions(

                            context,

                            center,

                            1,

                            2,

                            2,

                            4
                    );

            for (Vec3 position : positions) {

                if (!checked.add(position)) {

                    continue;
                }

                double ownerDistance =
                        position.distanceTo(referencePosition);

                /*
                 * 希望追従範囲に入れない候補は除外。
                 */
                if (ownerDistance > preferredDistance) {

                    continue;
                }

                double movementDistance =
                        position.distanceTo(context.position());

                double score =

                        100.0D

                                - movementDistance * 2.0D

                                - Math.abs(
                                ownerDistance - radius
                        ) * 3.0D

                                - Math.abs(angle) * 0.02D

                                - context.getMemoryPenalty(position);

                candidates.add(

                        new StudentMovementCandidate(

                                position,

                                score,

                                "follow_position"
                        )
                );
            }
        }

        candidates.sort(

                Comparator.comparingDouble(

                        StudentMovementCandidate::score

                ).reversed()
        );

        return candidates;
    }
}