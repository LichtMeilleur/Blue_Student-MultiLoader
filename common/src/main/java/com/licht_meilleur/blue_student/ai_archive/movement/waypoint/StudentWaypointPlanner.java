package com.licht_meilleur.blue_student.ai_archive.movement.waypoint;

import com.licht_meilleur.blue_student.ai_archive.movement.StudentMovementMemory;

import com.licht_meilleur.blue_student.ai_archive.movement.layer.StudentLayerPathFinder;
import com.licht_meilleur.blue_student.ai.movement.layer.StudentMovementLayer;
import com.licht_meilleur.blue_student.ai_archive.movement.layer.StudentMovementLayerBuilder;
import com.licht_meilleur.blue_student.ai_archive.movement.layer.StudentMovementLayerMap;
import com.licht_meilleur.blue_student.ai_archive.movement.route.StudentClimbRouteFinder;
import com.licht_meilleur.blue_student.ai_archive.movement.route.StudentRouteStep;

import com.licht_meilleur.blue_student.ai_archive.movement.terrain.StudentClimbablePattern;
import com.licht_meilleur.blue_student.ai_archive.movement.terrain.StudentTerrainDecision;
import com.licht_meilleur.blue_student.ai_archive.movement.terrain.StudentTerrainUtil;
import com.licht_meilleur.blue_student.ai.terrain.jump.StudentJumpPlanner;
import com.licht_meilleur.blue_student.ai.terrain.jump.StudentJumpProfile;
import com.licht_meilleur.blue_student.ai.terrain.jump.StudentJumpTrajectory;
import com.licht_meilleur.blue_student.ai_archive.vision.memory.StudentSpatialMemory;
import com.licht_meilleur.blue_student.ai.vision.spatial.StudentBlockFlags;
import com.licht_meilleur.blue_student.ai_archive.vision.terrain.StudentTerrainIndex;
import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;
import com.licht_meilleur.blue_student.ai_archive.vision.StudentVisionSensor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

public final class StudentWaypointPlanner {

    private static final int HORIZONTAL_DISTANCE = 12;

    private static final int VERTICAL_TRANSITION_HEIGHT = 4;

    private static final int VISION_DISTANCE = 16;

    private static final int MAX_PATH_CHECKS = 12;

    private static final int MAX_JUMP_CHECKS = 8;

    /*
     * 前後左右と斜め方向。
     *
     * 生徒が向いている方向には依存しない。
     */
    private static final int[][] DIRECTIONS = {

            { 1,  0},
            {-1,  0},

            { 0,  1},
            { 0, -1},

            { 1,  1},
            { 1, -1},

            {-1,  1},
            {-1, -1}
    };

    private static final int[] HEIGHT_OFFSETS = {

            0,

            1, -1,

            2, -2,

            3, -3
    };

    private final StudentMovementLayerBuilder layerBuilder =
            new StudentMovementLayerBuilder();

    private final StudentLayerPathFinder layerPathFinder =
            new StudentLayerPathFinder();

    private final StudentClimbRouteFinder climbRouteFinder =
            new StudentClimbRouteFinder();

    private record Candidate(

            Vec3 position,

            double score

    ) {
    }
    private static final int REVERSE_SEARCH_RADIUS = 16;

    private static final int REVERSE_VERTICAL_RANGE = 8;

    private static final int REVERSE_MAX_ATTEMPTS = 4;

    private static final int MAX_REVERSE_CLIMB_HEIGHT = 8;

    private static final int[][] CARDINAL_DIRECTIONS = {

            { 1,  0},
            {-1,  0},

            { 0,  1},
            { 0, -1}
    };


    public List<StudentWaypoint> plan(

            PathfinderMob mob,

            Vec3 finalDestination,

            double arrivalDistance,

            boolean allowJump,

            boolean allowClimb,

            boolean allowDrop,

            Predicate<Vec3> positionAllowed,

            StudentMovementMemory movementMemory,

            StudentWaypointMemory waypointMemory

    ) {

        Vec3 origin = mob.position();

        long now = mob.level().getGameTime();

        waypointMemory.tick(now);

        /*
         * 既に記憶している地形から
         * 目的地までの経路全体を逆算する。
         */
        List<StudentWaypoint> rememberedRoute =
                findRememberedRoute(

                        mob,

                        finalDestination,

                        arrivalDistance,

                        allowJump,

                        allowClimb,

                        allowDrop,

                        positionAllowed,

                        movementMemory,

                        waypointMemory
                );

        if (!rememberedRoute.isEmpty()) {

            return rememberedRoute;
        }

        double heightDifference =
                finalDestination.y - origin.y;

        double horizontalDistance =
                finalDestination.subtract(origin)
                        .horizontalDistance();

        /*
         * ========================================
         * 1. 近くの目的地まで直接到達できる場合。
         * ========================================
         */
        if (horizontalDistance <= HORIZONTAL_DISTANCE

                && Math.abs(heightDifference)
                < VERTICAL_TRANSITION_HEIGHT

                && positionAllowed.test(finalDestination)) {

            Path directPath =
                    mob.getNavigation().createPath(

                            BlockPos.containing(finalDestination),

                            0
                    );

            if (isSafePath(

                    mob,

                    directPath,

                    positionAllowed

            )) {

                return List.of(

                        StudentWaypoint.finalDestination(

                                finalDestination,

                                arrivalDistance
                        )
                );
            }
        }

        /*
         * ========================================
         * 2. 大きな高度差の解消。
         * ========================================
         *
         * はしごへの接近と登攀を一組として保持する。
         */
        if (allowClimb

                && heightDifference
                >= VERTICAL_TRANSITION_HEIGHT) {

            List<StudentWaypoint> climbRoute =
                    climbRouteFinder.findWaypointRoute(

                            mob,

                            finalDestination,

                            positionAllowed,

                            movementMemory
                    );

            if (!climbRoute.isEmpty()) {

                boolean failed = false;

                for (StudentWaypoint point : climbRoute) {

                    if (waypointMemory.isFailed(

                            point.position(),

                            now

                    )) {

                        failed = true;

                        break;
                    }
                }

                if (!failed) {

                    return climbRoute;
                }
            }
        }

        /*
         * ========================================
         * 3. 周囲の足場から中継地点を探索。
         * ========================================
         */
        List<Candidate> candidates =
                collectCandidates(

                        mob,

                        finalDestination,

                        positionAllowed,

                        movementMemory,

                        waypointMemory,

                        now
                );

        int pathChecks = 0;

        int jumpChecks = 0;

        for (Candidate candidate : candidates) {

            Vec3 position = candidate.position();

            double moveDistance =
                    position.subtract(origin)
                            .horizontalDistance();

            /*
             * 自己投射ジャンプで直接到達可能か。
             *
             * まず既存の予測機能を利用する。
             */
            boolean jumpPossible = false;

            if (allowJump

                    && moveDistance >= 1.5D

                    && moveDistance <= 8.0D

                    && jumpChecks < MAX_JUMP_CHECKS) {

                jumpChecks++;

                jumpPossible =

                        StudentJumpPlanner.plan(

                                mob,

                                position

                        ) != null;
            }

            /*
             * 通常移動で到達可能か。
             */
            Path path = null;

            if (pathChecks < MAX_PATH_CHECKS) {

                pathChecks++;

                path = mob.getNavigation().createPath(

                        BlockPos.containing(position),

                        0
                );
            }

            boolean normalPathPossible =
                    isSafePath(

                            mob,

                            path,

                            positionAllowed
                    );

            /*
             * 通常移動可能なら通常移動を優先。
             *
             * ショートカットの時間比較は後で追加。
             */
            if (normalPathPossible) {

                StudentWaypointType type =

                        position.distanceTo(finalDestination)

                                < origin.distanceTo(finalDestination)

                                ? StudentWaypointType.HORIZONTAL

                                : StudentWaypointType.DETOUR;

                /*
                 * 完成した経路がない状態での局所探索では、
                 * 最近到達した地点を繰り返し選ばない。
                 */
                if (waypointMemory.wasRecentlyReached(

                        candidate.position()

                )) {

                    continue;
                }


                return List.of(

                        StudentWaypoint.of(

                                position,

                                type,

                                "visible_footing"
                        )
                );
            }

            /*
             * 通常経路がなくても、
             * ジャンプで届く足場なら採用できる。
             */
            if (jumpPossible) {

                StudentTerrainDecision decision =
                        StudentTerrainDecision.jump(

                                position,

                                "waypoint_jump"
                        );

                return List.of(

                        StudentWaypoint.fromStep(

                                StudentRouteStep.terrain(decision),

                                StudentWaypointType.JUMP_LANDING
                        )
                );
            }

            if (pathChecks >= MAX_PATH_CHECKS

                    && jumpChecks >= MAX_JUMP_CHECKS) {

                break;
            }
        }

        /*
         * ========================================
         * 4. 既存の経路探索へ戻す。
         * ========================================
         *
         * 飛び降り、階段、通常の部分経路などは
         * 既存RoutePlannerも利用する。
         */
        return List.of(

                StudentWaypoint.finalDestination(

                        finalDestination,

                        arrivalDistance
                )
        );
    }

    private List<Candidate> collectCandidates(

            PathfinderMob mob,

            Vec3 destination,

            Predicate<Vec3> positionAllowed,

            StudentMovementMemory movementMemory,

            StudentWaypointMemory waypointMemory,

            long now

    ) {

        Level level = mob.level();

        Vec3 origin = mob.position();

        BlockPos feet =
                StudentTerrainUtil.feetPos(origin);

        Set<BlockPos> checked = new HashSet<>();

        List<Candidate> candidates =
                new ArrayList<>();

        double oldHorizontalDistance =
                destination.subtract(origin)
                        .horizontalDistance();

        double oldHeightDifference =
                Math.abs(destination.y - origin.y);

        for (int[] direction : DIRECTIONS) {

            /*
             * 近い地点から徐々に探索範囲を広げる。
             */
            for (int distance = 1;

                 distance <= HORIZONTAL_DISTANCE;

                 distance++) {

                int dx = direction[0] * distance;

                int dz = direction[1] * distance;

                if (dx * dx + dz * dz

                        > HORIZONTAL_DISTANCE
                        * HORIZONTAL_DISTANCE) {

                    break;
                }

                for (int dy : HEIGHT_OFFSETS) {

                    BlockPos candidatePos =
                            feet.offset(

                                    dx,

                                    dy,

                                    dz
                            );

                    if (!checked.add(candidatePos)) {

                        continue;
                    }

                    if (!isSafeFooting(

                            mob,

                            candidatePos

                    )) {

                        continue;
                    }

                    Vec3 position =
                            StudentTerrainUtil.centerOf(
                                    candidatePos
                            );

                    if (position.distanceTo(origin) < 1.2D

                            || position.distanceTo(origin)
                            > VISION_DISTANCE) {

                        continue;
                    }

                    if (!positionAllowed.test(position)) {

                        continue;
                    }

                    if (movementMemory.isFailedPosition(

                            position,

                            now

                    )

                            || waypointMemory.isFailed(

                            position,

                            now

                    )) {

                        continue;
                    }

                    /*
                     * 見えている足場を候補とする。
                     */
                    if (!isVisibleFooting(

                            mob,

                            position

                    )) {

                        continue;
                    }

                    double newHorizontalDistance =
                            destination.subtract(position)
                                    .horizontalDistance();

                    double horizontalProgress =

                            oldHorizontalDistance

                                    - newHorizontalDistance;

                    double newHeightDifference =
                            Math.abs(

                                    destination.y
                                            - position.y
                            );

                    double verticalProgress =

                            oldHeightDifference

                                    - newHeightDifference;

                    double movementDistance =
                            origin.distanceTo(position);

                    double verticalMovement =
                            Math.abs(position.y - origin.y);

                    /*
                     * 最終目的地へ近づくことを評価。
                     *
                     * ただし遠ざかる候補も除外しない。
                     */
                    double score =

                            horizontalProgress * 4.0D

                                    + verticalProgress * 5.0D

                                    - movementDistance * 0.35D

                                    - verticalMovement * 1.5D

                                    - waypointMemory.getPenalty(

                                    position,

                                    now
                            )

                                    - movementMemory.getPositionPenalty(

                                    position,

                                    now
                            );

                    /*
                     * 同じ高さ帯の移動では、
                     * 不必要に上下しないようにする。
                     */
                    if (oldHeightDifference
                            < VERTICAL_TRANSITION_HEIGHT) {

                        score -= verticalMovement * 2.0D;
                    }

                    /*
                     * まだ訪れていない地点には
                     * 探索価値を与える。
                     */
                    if (!waypointMemory.isVisited(

                            position,

                            now

                    )) {

                        score += 4.0D;
                    }

                    /*
                     * 足場が広い場合は少し加点。
                     * 狭い足場も候補から除外しない。
                     */
                    score += countNeighborFootings(

                            level,

                            candidatePos

                    ) * 0.6D;

                    candidates.add(

                            new Candidate(

                                    position,

                                    score
                            )
                    );
                }
            }
        }

        candidates.sort(

                Comparator.comparingDouble(

                        Candidate::score

                ).reversed()
        );

        return candidates;
    }

    private boolean isSafeFooting(

            PathfinderMob mob,

            BlockPos feet

    ) {

        Level level = mob.level();

        if (!level.hasChunkAt(feet)) {

            return false;
        }

        if (!StudentTerrainUtil.isStandable(

                level,

                feet

        )) {

            return false;
        }

        if (isDangerous(level, feet)

                || isDangerous(level, feet.above())

                || isDangerous(level, feet.below())) {

            return false;
        }

        Vec3 position =
                StudentTerrainUtil.centerOf(feet);

        /*
         * 生徒の身体が実際に収まるか確認。
         */
        return level.noCollision(

                mob,

                mob.getBoundingBox().move(

                        position.subtract(
                                mob.position()
                        )
                )
        );
    }

    private boolean isVisibleFooting(

            PathfinderMob mob,

            Vec3 position

    ) {

        Vec3 start =
                mob.getEyePosition();

        /*
         * 足場の少し上を確認する。
         */
        Vec3 end =
                position.add(

                        0.0D,

                        0.5D,

                        0.0D
                );

        return mob.level().clip(

                new ClipContext(

                        start,

                        end,

                        ClipContext.Block.COLLIDER,

                        ClipContext.Fluid.NONE,

                        mob
                )

        ).getType() == HitResult.Type.MISS;
    }

    private boolean isDangerous(

            Level level,

            BlockPos position

    ) {

        var state = level.getBlockState(position);

        return !level.getFluidState(position).isEmpty()

                || state.is(Blocks.FIRE)

                || state.is(Blocks.SOUL_FIRE)

                || state.is(Blocks.CACTUS)

                || state.is(Blocks.MAGMA_BLOCK)

                || state.is(Blocks.CAMPFIRE)

                || state.is(Blocks.SOUL_CAMPFIRE)

                || state.is(Blocks.POWDER_SNOW)

                || state.is(Blocks.SWEET_BERRY_BUSH)

                || state.is(Blocks.COBWEB);
    }

    private int countNeighborFootings(

            Level level,

            BlockPos feet

    ) {

        int count = 0;

        for (int[] direction : DIRECTIONS) {

            BlockPos neighbor =
                    feet.offset(

                            direction[0],

                            0,

                            direction[1]
                    );

            if (level.hasChunkAt(neighbor)

                    && StudentTerrainUtil.isStandable(

                    level,

                    neighbor

            )) {

                count++;
            }
        }

        return count;
    }

    /*
     * 通常経路の安全確認。
     */
    private boolean isSafePath(

            PathfinderMob mob,

            Path path,

            Predicate<Vec3> positionAllowed

    ) {

        if (path == null

                || !path.canReach()

                || path.getNodeCount() == 0) {

            return false;
        }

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

                    || !positionAllowed.test(position)

                    || isDangerous(mob.level(), feet)

                    || isDangerous(mob.level(), feet.below())) {

                return false;
            }

            if (i > 0) {

                Node previous =
                        path.getNode(i - 1);

                if (previous.y - node.y > 1) {

                    return false;
                }
            }
        }

        return true;
    }

    private List<StudentWaypoint> findRememberedRoute(

            PathfinderMob mob,

            Vec3 destination,

            double arrivalDistance,

            boolean allowJump,

            boolean allowClimb,

            boolean allowDrop,

            Predicate<Vec3> positionAllowed,

            StudentMovementMemory movementMemory,

            StudentWaypointMemory waypointMemory

    ) {



        BlockPos originFloor =
                BlockPos.containing(

                        mob.getX(),

                        mob.getY() - 0.05D,

                        mob.getZ()
                );

        BlockPos destinationFloor =
                BlockPos.containing(

                        destination.x,

                        destination.y - 0.05D,

                        destination.z
                );

        if (!(mob instanceof AbstractStudentEntity student)

                || !mob.onGround()) {

            System.out.println(

                    "[REVERSE-ROUTE] OUT_OF_RANGE"

                            + " Origin=" + originFloor

                            + " Destination=" + destinationFloor

                            + " Radius=" + REVERSE_SEARCH_RADIUS

                            + " VerticalRange=" + REVERSE_VERTICAL_RANGE
            );

            return List.of();
        }

        /*
         * 現在の探索範囲外なら従来方式へ戻す。
         */
        if (Math.abs(

                originFloor.getX()
                        - destinationFloor.getX()

        ) > REVERSE_SEARCH_RADIUS

                || Math.abs(

                originFloor.getZ()
                        - destinationFloor.getZ()

        ) > REVERSE_SEARCH_RADIUS

                || Math.abs(

                originFloor.getY()
                        - destinationFloor.getY()

        ) > REVERSE_VERTICAL_RANGE) {

            return List.of();
        }

        long started = System.nanoTime();

        long now = mob.level().getGameTime();

        StudentVisionSensor sensor =
                StudentVisionSensor.of(student);

        if (!sensor.isEnabled()) {

            return List.of();
        }

        var spatialMemory =
                sensor.getMemory().getChunkMap();

        /*
         * 複数のYレイヤーを構築する。
         */
        StudentMovementLayerMap map =
                layerBuilder.build(

                        spatialMemory,

                        sensor.getTerrainIndex(),

                        originFloor,

                        REVERSE_SEARCH_RADIUS,

                        REVERSE_VERTICAL_RANGE,

                        REVERSE_VERTICAL_RANGE
                );

        StudentMovementLayer originLayer =
                map.getAbsoluteLayer(
                        originFloor.getY()
                );

        if (originLayer == null) {

            return List.of();
        }

        /*
         * 現在の足元の認識不足を補う。
         */
        layerBuilder.updateNearFooting(

                mob,

                originLayer,

                originFloor,

                2
        );

        if (!map.isWalkable(originFloor)

                || !map.isWalkable(destinationFloor)) {

            System.out.println(

                    "[REVERSE-ROUTE] UNKNOWN_FOOTING"

                            + " Origin=" + originFloor

                            + " OriginCell="
                            + map.getCell(originFloor)

                            + " Destination=" + destinationFloor

                            + " DestinationCell="
                            + map.getCell(destinationFloor)
            );

            return List.of();
        }

        /*
         * フルブロック上の目的地を対象とする。
         */
        if (Math.abs(

                destination.y
                        - reverseStandingPosition(
                        destinationFloor
                ).y

        ) > 0.15D) {

            return List.of();
        }

        StudentJumpProfile profile =
                StudentJumpProfile.capture(mob);

        /*
         * 過去の失敗地点は避ける。
         *
         * ただし現在地は探索の始点なので除外しない。
         */
        Predicate<Vec3> routeAllowed = position -> {

            if (!positionAllowed.test(position)) {

                return false;
            }

            if (position.distanceToSqr(

                    reverseStandingPosition(originFloor)

            ) < 0.01D) {

                return true;
            }

            return !waypointMemory.isFailed(position, now)

                    && !movementMemory.isFailedPosition(
                    position, now
            );
        };

        List<StudentLayerPathFinder.RouteEdge> climbEdges =

                allowClimb

                        ? collectClimbEdges(

                        mob,

                        map,

                        sensor.getMemory(),

                        sensor.getTerrainIndex(),

                        routeAllowed
                )

                        : List.of();


        System.out.println(

                "[TERRAIN-FILTER]"

                        + " Climbing="

                        + map.countFilter(
                        StudentBlockFlags.Filter.CLIMBING
                )

                        + " SwimmableFluid="

                        + map.countFilter(
                        StudentBlockFlags.Filter.SWIMMABLE_FLUID
                )

                        + " DangerousFluid="

                        + map.countFilter(
                        StudentBlockFlags.Filter.DANGEROUS_FLUID
                )

                        + " DangerousBlock="

                        + map.countFilter(
                        StudentBlockFlags.Filter.DANGEROUS_BLOCK
                )

                        + " Terrain="

                        + map.countFilter(
                        StudentBlockFlags.Filter.TERRAIN
                )

                        + " Walkable="

                        + map.totalWalkableCount()
        );

        Set<StudentLayerPathFinder.RouteEdge> bannedEdges =
                new HashSet<>();

        /*
         * 物理検証済みジャンプを再利用する。
         *
         * 今回は1回の経路探索内だけ保持する。
         */
        Set<StudentLayerPathFinder.RouteEdge> verifiedJumps =
                new HashSet<>();

        int totalExpanded = 0;

        for (int attempt = 0;

             attempt < REVERSE_MAX_ATTEMPTS;

             attempt++) {

            StudentLayerPathFinder.MultiLayerResult result =
                    layerPathFinder.findMultiLayerReversePath(

                            map,

                            originFloor,

                            destinationFloor,

                            profile,

                            allowJump,

                            allowDrop,

                            routeAllowed,

                            climbEdges,

                            bannedEdges
                    );

            totalExpanded += result.expandedNodes();

            if (!result.reached()) {

                break;
            }

            StudentLayerPathFinder.RouteEdge invalidEdge = null;

            /*
             * 逆算された経路を実際の進行方向で確認する。
             */
            for (var edge : result.edges()) {

                Vec3 from =
                        reverseStandingPosition(edge.from());

                Vec3 to =
                        reverseStandingPosition(edge.to());

                if (!isSafeFooting(

                        mob,

                        edge.from().above()

                ) || !isSafeFooting(

                        mob,

                        edge.to().above()

                        /*
                         * 過去に実行して失敗した区間は、
                         * 再び同じ方法で通行しない。
                         */

                ))
                if (waypointMemory.isFailedSegment(

                        from,

                        to,

                        edge.type().name(),

                        now

                )) {

                    invalidEdge = edge;

                    break;
                }

                if (edge.type()

                        != StudentLayerPathFinder.MoveType.JUMP) {

                    continue;
                }

                if (verifiedJumps.contains(edge)) {

                    continue;
                }

                StudentJumpTrajectory trajectory =
                        StudentJumpPlanner.plan(

                                mob,

                                from,

                                to
                        );

                if (trajectory == null) {

                    invalidEdge = edge;

                    break;
                }

                /*
                 * 移動可能範囲を飛び越えてしまわないか。
                 */
                boolean allowed = true;

                for (Vec3 point : trajectory.points()) {

                    if (!positionAllowed.test(point)) {

                        allowed = false;

                        break;
                    }
                }

                if (!allowed) {

                    invalidEdge = edge;

                    break;
                }

                verifiedJumps.add(edge);

                System.out.println(

                        "[REVERSE-ROUTE] JUMP_VERIFIED"

                                + " From=" + from

                                + " To=" + to

                                + " FlightTicks="
                                + trajectory.flightTicks()
                );
            }

            /*
             * 通れない区間を除外して再探索する。
             */
            if (invalidEdge != null) {

                bannedEdges.add(invalidEdge);

                System.out.println(

                        "[REVERSE-ROUTE] EDGE_REJECTED"

                                + " Type=" + invalidEdge.type()

                                + " From=" + invalidEdge.from()

                                + " To=" + invalidEdge.to()

                                + " Attempt=" + (attempt + 1)
                );

                continue;
            }

            List<StudentWaypoint> points =
                    convertReverseRoute(

                            result.edges(),

                            destination,

                            arrivalDistance
                    );

            System.out.println(

                    "[REVERSE-ROUTE] MULTI_LAYER_FOUND"

                            + " Origin=" + originFloor

                            + " Destination=" + destinationFloor

                            + " Layers=" + map.layerCount()

                            + " ClimbEdges=" + climbEdges.size()

                            + " RouteEdges=" + result.edges().size()

                            + " VerifiedJumps=" + verifiedJumps.size()

                            + " Waypoints=" + points.size()

                            + " Expanded=" + totalExpanded

                            + " SearchMs="

                            + (System.nanoTime() - started)
                            / 1_000_000.0D
            );

            return points;
        }

        System.out.println(

                "[REVERSE-ROUTE] NO_COMPLETE_ROUTE"

                        + " Origin=" + originFloor

                        + " Destination=" + destinationFloor

                        + " ClimbEdges=" + climbEdges.size()

                        + " Rejected=" + bannedEdges.size()

                        + " Expanded=" + totalExpanded

                        + " SearchMs="

                        + (System.nanoTime() - started)
                        / 1_000_000.0D
        );

        return List.of();
    }

    private List<StudentWaypoint> convertReverseRoute(

            List<StudentLayerPathFinder.RouteEdge> edges,

            Vec3 destination,

            double arrivalDistance

    ) {

        List<StudentWaypoint> points =
                new ArrayList<>();

        int walkingCells = 0;

        for (int i = 0; i < edges.size(); i++) {

            var edge = edges.get(i);

            Vec3 from =
                    reverseStandingPosition(edge.from());

            Vec3 to =
                    reverseStandingPosition(edge.to());

            switch (edge.type()) {

                case WALK -> {

                    walkingCells++;

                    boolean last =
                            i == edges.size() - 1;

                    boolean corner = false;

                    boolean beforeSpecial = false;

                    if (!last) {

                        var next = edges.get(i + 1);

                        beforeSpecial =

                                next.type()

                                        != StudentLayerPathFinder.MoveType.WALK;

                        int oldDx =

                                edge.to().getX()
                                        - edge.from().getX();

                        int oldDz =

                                edge.to().getZ()
                                        - edge.from().getZ();

                        int newDx =

                                next.to().getX()
                                        - next.from().getX();

                        int newDz =

                                next.to().getZ()
                                        - next.from().getZ();

                        corner =

                                oldDx != newDx

                                        || oldDz != newDz;
                    }

                    /*
                     * 特殊移動直前の足場と曲がり角は
                     * 必ず中継地点にする。
                     */
                    if (last

                            || corner

                            || beforeSpecial

                            || walkingCells >= 6) {

                        points.add(

                                StudentWaypoint.of(

                                        to,

                                        StudentWaypointType.HORIZONTAL,

                                        "reverse_walk"
                                )
                        );

                        walkingCells = 0;
                    }
                }

                case JUMP -> {

                    walkingCells = 0;

                    /*
                     * 踏切地点。
                     *
                     * 実際のジャンプは到着後に
                     * 現在位置から再計算される。
                     */
                    points.add(

                            new StudentWaypoint(

                                    from,

                                    StudentWaypointType.JUMP_ENTRY,

                                    0.25D,

                                    null,

                                    "reverse_jump_entry"
                            )
                    );

                    StudentTerrainDecision decision =
                            StudentTerrainDecision.jump(

                                    to,

                                    "reverse_jump"
                            );

                    points.add(

                            StudentWaypoint.fromStep(

                                    StudentRouteStep.terrain(decision),

                                    StudentWaypointType.JUMP_LANDING
                            )
                    );
                }

                case CLIMB -> {

                    walkingCells = 0;

                    /*
                     * はしご付近の安全な足場。
                     */
                    points.add(

                            StudentWaypoint.of(

                                    from,

                                    StudentWaypointType.HORIZONTAL,

                                    "reverse_climb_approach"
                            )
                    );

                    /*
                     * はしごの根元。
                     *
                     * 実際の接近Pathは到着してから生成する。
                     */
                    points.add(

                            StudentWaypoint.of(

                                    edge.climbBase(),

                                    StudentWaypointType.CLIMB_ENTRY,

                                    "climb_approach"
                            )
                    );

                    StudentTerrainDecision decision =
                            StudentTerrainDecision.climb(

                                    edge.climbBase(),

                                    to,

                                    "reverse_climb"
                            );

                    points.add(

                            StudentWaypoint.fromStep(

                                    StudentRouteStep.terrain(decision),

                                    StudentWaypointType.CLIMB_EXIT
                            )
                    );
                }
            }
        }

        /*
         * 最終到着判定は要求された座標に対して行う。
         */
        points.add(

                StudentWaypoint.finalDestination(

                        destination,

                        arrivalDistance
                )
        );

        return List.copyOf(points);
    }

    private Vec3 reverseStandingPosition(BlockPos floor) {

        return new Vec3(

                floor.getX() + 0.5D,

                floor.getY() + 1.0D,

                floor.getZ() + 0.5D
        );
    }


    /*
     * 記憶されたはしごから、
     * 地続きの足場同士を接続する。
     */
    private List<StudentLayerPathFinder.RouteEdge> collectClimbEdges(

            PathfinderMob mob,

            StudentMovementLayerMap map,

            StudentSpatialMemory memory,

            StudentTerrainIndex terrain,

            Predicate<Vec3> positionAllowed

    ) {

        List<StudentLayerPathFinder.RouteEdge> edges =
                new ArrayList<>();

        var level = mob.level();

        /*
         * 空間記憶に登録された接続構造を利用する。
         */
        for (var structure : memory.getConnectedStructures()) {

            if (structure.type()

                    != StudentSpatialMemory.StructureType.LADDER) {

                continue;
            }

            if (!structure.complete()) {

                continue;
            }

            BlockPos base =
                    structure.start();

            BlockPos top =
                    structure.end();

            int height =
                    structure.size();

            /*
             * 現在の登攀Actionが扱える範囲。
             */
            if (height > MAX_REVERSE_CLIMB_HEIGHT) {

                continue;
            }

            /*
             * 記憶したはしごが現在も存在するか確認。
             */
            boolean valid = true;

            for (BlockPos block : structure.blocks()) {

                if (!level.hasChunkAt(block)

                        || !StudentTerrainUtil.isClimbable(

                        level,

                        block

                )) {

                    valid = false;

                    break;
                }

                if (!positionAllowed.test(

                        StudentTerrainUtil.centerOf(block)

                )) {

                    valid = false;

                    break;
                }
            }

            if (!valid) {

                continue;
            }

            if (!StudentTerrainUtil.isStandable(level, base)) {

                continue;
            }

            Vec3 basePosition =
                    StudentTerrainUtil.centerOf(base);

            BlockPos baseFloor =
                    base.below();

            /*
             * 登攀フィルターを利用して、
             * 通常の足場分析を優先的に再評価する。
             */
            refreshClimbEndpointCells(

                    map,

                    memory,

                    terrain,

                    baseFloor
            );

            refreshClimbEndpointCells(

                    map,

                    memory,

                    terrain,

                    top
            );

            if (!positionAllowed.test(basePosition)) {

                continue;
            }

            /*
             * はしごに接近できる足場。
             */
            List<BlockPos> entrances =
                    new ArrayList<>();

            if (map.isWalkable(baseFloor)) {

                entrances.add(baseFloor);
            }

            for (int[] direction : CARDINAL_DIRECTIONS) {

                BlockPos entrance = baseFloor.offset(

                        direction[0],

                        0,

                        direction[1]
                );

                if (!map.isWalkable(entrance)) {

                    continue;
                }

                if (!isSafeFooting(

                        mob,

                        entrance.above()

                )) {

                    continue;
                }

                if (!positionAllowed.test(

                        reverseStandingPosition(entrance)

                )) {

                    continue;
                }

                entrances.add(entrance);
            }

            /*
             * はしごの上端から退出できる足場。
             */
            /*
             * 登攀パターンから安全な退出地点を取得。
             */
            var exits =
                    StudentClimbablePattern.findClimbExits(

                            mob,

                            base,

                            MAX_REVERSE_CLIMB_HEIGHT,

                            positionAllowed
                    );

            int createdEdges = 0;

            for (BlockPos entrance : entrances) {

                for (var exit : exits) {

                    /*
                     * 立ち位置から支持面の座標に変換。
                     */
                    BlockPos exitFloor =
                            StudentTerrainUtil.feetPos(

                                    exit.position()

                            ).below();

                    refreshClimbEndpointCells(

                            map,

                            memory,

                            terrain,

                            exitFloor
                    );

                    if (!map.isWalkable(exitFloor)) {

                        continue;
                    }

                    if (exitFloor.getY() <= entrance.getY()) {

                        continue;
                    }

                    double cost =

                            exit.height() * 2.0D

                                    + 3.0D;

                    /*
                     * 退出後の足場に余裕があれば、
                     * 移動コストを少し下げる。
                     */
                    cost -=

                            exit.stableNeighbors() * 0.25D;

                    edges.add(

                            new StudentLayerPathFinder.RouteEdge(

                                    entrance,

                                    exitFloor,

                                    StudentLayerPathFinder.MoveType.CLIMB,

                                    basePosition,

                                    Math.max(1.0D, cost)
                            )
                    );

                    createdEdges++;
                }
            }

            System.out.println(

                    "[REVERSE-CLIMB] STRUCTURE"

                            + " Base=" + base

                            + " Top=" + top

                            + " Height=" + height

                            + " Entrances=" + entrances.size()

                            + " ExitCandidates=" + exits.size()

                            + " Edges=" + createdEdges
            );
        }

        return List.copyOf(edges);
    }

    @org.jetbrains.annotations.Nullable
    public StudentRouteStep createClimbApproachStep(

            PathfinderMob mob,

            Vec3 base,

            Predicate<Vec3> positionAllowed

    ) {

        Path path =
                mob.getNavigation().createPath(

                        BlockPos.containing(base),

                        0
                );

        if (!isSafePath(

                mob,

                path,

                positionAllowed

        )) {

            return null;
        }

        return StudentRouteStep.navigate(

                base,

                path,

                "climb_approach"
        );
    }

    private void refreshClimbEndpointCells(

            StudentMovementLayerMap map,

            StudentSpatialMemory memory,

            StudentTerrainIndex terrain,

            BlockPos centerFloor

    ) {

        layerBuilder.refreshFilteredCell(

                memory.getChunkMap(),

                terrain,

                map,

                centerFloor
        );

        for (int[] direction : CARDINAL_DIRECTIONS) {

            BlockPos floor = centerFloor.offset(

                    direction[0],

                    0,

                    direction[1]
            );

            layerBuilder.refreshFilteredCell(

                    memory.getChunkMap(),

                    terrain,

                    map,

                    floor
            );
        }
    }

    /*
     * マーキングへの通常歩行経路が
     * 安全に成立するか確認する。
     */
    public boolean canReachFollowMarker(

            PathfinderMob mob,

            Vec3 destination,

            Predicate<Vec3> positionAllowed

    ) {

        if (!mob.onGround()) {

            return false;
        }

        if (!positionAllowed.test(destination)) {

            return false;
        }

        /*
         * 今回は局所的な歩行経路だけを対象とする。
         */
        if (mob.position().distanceToSqr(destination)

                > 16.0D * 16.0D) {

            return false;
        }

        BlockPos target =
                BlockPos.containing(destination);

        if (!mob.level().hasChunkAt(target)) {

            return false;
        }

        if (!isSafeFooting(mob, target)) {

            return false;
        }

        Path path = mob.getNavigation().createPath(

                target,

                0
        );

        if (path == null || !path.canReach()) {

            return false;
        }

        return isSafePath(

                mob,

                path,

                positionAllowed
        );
    }

    /*
     * 以前通った地点へ戻れるか確認する。
     *
     * 以前通ったという理由だけで、
     * 逆方向にも通れるとは判断しない。
     */
    public boolean canBacktrackTo(

            PathfinderMob mob,

            Vec3 destination,

            Predicate<Vec3> positionAllowed

    ) {

        if (!mob.onGround()) {

            return false;
        }

        /*
         * 今回は同一高度の歩行帰還を優先。
         *
         * 逆方向のジャンプや登攀による帰還は
         * 後から拡張する。
         */
        if (Math.abs(

                mob.getY() - destination.y

        ) > 0.15D) {

            return false;
        }

        if (mob.position().distanceToSqr(destination)

                < 0.75D * 0.75D) {

            return false;
        }

        return canReachFollowMarker(

                mob,

                destination,

                positionAllowed
        );
    }
}