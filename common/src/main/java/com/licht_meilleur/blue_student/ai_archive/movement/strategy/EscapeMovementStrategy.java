package com.licht_meilleur.blue_student.ai_archive.movement.strategy;

import com.licht_meilleur.blue_student.ai_archive.movement.StudentMovementPurpose;

import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class EscapeMovementStrategy
        implements StudentMovementStrategy {

    private static final double[] ANGLES = {

            0.0D,

            -30.0D, 30.0D,

            -60.0D, 60.0D,

            -90.0D, 90.0D,

            -120.0D, 120.0D
    };

    /*
     * 逃走距離の候補。
     */
    private static final double[] DISTANCE_MULTIPLIERS = {

            1.0D,

            0.65D,

            1.3D
    };

    private static final int MAX_CANDIDATES = 20;

    @Override
    public boolean supports(StudentMovementPurpose purpose) {

        return purpose == StudentMovementPurpose.RETREAT

                || purpose == StudentMovementPurpose.EVADE;
    }

    @Override
    public List<StudentMovementCandidate> findCandidates(
            StudentMovementContext context
    ) {

        if (!context.hasValidReference()) {

            return List.of();
        }

        Vec3 enemyPosition =
                context.reference().position();

        Vec3 currentPosition =
                context.position();

        double currentDistance =
                currentPosition.distanceTo(enemyPosition);

        double preferredDistance = Math.max(

                1.0D,

                context.request().preferredDistance()
        );

        Vec3 away =
                context.directionAwayFromReference();

        if (away.lengthSqr() < 0.0001D) {

            away = new Vec3(

                    0.0D,

                    0.0D,

                    1.0D
            );
        }

        double baseDistance = Math.min(

                15.0D,

                Math.max(

                        3.0D,

                        preferredDistance
                                - currentDistance
                                + 1.5D
                )
        );

        Vec3 previousDirection =
                context.memory().getLastMovementDirection();

        List<StudentMovementCandidate> candidates =
                new ArrayList<>();

        Set<Vec3> checked = new HashSet<>();

        for (double multiplier : DISTANCE_MULTIPLIERS) {

            double searchDistance = Math.min(

                    15.0D,

                    baseDistance * multiplier
            );

            for (double angle : ANGLES) {

                Vec3 direction =
                        StudentMovementPositionFinder.rotateHorizontal(

                                away,

                                angle
                        );

                Vec3 center = currentPosition.add(

                        direction.scale(searchDistance)
                );

                List<Vec3> positions =
                        StudentMovementPositionFinder.findPositions(

                                context,

                                center,

                                1,

                                2,

                                2,

                                3
                        );

                for (Vec3 position : positions) {

                    if (!checked.add(position)) {

                        continue;
                    }

                    double enemyDistance =
                            position.distanceTo(enemyPosition);

                    double gain =
                            enemyDistance - currentDistance;

                    /*
                     * 敵から離れられない地点は除外。
                     */
                    if (gain < 1.0D) {

                        continue;
                    }

                    Vec3 movementDirection =
                            StudentMovementPositionFinder.horizontalDirection(

                                    position.subtract(currentPosition)
                            );

                    double awayAlignment =
                            movementDirection.dot(away);

                    double moveDistance =
                            position.distanceTo(currentPosition);

                    double score =

                            gain * 4.0D

                                    + awayAlignment * 5.0D

                                    - moveDistance * 0.4D

                                    - Math.abs(angle) * 0.02D

                                    - context.getMemoryPenalty(position);

                    /*
                     * 希望する安全距離を確保できる。
                     */
                    if (enemyDistance >= preferredDistance) {

                        score += 15.0D;

                    } else {

                        score -=

                                (preferredDistance - enemyDistance)

                                        * 2.0D;
                    }

                    /*
                     * 直前の進行方向を維持しやすくする。
                     *
                     * 不必要な180度方向転換や
                     * ジグザグ逃走の抑制。
                     */
                    if (previousDirection.lengthSqr() > 0.0001D) {

                        double continuity =
                                movementDirection.dot(
                                        previousDirection
                                );

                        score += continuity * 8.0D;

                        if (continuity < -0.3D) {

                            score -= 10.0D;
                        }
                    }

                    candidates.add(

                            new StudentMovementCandidate(

                                    position,

                                    score,

                                    "retreat_position"
                            )
                    );
                }
            }
        }

        candidates.sort(

                Comparator.comparingDouble(

                        StudentMovementCandidate::score

                ).reversed()
        );

        return List.copyOf(

                candidates.subList(

                        0,

                        Math.min(
                                MAX_CANDIDATES,
                                candidates.size()
                        )
                )
        );
    }
}