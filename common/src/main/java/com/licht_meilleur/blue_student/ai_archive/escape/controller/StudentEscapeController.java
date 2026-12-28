package com.licht_meilleur.blue_student.ai_archive.escape.controller;

import com.licht_meilleur.blue_student.ai_archive.combat.StudentCombatArea;
import com.licht_meilleur.blue_student.student.IStudentEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class StudentEscapeController {

    /*
     * 経路探索の最大試行回数。
     */
    private static final int MAX_PATH_CHECKS = 12;

    /*
     * 有効な経路が何個見つかったら
     * 比較を終了するか。
     */
    private static final int MAX_VALID_PATHS = 4;

    /*
     * 基本的には長距離逃走を優先。
     */
    private static final int[] SEARCH_RADII = {
            8, 12, 15
    };

    /*
     * 長距離経路が存在しない場合の予備。
     */
    private static final int[] FALLBACK_RADII = {
            4, 6
    };

    private static final int[] HEIGHT_OFFSETS = {
            0, 1, -1, 2, -2
    };

    private static final int[] SEARCH_ANGLES = {
            0,
            30, -30,
            60, -60,
            90, -90,
            120, -120,
            150, -150,
            180
    };

    /*
     * 進行方向を維持する補正。
     */
    private static final double DIRECTION_WEIGHT = 12.0D;

    /*
     * 急な方向転換に対する減点。
     */
    private static final double TURN_BACK_PENALTY = 15.0D;

    /*
     * 曲がり角に対する減点。
     */
    private static final double PATH_TURN_PENALTY = 2.0D;

    /*
     * 経路途中で敵に近づく場合の減点。
     */
    private static final double PATH_DANGER_WEIGHT = 10.0D;

    private StudentEscapeController() {
    }

    public record EscapeRoute(

            Vec3 destination,

            Path path,

            double score

    ) {
    }

    private record Candidate(

            Vec3 position,

            double score

    ) {
    }

    /*
     * 旧コードとの互換性維持。
     */
    @Nullable
    public static EscapeRoute findEscapeRoute(

            PathfinderMob mob,

            IStudentEntity student,

            List<? extends LivingEntity> threats,

            @Nullable Vec3 previousDestination
    ) {

        return findEscapeRoute(

                mob,

                student,

                threats,

                previousDestination,

                Vec3.ZERO
        );
    }

    /*
     * 新しい逃走経路探索。
     */
    @Nullable
    public static EscapeRoute findEscapeRoute(

            PathfinderMob mob,

            IStudentEntity student,

            List<? extends LivingEntity> threats,

            @Nullable Vec3 previousDestination,

            Vec3 previousDirection
    ) {

        if (!(mob.level() instanceof ServerLevel level)
                || threats.isEmpty()) {

            return null;
        }

        Vec3 currentPosition =
                mob.position();

        LivingEntity nearest =
                threats.stream()

                        .min(
                                Comparator.comparingDouble(
                                        mob::distanceToSqr
                                )
                        )

                        .orElse(null);

        if (nearest == null) {

            return null;
        }

        /*
         * 敵から離れる方向。
         */
        Vec3 away =
                horizontalDirection(

                        currentPosition.subtract(
                                nearest.position()
                        )
                );

        if (away.lengthSqr() < 0.000001D) {

            away = new Vec3(
                    1.0D,
                    0.0D,
                    0.0D
            );
        }

        /*
         * 現在の進行方向。
         */
        Vec3 forward =
                horizontalDirection(
                        previousDirection
                );

        if (forward.lengthSqr() < 0.000001D) {

            forward = away;
        }

        /*
         * 最初は長距離の経路を探索。
         */
        List<Candidate> candidates =
                collectCandidates(

                        level,

                        mob,

                        student,

                        threats,

                        currentPosition,

                        previousDestination,

                        away,

                        forward,

                        SEARCH_RADII,

                        false
                );

        EscapeRoute best =
                evaluateCandidates(

                        mob,

                        threats,

                        candidates,

                        currentPosition,

                        forward
                );

        if (best != null) {

            return best;
        }

        /*
         * 長距離の逃走経路がなければ、
         * 短距離の逃走先を探索する。
         */
        candidates =
                collectCandidates(

                        level,

                        mob,

                        student,

                        threats,

                        currentPosition,

                        previousDestination,

                        away,

                        forward,

                        FALLBACK_RADII,

                        true
                );

        return evaluateCandidates(

                mob,

                threats,

                candidates,

                currentPosition,

                forward
        );
    }

    /*
     * 逃走先の候補を収集する。
     *
     * この段階では経路探索を実行しない。
     */
    private static List<Candidate> collectCandidates(

            ServerLevel level,

            PathfinderMob mob,

            IStudentEntity student,

            List<? extends LivingEntity> threats,

            Vec3 currentPosition,

            @Nullable Vec3 previousDestination,

            Vec3 away,

            Vec3 forward,

            int[] radii,

            boolean fallback
    ) {

        List<Candidate> candidates =
                new ArrayList<>();

        Set<BlockPos> checked =
                new HashSet<>();

        double currentSafety =
                getNearestThreatDistance(

                        currentPosition,

                        threats
                );

        for (int radius : radii) {

            for (int angle : SEARCH_ANGLES) {

                Vec3 direction =
                        rotateHorizontal(

                                away,

                                angle
                        );

                Vec3 horizontal =
                        currentPosition.add(

                                direction.scale(
                                        radius
                                )
                        );

                for (int height : HEIGHT_OFFSETS) {

                    Vec3 raw =
                            horizontal.add(

                                    0.0D,

                                    height,

                                    0.0D
                            );

                    /*
                     * 警備範囲を維持する。
                     */
                    Vec3 clamped =
                            StudentCombatArea.clampMovePosition(

                                    student,

                                    raw
                            );

                    if (clamped == null) {

                        continue;
                    }

                    BlockPos feet =
                            BlockPos.containing(
                                    clamped
                            );

                    if (!checked.add(feet)) {

                        continue;
                    }

                    Vec3 position =
                            new Vec3(

                                    feet.getX() + 0.5D,

                                    feet.getY(),

                                    feet.getZ() + 0.5D
                            );

                    /*
                     * ブロック中央への補正によって
                     * 警備範囲外へ出ないか再確認。
                     */
                    Vec3 checkedPosition =
                            StudentCombatArea.clampMovePosition(

                                    student,

                                    position
                            );

                    if (checkedPosition == null

                            || checkedPosition.distanceToSqr(
                            position
                    ) > 0.0001D) {

                        continue;
                    }

                    double moveDistance =
                            position.distanceTo(
                                    currentPosition
                            );

                    double minimumDistance =
                            fallback
                                    ? 2.0D
                                    : 4.0D;

                    if (moveDistance
                            < minimumDistance) {

                        continue;
                    }

                    if (!isSafePosition(

                            level,

                            mob,

                            feet,

                            position
                    )) {

                        continue;
                    }

                    double safety =
                            getNearestThreatDistance(

                                    position,

                                    threats
                            );

                    double safetyGain =
                            safety - currentSafety;

                    /*
                     * 通常経路では敵から離れる。
                     *
                     * 予備経路では壁際から抜けるため、
                     * わずかな接近を許容する。
                     */
                    if (!fallback
                            && safetyGain < 0.5D) {

                        continue;
                    }

                    if (fallback
                            && safetyGain < -1.0D) {

                        continue;
                    }

                    /*
                     * 実際の移動先に対する方向。
                     */
                    Vec3 actualDirection =
                            horizontalDirection(

                                    position.subtract(
                                            currentPosition
                                    )
                            );

                    /*
                     * 基本評価。
                     */
                    double score =
                            safetyGain * 5.0D;

                    /*
                     * 敵から離れる方向を評価。
                     */
                    score +=
                            actualDirection.dot(away)
                                    * 3.0D;

                    /*
                     * 進行方向を維持する。
                     *
                     * 前方なら加点、
                     * 後方なら減点。
                     */
                    double directionDot =
                            actualDirection.dot(
                                    forward
                            );

                    score +=
                            directionDot
                                    * DIRECTION_WEIGHT;

                    /*
                     * 90度以上の方向転換を減点。
                     */
                    if (directionDot < 0.0D) {

                        score -=
                                Math.abs(directionDot)
                                        * TURN_BACK_PENALTY;
                    }

                    /*
                     * 短すぎる移動を避ける。
                     */
                    score +=
                            Math.min(
                                    moveDistance,
                                    12.0D
                            ) * 0.3D;

                    /*
                     * 前回の目的地に戻るような
                     * 移動を減点する。
                     */
                    if (previousDestination != null

                            && position.distanceToSqr(
                            previousDestination
                    ) < 4.0D) {

                        score -= 10.0D;
                    }

                    candidates.add(

                            new Candidate(

                                    position,

                                    score
                            )
                    );
                }
            }
        }

        /*
         * 評価が高い候補を優先する。
         */
        candidates.sort(

                Comparator.comparingDouble(
                        Candidate::score
                ).reversed()
        );

        return candidates;
    }

    /*
     * 上位候補から実際の経路を生成し、
     * 経路全体を比較する。
     */
    @Nullable
    private static EscapeRoute evaluateCandidates(

            PathfinderMob mob,

            List<? extends LivingEntity> threats,

            List<Candidate> candidates,

            Vec3 currentPosition,

            Vec3 forward
    ) {

        EscapeRoute best = null;

        int pathChecks = 0;

        int validPaths = 0;

        for (Candidate candidate : candidates) {

            if (pathChecks >= MAX_PATH_CHECKS

                    || validPaths >= MAX_VALID_PATHS) {

                break;
            }

            pathChecks++;

            Path path =
                    mob.getNavigation().createPath(

                            BlockPos.containing(
                                    candidate.position()
                            ),

                            0
                    );

            if (path == null

                    || !path.canReach()

                    || path.getNodeCount() <= 1) {

                continue;
            }

            validPaths++;

            /*
             * 目的地評価に経路評価を加算。
             */
            double pathScore =
                    evaluatePath(

                            mob,

                            path,

                            currentPosition,

                            candidate.position(),

                            forward,

                            threats
                    );

            double totalScore =
                    candidate.score()
                            + pathScore;

            EscapeRoute route =
                    new EscapeRoute(

                            candidate.position(),

                            path,

                            totalScore
                    );

            if (best == null

                    || totalScore > best.score()) {

                best = route;
            }
        }

        return best;
    }

    /*
     * 経路途中の安全性・直線性・方向を評価。
     */
    private static double evaluatePath(

            PathfinderMob mob,

            Path path,

            Vec3 start,

            Vec3 destination,

            Vec3 forward,

            List<? extends LivingEntity> threats
    ) {

        double score = 0.0D;

        double pathLength = 0.0D;

        double turnPenalty = 0.0D;

        double initialSafety =
                getNearestThreatDistance(

                        start,

                        threats
                );

        double minimumSafety =
                initialSafety;

        Vec3 previousPoint = start;

        Vec3 previousDirection =
                Vec3.ZERO;

        boolean firstDirection = true;

        for (int i = 0;

             i < path.getNodeCount();

             i++) {

            Vec3 point =
                    path.getEntityPosAtNode(

                            mob,

                            i
                    );

            Vec3 segment =
                    point.subtract(
                            previousPoint
                    );

            double segmentLength =
                    segment.length();

            /*
             * 微小なノードは無視。
             */
            if (segmentLength < 0.1D) {

                continue;
            }

            pathLength += segmentLength;

            Vec3 direction =
                    horizontalDirection(
                            segment
                    );

            if (direction.lengthSqr()
                    > 0.000001D) {

                /*
                 * 経路の最初の進行方向を評価。
                 *
                 * 目的地が前方にあっても、
                 * 最初に後ろへ進む経路は減点。
                 */
                if (firstDirection) {

                    double alignment =
                            direction.dot(
                                    forward
                            );

                    score +=
                            alignment * 8.0D;

                    if (alignment < 0.0D) {

                        score -=
                                Math.abs(alignment)
                                        * 10.0D;
                    }

                    firstDirection = false;
                }

                /*
                 * 前のノードとの方向差を調べる。
                 */
                if (previousDirection.lengthSqr()
                        > 0.000001D) {

                    double dot =
                            direction.dot(
                                    previousDirection
                            );

                    dot = Math.max(
                            -1.0D,
                            Math.min(1.0D, dot)
                    );

                    /*
                     * 直線ならほぼ0。
                     * 90度で1。
                     * 180度で2。
                     */
                    turnPenalty +=
                            1.0D - dot;
                }

                previousDirection =
                        direction;
            }

            /*
             * 経路途中で敵に接近しないか確認。
             */
            double safety =
                    getNearestThreatDistance(

                            point,

                            threats
                    );

            minimumSafety =
                    Math.min(
                            minimumSafety,
                            safety
                    );

            previousPoint = point;
        }

        /*
         * 曲がり角が多い経路を減点。
         */
        score -=
                turnPenalty
                        * PATH_TURN_PENALTY;

        /*
         * 目的地までの直線距離。
         */
        double directDistance =
                start.distanceTo(
                        destination
                );

        /*
         * 必要以上に遠回りする経路を減点。
         */
        double extraDistance =
                Math.max(

                        0.0D,

                        pathLength - directDistance
                );

        score -=
                extraDistance * 1.5D;

        /*
         * 経路途中で敵へ接近する場合は減点。
         */
        double dangerIncrease =
                Math.max(

                        0.0D,

                        initialSafety - minimumSafety
                );

        score -=
                dangerIncrease
                        * PATH_DANGER_WEIGHT;

        /*
         * 直線的な逃走経路を加点。
         */
        if (pathLength > 0.1D) {

            double straightness =
                    Math.min(

                            1.0D,

                            directDistance
                                    / pathLength
                    );

            score +=
                    straightness * 6.0D;
        }

        return score;
    }

    /*
     * 一番近い敵との距離。
     */
    private static double getNearestThreatDistance(

            Vec3 position,

            List<? extends LivingEntity> threats
    ) {

        double nearest =
                Double.MAX_VALUE;

        for (LivingEntity threat : threats) {

            double distance =
                    position.distanceTo(
                            threat.position()
                    );

            nearest =
                    Math.min(
                            nearest,
                            distance
                    );
        }

        return nearest;
    }

    /*
     * 逃走先の安全性確認。
     */
    private static boolean isSafePosition(

            ServerLevel level,

            PathfinderMob mob,

            BlockPos feet,

            Vec3 position
    ) {

        BlockPos head =
                feet.above();

        BlockPos floor =
                feet.below();

        if (!level.hasChunkAt(feet)

                || !level.hasChunkAt(head)

                || !level.hasChunkAt(floor)) {

            return false;
        }

        var feetState =
                level.getBlockState(feet);

        var headState =
                level.getBlockState(head);

        var floorState =
                level.getBlockState(floor);

        /*
         * 足元と頭上の空間。
         */
        if (!feetState
                .getCollisionShape(level, feet)
                .isEmpty()) {

            return false;
        }

        if (!headState
                .getCollisionShape(level, head)
                .isEmpty()) {

            return false;
        }

        /*
         * 床が存在すること。
         */
        if (floorState
                .getCollisionShape(level, floor)
                .isEmpty()) {

            return false;
        }

        /*
         * 危険ブロックを除外。
         */
        if (floorState.is(Blocks.MAGMA_BLOCK)

                || floorState.is(Blocks.CACTUS)

                || floorState.is(Blocks.CAMPFIRE)

                || floorState.is(Blocks.SOUL_CAMPFIRE)

                || feetState.is(Blocks.FIRE)

                || feetState.is(Blocks.SOUL_FIRE)

                || feetState.is(Blocks.POWDER_SNOW)) {

            return false;
        }

        /*
         * 水・溶岩などは除外。
         */
        if (!level.getFluidState(feet).isEmpty()

                || !level.getFluidState(head).isEmpty()) {

            return false;
        }

        Vec3 offset =
                position.subtract(
                        mob.position()
                );

        return level.noCollision(

                mob,

                mob.getBoundingBox().move(
                        offset
                )
        );
    }

    /*
     * 水平方向の単位ベクトル。
     */
    private static Vec3 horizontalDirection(
            Vec3 direction
    ) {

        Vec3 horizontal =
                new Vec3(

                        direction.x,

                        0.0D,

                        direction.z
                );

        if (horizontal.lengthSqr()
                < 0.000001D) {

            return Vec3.ZERO;
        }

        return horizontal.normalize();
    }

    /*
     * 水平方向の回転。
     */
    private static Vec3 rotateHorizontal(

            Vec3 direction,

            double angleDegrees
    ) {

        double radians =
                Math.toRadians(
                        angleDegrees
                );

        double cos =
                Math.cos(radians);

        double sin =
                Math.sin(radians);

        return new Vec3(

                direction.x * cos
                        - direction.z * sin,

                0.0D,

                direction.x * sin
                        + direction.z * cos

        ).normalize();
    }
}