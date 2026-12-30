package com.licht_meilleur.blue_student.ai_archive.movement.route;

import com.licht_meilleur.blue_student.ai_archive.movement.StudentMovementMemory;
import com.licht_meilleur.blue_student.ai_archive.movement.terrain.StudentClimbablePattern;
import com.licht_meilleur.blue_student.ai_archive.movement.terrain.StudentTerrainDecision;
import com.licht_meilleur.blue_student.ai_archive.movement.terrain.StudentTerrainUtil;

import com.licht_meilleur.blue_student.ai_archive.movement.waypoint.StudentWaypoint;
import com.licht_meilleur.blue_student.ai_archive.movement.waypoint.StudentWaypointType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

public final class StudentClimbRouteFinder {

    /*
     * 周囲360度のはしご探索範囲。
     */
    private static final int SEARCH_RADIUS = 16;

    private static final int SEARCH_DOWN = 2;

    private static final int SEARCH_UP = 3;

    private static final int MAX_CLIMB_HEIGHT = 8;

    /*
     * 経路探索負荷の上限。
     */
    private static final int MAX_PATH_CHECKS = 8;

    private static final double BASE_REACH_DISTANCE = 0.8D;

    private record ClimbCandidate(

            Vec3 base,

            Vec3 exit,

            int height,

            double score

    ) {
    }

    /*
     * はしごを利用した移動経路を探す。
     */
    public List<StudentWaypoint> findWaypointRoute(

            PathfinderMob mob,

            Vec3 destination,

            Predicate<Vec3> positionAllowed,

            @Nullable StudentMovementMemory memory

    ) {

        Level level = mob.level();

        BlockPos origin =
                StudentTerrainUtil.feetPos(
                        mob.position()
                );

        long now =
                level.getGameTime();

        List<ClimbCandidate> candidates =
                new ArrayList<>();

        /*
         * 前後左右すべてを探索する。
         */
        for (int dx = -SEARCH_RADIUS;
             dx <= SEARCH_RADIUS;
             dx++) {

            for (int dz = -SEARCH_RADIUS;
                 dz <= SEARCH_RADIUS;
                 dz++) {

                if (dx * dx + dz * dz
                        > SEARCH_RADIUS * SEARCH_RADIUS) {

                    continue;
                }

                for (int dy = -SEARCH_DOWN;
                     dy <= SEARCH_UP;
                     dy++) {

                    BlockPos base =
                            origin.offset(dx, dy, dz);

                    if (!level.hasChunkAt(base)) {

                        continue;
                    }

                    if (!StudentTerrainUtil.isClimbable(
                            level,
                            base
                    )) {

                        continue;
                    }

                    /*
                     * はしごの途中ではなく、
                     * 一番下のブロックを探索する。
                     */
                    if (StudentTerrainUtil.isClimbable(
                            level,
                            base.below()
                    )) {

                        continue;
                    }

                    /*
                     * 根元に安全に立てるか。
                     */
                    if (!StudentTerrainUtil.isStandable(
                            level,
                            base
                    )) {

                        continue;
                    }

                    collectCandidates(

                            mob,

                            destination,

                            base,

                            positionAllowed,

                            memory,

                            now,

                            candidates
                    );
                }
            }
        }

        /*
         * 評価点の高い登攀経路から確認する。
         */
        candidates.sort(

                Comparator.comparingDouble(

                        ClimbCandidate::score

                ).reversed()
        );

        int checkedPaths = 0;

        for (ClimbCandidate candidate : candidates) {

            Vec3 base = candidate.base();

            /*
             * 既にはしごの根元に到着している場合。
             */
            if (canStartClimbing(
                    mob,
                    base
            )) {

                StudentTerrainDecision decision =
                        StudentTerrainDecision.climb(

                                base,

                                candidate.exit(),

                                "climb_route_h"
                                        + candidate.height()
                        );

                return List.of(

                        StudentWaypoint.fromStep(

                                StudentRouteStep.terrain(decision),

                                StudentWaypointType.CLIMB_EXIT
                        )
                );
            }

            /*
             * はしごの根元までの通常経路を確認。
             */
            if (checkedPaths >= MAX_PATH_CHECKS) {

                break;
            }

            checkedPaths++;

            Path path =
                    mob.getNavigation().createPath(

                            BlockPos.containing(base),

                            0
                    );

            if (path == null

                    || !path.canReach()

                    || path.getNodeCount() <= 1) {

                continue;
            }

            if (!isSafeApproachPath(

                    mob,

                    path,

                    positionAllowed

            )) {

                continue;
            }

            /*
             * 登攀をすぐ開始せず、
             * まずは根元まで移動する。
             */
            StudentTerrainDecision climbDecision =
                    StudentTerrainDecision.climb(

                            base,

                            candidate.exit(),

                            "climb_route_h"
                                    + candidate.height()
                    );

            StudentRouteStep approachStep =
                    StudentRouteStep.navigate(

                            base,

                            path,

                            "climb_approach"
                    );

            StudentRouteStep climbStep =
                    StudentRouteStep.terrain(
                            climbDecision
                    );

            return List.of(

                    StudentWaypoint.fromStep(

                            approachStep,

                            StudentWaypointType.CLIMB_ENTRY
                    ),

                    StudentWaypoint.fromStep(

                            climbStep,

                            StudentWaypointType.CLIMB_EXIT
                    )
            );
        }

        return List.of();
    }

    @Nullable
    public StudentRouteStep findRoute(

            PathfinderMob mob,

            Vec3 destination,

            Predicate<Vec3> positionAllowed,

            @Nullable StudentMovementMemory memory

    ) {

        List<StudentWaypoint> route =
                findWaypointRoute(

                        mob,

                        destination,

                        positionAllowed,

                        memory
                );

        if (route.isEmpty()) {

            return null;
        }

        return route.getFirst().plannedStep();
    }

    /*
     * はしご上部の出口を探索する。
     */
    private void collectCandidates(

            PathfinderMob mob,

            Vec3 destination,

            BlockPos base,

            Predicate<Vec3> positionAllowed,

            @Nullable StudentMovementMemory memory,

            long now,

            List<ClimbCandidate> candidates

    ) {

        Vec3 basePosition =
                StudentTerrainUtil.centerOf(base);

        if (!positionAllowed.test(basePosition)) {

            return;
        }

        if (!StudentTerrainUtil.hasStableSupport(
                mob, basePosition
        )) {

            return;
        }

        if (memory != null

                && memory.isFailedPosition(
                basePosition,
                now
        )) {

            return;
        }

        /*
         * 登攀パターン側の共通処理で
         * 安全な退出地点を取得する。
         */
        List<StudentClimbablePattern.ClimbExit> exits =
                StudentClimbablePattern.findClimbExits(

                        mob,

                        base,

                        MAX_CLIMB_HEIGHT,

                        positionAllowed
                );

        double currentDistance =
                mob.position().distanceTo(destination);

        double approachDistance =
                mob.position().distanceTo(basePosition);

        double oldHeightDifference =
                Math.abs(destination.y - mob.getY());

        for (var exit : exits) {

            Vec3 exitPosition =
                    exit.position();

            if (memory != null) {

                if (memory.isFailedPosition(
                        exitPosition,
                        now
                )) {

                    continue;
                }

                StudentMovementMemory.TerrainMemory history =
                        memory.getTerrainMemory(

                                basePosition,

                                exitPosition,

                                StudentRouteAction.CLIMB,

                                now
                        );

                if (history != null

                        && !history.success()) {

                    continue;
                }
            }

            /*
             * 登攀後にどれだけ目的地へ近づくか。
             */
            double exitDistance =
                    exitPosition.distanceTo(destination);

            double progress =
                    currentDistance - exitDistance;

            double newHeightDifference =
                    Math.abs(
                            destination.y - exitPosition.y
                    );

            double verticalProgress =

                    oldHeightDifference

                            - newHeightDifference;

            /*
             * 従来方式で無関係な梯子を
             * 選択することを抑制する。
             *
             * 完全な逆算経路の場合は
             * この制限を適用しない。
             */
            if (progress < 0.25D
                    && verticalProgress < 1.0D) {

                continue;
            }

            /*
             * 目的地への進展だけでなく、
             * 退出後の行動しやすさも評価する。
             */
            double score =

                    progress * 5.0D

                            + verticalProgress * 3.0D

                            + exit.stableNeighbors() * 2.0D

                            - approachDistance * 0.6D

                            - exit.height() * 0.15D;

            candidates.add(

                    new ClimbCandidate(

                            basePosition,

                            exitPosition,

                            exit.height(),

                            score
                    )
            );
        }
    }

    /*
     * 現在地から直接登攀を開始できるか。
     *
     * 壁の向こうにあるはしごを誤って
     * 登ろうとすることを防止する。
     */
    public static boolean canStartClimbing(

            PathfinderMob mob,

            @Nullable Vec3 base

    ) {

        if (base == null

                || !mob.onGround()) {

            return false;
        }

        Vec3 difference =
                base.subtract(mob.position());

        if (Math.abs(difference.y) > 0.4D

                || difference.horizontalDistance()
                > BASE_REACH_DISTANCE) {

            return false;
        }

        Level level = mob.level();

        BlockPos baseBlock =
                BlockPos.containing(base);

        if (!level.hasChunkAt(baseBlock)

                || !StudentTerrainUtil.isClimbable(
                level,
                baseBlock
        )) {

            return false;
        }

        /*
         * 現在地から根元まで、
         * 身体が通過できるかを確認する。
         */
        int samples = Math.max(

                1,

                (int) Math.ceil(
                        difference.length() / 0.15D
                )
        );

        for (int i = 1; i <= samples; i++) {

            double ratio =
                    (double) i / samples;

            Vec3 offset =
                    difference.scale(ratio);

            Vec3 sample =
                    mob.position().add(offset);

            if (!level.hasChunkAt(
                    BlockPos.containing(sample)
            )) {

                return false;
            }

            if (!level.noCollision(

                    mob,

                    mob.getBoundingBox().move(offset)

            )) {

                return false;
            }

            if (!StudentTerrainUtil.hasSolidFloor(

                    level,

                    StudentTerrainUtil.feetPos(sample)

            )) {

                return false;
            }
        }

        return true;
    }

    /*
     * はしごへの接近経路が安全か確認する。
     */
    private boolean isSafeApproachPath(

            PathfinderMob mob,

            Path path,

            Predicate<Vec3> positionAllowed

    ) {

        for (int i = 0;
             i < path.getNodeCount();
             i++) {

            Node node = path.getNode(i);

            Vec3 position = new Vec3(

                    node.x + 0.5D,

                    node.y,

                    node.z + 0.5D
            );

            BlockPos feet =
                    BlockPos.containing(position);

            if (!mob.level().hasChunkAt(feet)

                    || !positionAllowed.test(position)) {

                return false;
            }

            if (i > 0) {

                Node previous =
                        path.getNode(i - 1);

                /*
                 * 通常移動で2段以上落下する
                 * 接近経路は採用しない。
                 */
                if (previous.y - node.y > 1) {

                    return false;
                }
            }
        }

        return true;
    }
}