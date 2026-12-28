package com.licht_meilleur.blue_student.ai_archive.movement.strategy;

import com.licht_meilleur.blue_student.ai_archive.movement.StudentMovementPurpose;
import com.licht_meilleur.blue_student.ai.terrain.jump.StudentJumpProfile;

import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class CombatMovementStrategy
        implements StudentMovementStrategy {

    private static final int SEARCH_RADIUS = 7;

    private static final int MAX_CANDIDATES = 24;

    @Override
    public boolean supports(StudentMovementPurpose purpose) {

        return switch (purpose) {

            case APPROACH,

                 REPOSITION,

                 TAKE_COVER,

                 TAKE_HIGH_GROUND -> true;

            default -> false;
        };
    }

    @Override
    public List<StudentMovementCandidate> findCandidates(
            StudentMovementContext context
    ) {

        if (!context.hasValidReference()) {

            return List.of();
        }

        StudentMovementPurpose purpose =
                context.request().purpose();

        Vec3 enemyPosition =
                context.reference().position();

        double preferredDistance = Math.max(

                2.0D,

                context.request().preferredDistance()
        );

        StudentJumpProfile profile =
                StudentJumpProfile.capture(context.mob());

        /*
         * 生徒の身体能力から高所探索範囲を決める。
         *
         * 探索上限は処理負荷対策。
         */
        int searchUp = Math.min(

                5,

                Math.max(

                        2,

                        (int) Math.ceil(
                                profile.getMaximumJumpHeight()
                        )
                )
        );

        int searchDown = Math.min(

                5,

                Math.max(

                        0,

                        (int) Math.floor(
                                profile.safeFallDistance()
                        )
                )
        );

        Vec3 searchCenter = context.position();

        if (purpose == StudentMovementPurpose.APPROACH) {

            Vec3 direction =
                    StudentMovementPositionFinder.horizontalDirection(

                            enemyPosition.subtract(
                                    context.position()
                            )
                    );

            double currentDistance =
                    context.position().distanceTo(enemyPosition);

            double moveDistance = Math.min(

                    10.0D,

                    Math.max(

                            1.0D,

                            currentDistance - preferredDistance * 0.8D
                    )
            );

            searchCenter = context.position().add(

                    direction.scale(moveDistance)
            );
        }

        List<Vec3> positions =
                StudentMovementPositionFinder.findPositions(

                        context,

                        searchCenter,

                        SEARCH_RADIUS,

                        searchUp,

                        searchDown,

                        160
                );

        List<StudentMovementCandidate> candidates =
                new ArrayList<>();

        for (Vec3 position : positions) {

            StudentMovementCandidate candidate =
                    evaluatePosition(

                            context,

                            position,

                            preferredDistance,

                            purpose
                    );

            if (candidate != null) {

                candidates.add(candidate);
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

    private StudentMovementCandidate evaluatePosition(

            StudentMovementContext context,

            Vec3 position,

            double preferredDistance,

            StudentMovementPurpose purpose

    ) {

        Vec3 enemyPosition =
                context.reference().position();

        double movementDistance =
                position.distanceTo(context.position());

        if (movementDistance < 0.75D) {

            return null;
        }

        double enemyDistance =
                position.distanceTo(enemyPosition);

        double currentEnemyDistance =
                context.position().distanceTo(enemyPosition);

        double heightAdvantage =
                position.y - enemyPosition.y;

        double heightGain =
                position.y - context.position().y;

        boolean canSeeEnemy =
                hasFiringLine(

                        context,

                        position
                );

        boolean hasCover =
                hasBodyCover(

                        context,

                        position
                );

        double score =

                60.0D

                        - movementDistance * 1.2D

                        - Math.abs(
                        enemyDistance - preferredDistance
                ) * 3.0D

                        - context.getMemoryPenalty(position);

        String reason;

        switch (purpose) {

            case APPROACH -> {

                double gain =
                        currentEnemyDistance - enemyDistance;

                if (gain < 0.5D) {

                    return null;
                }

                /*
                 * 接近中の中継地点では
                 * 射線がなくても許可する。
                 */
                score += gain * 4.0D;

                if (canSeeEnemy) {

                    score += 15.0D;
                }

                reason = "combat_approach";
            }

            case REPOSITION -> {

                if (!canSeeEnemy) {

                    return null;
                }

                score += 25.0D;

                if (hasCover) {

                    score += 12.0D;
                }

                score +=

                        Math.max(0.0D, heightAdvantage)

                                * 3.0D;

                reason = "combat_reposition";
            }

            case TAKE_COVER -> {

                if (!hasCover) {

                    return null;
                }

                score += 35.0D;

                /*
                 * 身体を隠しながら射線が通る地点。
                 */
                if (canSeeEnemy) {

                    score += 15.0D;
                }

                reason = "combat_cover";
            }

            case TAKE_HIGH_GROUND -> {

                /*
                 * 現在地より高く、
                 * 敵よりも高い位置を要求。
                 */
                if (heightGain < 0.5D

                        || heightAdvantage < 1.0D

                        || !canSeeEnemy) {

                    return null;
                }

                score += 25.0D;

                score += Math.min(

                        5.0D,

                        heightAdvantage

                ) * 6.0D;

                reason = "combat_high_ground";
            }

            default -> {

                return null;
            }
        }

        return new StudentMovementCandidate(

                position,

                score,

                reason
        );
    }

    /*
     * 移動候補地点に立った場合の射線を予測する。
     *
     * 現在位置からの射線ではなく、
     * 仮想的な移動先から判定する。
     */
    private boolean hasFiringLine(

            StudentMovementContext context,

            Vec3 position

    ) {

        double eyeOffset =

                context.mob().getEyePosition().y

                        - context.mob().getY();

        Vec3 simulatedEye = position.add(

                0.0D,

                eyeOffset,

                0.0D
        );

        Vec3 enemyEye =
                context.reference().getEyePosition();

        return context.level().clip(

                new ClipContext(

                        simulatedEye,

                        enemyEye,

                        ClipContext.Block.COLLIDER,

                        ClipContext.Fluid.NONE,

                        context.mob()
                )

        ).getType() == HitResult.Type.MISS;
    }

    /*
     * 敵の視点から移動候補地点の身体を調べる。
     */
    private boolean hasBodyCover(

            StudentMovementContext context,

            Vec3 position

    ) {

        Vec3 enemyEye =
                context.reference().getEyePosition();

        double height =
                context.mob().getBbHeight();

        Vec3 lowerBody = position.add(

                0.0D,

                height * 0.30D,

                0.0D
        );

        Vec3 upperBody = position.add(

                0.0D,

                height * 0.65D,

                0.0D
        );

        return isBlocked(

                context,

                enemyEye,

                lowerBody

        ) && isBlocked(

                context,

                enemyEye,

                upperBody
        );
    }

    private boolean isBlocked(

            StudentMovementContext context,

            Vec3 start,

            Vec3 end

    ) {

        return context.level().clip(

                new ClipContext(

                        start,

                        end,

                        ClipContext.Block.COLLIDER,

                        ClipContext.Fluid.NONE,

                        context.mob()
                )

        ).getType() != HitResult.Type.MISS;
    }
}