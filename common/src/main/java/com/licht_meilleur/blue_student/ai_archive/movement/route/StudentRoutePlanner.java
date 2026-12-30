package com.licht_meilleur.blue_student.ai_archive.movement.route;

import com.licht_meilleur.blue_student.ai_archive.debug.StudentAiDebug;
import com.licht_meilleur.blue_student.ai_archive.movement.StudentMovementMemory;
import com.licht_meilleur.blue_student.ai_archive.movement.terrain.*;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;

public final class StudentRoutePlanner {

    /*
     * 特殊移動を探索する方向。
     *
     * 正面を優先し、左右も調べる。
     */
    private static final double[] SEARCH_ANGLES = {

            0.0D,

            -45.0D,

            45.0D,

            -90.0D,

            90.0D
    };

    private static final double MIN_PROGRESS = 0.35D;

    private static final double MIN_PARTIAL_DISTANCE = 0.8D;

    private final StudentTerrainSensor terrainSensor =
            new StudentTerrainSensor();

    private final StudentClimbRouteFinder climbRouteFinder =
            new StudentClimbRouteFinder();

    @Nullable
    private StudentMovementMemory movementMemory;

    private boolean allowJump = true;

    private boolean allowClimb = true;

    private boolean allowDrop = true;

    /*
     * 通常Navigationで許容する
     * 1区間あたりの最大落差。
     *
     * これを超える場合は特殊地形移動に任せる。
     */
    private static final int MAX_NORMAL_DROP = 1;

    public StudentRouteStep plan(

            PathfinderMob mob,

            Vec3 destination

    ) {

        return plan(
                mob,
                destination,
                position -> true
        );
    }

    /*
     * positionAllowed:
     *
     * 移動可能範囲を外部から指定する。
     * 将来、戦闘範囲制限にも使用する。
     */
    public StudentRouteStep plan(

            PathfinderMob mob,

            Vec3 destination,

            Predicate<Vec3> positionAllowed

    ) {

        if (!mob.onGround()) {

            return StudentRouteStep.blocked(

                    mob.position(),

                    "not_on_ground"
            );
        }

        BlockPos target =
                BlockPos.containing(destination);

        if (!mob.level().hasChunkAt(target)) {

            return StudentRouteStep.blocked(

                    mob.position(),

                    "destination_not_loaded"
            );
        }

        /*
         * 1. 通常経路の探索。
         */
        Path path =
                mob.getNavigation().createPath(
                        target,
                        0
                );

        /*
         * 通常経路が溝の底へ続いていないか確認。
         */
        boolean unsafePathTruncated = false;

        if (path != null) {

            int originalCount =
                    path.getNodeCount();

            int safeCount =
                    getSafeNodeCount(path);

            if (safeCount < originalCount) {

                unsafePathTruncated = true;

                /*
                 * 安全な範囲まで経路を短縮する。
                 */
                path.truncateNodes(safeCount);

                StudentAiDebug.log(

                        StudentAiDebug.ROUTE,

                        "[ROUTE-SAFETY] TRUNCATED"

                                + " OriginalNodes="
                                + originalCount

                                + " SafeNodes="
                                + safeCount

                                + " Origin="
                                + mob.position()
                );
            }
        }

        if (path != null

                && path.canReach()

                && !unsafePathTruncated

                && isPathAllowed(
                path,
                positionAllowed
        )

                && !isFailedPosition(
                mob,
                destination
        )) {

            return StudentRouteStep.navigate(

                    destination,

                    path,

                    "normal_path"
            );
        }

        /*
         * 2. 正面の特殊移動。
         */
        Vec3 direction =
                horizontalDirection(
                        destination.subtract(
                                mob.position()
                        )
                );

        if (direction.lengthSqr() > 1.0E-6D) {

            StudentRouteStep directTerrain =
                    findTerrainStep(

                            mob,

                            destination,

                            direction,

                            positionAllowed,

                            false
                    );

            if (directTerrain != null) {

                return directTerrain;
            }
        }

        /*
         * 周囲360度の登攀経路を探索する。
         *
         * 通常経路で目的地まで到達できず、
         * 正面からの特殊移動もできない場合に使用。
         */
        if (allowClimb) {

            StudentRouteStep climbRoute =
                    climbRouteFinder.findRoute(

                            mob,

                            destination,

                            positionAllowed,

                            movementMemory
                    );

            if (climbRoute != null) {

                return climbRoute;
            }
        }

        /*
         * 3. 部分経路。
         *
         * 最終目的地まで到達できなくても、
         * 障害物の手前までは移動できる場合がある。
         */
        StudentRouteStep partial =
                createPartialStep(

                        mob,

                        destination,

                        path,

                        positionAllowed,

                        unsafePathTruncated
                );

        if (partial != null) {

            return partial;
        }

        /*
         * 4. 左右の特殊移動候補。
         */
        if (direction.lengthSqr() > 1.0E-6D) {

            StudentRouteStep alternative =
                    findTerrainStep(

                            mob,

                            destination,

                            direction,

                            positionAllowed,

                            true
                    );

            if (alternative != null) {

                return alternative;
            }
        }

        /*
         * 通常経路も、現在地からの特殊移動も
         * 成立しなかった場合。
         *
         * 仮想位置からの経路を検討する。
         */
        StudentRouteStep approach =
                findTerrainApproach(
                        mob,
                        destination,
                        positionAllowed
                );

        if (approach != null) {
            return approach;
        }

        /*
         * 通常移動・直接ジャンプ・別のジャンプ開始位置が
         * 成立しなかった場合。
         *
         * 下降と登攀を組み合わせて経路を作る。
         */
        StudentRouteStep dropClimbRoute =
                findDropClimbRoute(
                        mob,
                        destination,
                        positionAllowed
                );

        if (dropClimbRoute != null) {
            return dropClimbRoute;
        }

        /*
         * 5. 移動不可能。
         */
        return StudentRouteStep.blocked(

                mob.position(),

                "no_reachable_route"
        );
    }

    /*
     * 現在位置から利用可能な特殊移動を探す。
     */
    @Nullable
    private StudentRouteStep findTerrainStep(
            PathfinderMob mob,
            Vec3 destination,
            Vec3 direction,
            Predicate<Vec3> positionAllowed,
            boolean searchSides
    ) {

        StudentTerrainDecision best = null;

        double bestScore =
                Double.NEGATIVE_INFINITY;

        long now =
                mob.level().getGameTime();

        double currentDistance =
                mob.position().distanceTo(destination);

        for (double angle : SEARCH_ANGLES) {

            if (!searchSides && angle != 0.0D) {
                continue;
            }

            if (searchSides && angle == 0.0D) {
                continue;
            }

            Vec3 searchDirection =
                    rotateHorizontal(
                            direction,
                            angle
                    );

            /*
             * 一つの解法ではなく、
             * 成立した全パターンを比較する。
             */
            var candidates =
                    terrainSensor.analyzeCandidates(
                            mob,
                            searchDirection
                    );

            for (StudentTerrainDecision decision
                    : candidates) {

                if (!isTerrainAllowed(
                        decision.action()
                )) {
                    continue;
                }

                /*
                 * 登攀開始位置が到達可能か。
                 */
                if (decision.action()
                        == StudentTerrainAction.CLIMB) {

                    if (decision.actionStart() == null
                            || !StudentClimbRouteFinder
                            .canStartClimbing(
                                    mob,
                                    decision.actionStart()
                            )) {

                        continue;
                    }
                }

                Vec3 landing =
                        decision.target();

                if (!positionAllowed.test(landing)) {
                    continue;
                }

                if (decision.actionStart() != null
                        && !positionAllowed.test(
                        decision.actionStart()
                )) {

                    continue;
                }

                if (isFailedPosition(
                        mob,
                        landing
                )) {
                    continue;
                }

                StudentRouteStep terrainStep =
                        StudentRouteStep.terrain(decision);

                /*
                 * 過去の成功・失敗記憶。
                 */
                StudentMovementMemory.TerrainMemory history =
                        movementMemory == null
                                ? null
                                : movementMemory.getTerrainMemory(
                                mob.position(),
                                landing,
                                terrainStep.action(),
                                now
                        );

                if (history != null
                        && !history.success()) {

                    continue;
                }

                double remaining =
                        landing.distanceTo(destination);

                double progress =
                        currentDistance - remaining;

                if (progress < MIN_PROGRESS) {
                    continue;
                }

                double moveDistance =
                        landing.distanceTo(
                                mob.position()
                        );

                /*
                 * 目的地への接近度を評価する。
                 */
                double score =
                        progress * 4.0D
                                - moveDistance * 0.3D
                                - Math.abs(angle) * 0.02D;

                /*
                 * 不必要な下降を抑制。
                 */
                if (decision.action()
                        == StudentTerrainAction.DROP) {

                    score -= 1.0D;
                }

                if (movementMemory != null) {

                    score -= movementMemory
                            .getPositionPenalty(
                                    landing,
                                    now
                            );
                }

                /*
                 * 過去に成功した方法を優先。
                 * ただし安全確認は省略しない。
                 */
                if (history != null
                        && history.success()) {

                    score += 4.0D;
                }

                if (score > bestScore) {

                    bestScore = score;

                    best = decision;
                }
            }
        }

        if (best == null) {
            return null;
        }

        StudentAiDebug.log(
                StudentAiDebug.ROUTE,
                "[TERRAIN-PATTERN] SELECTED"
                        + " Action=" + best.action()
                        + " Reason=" + best.reason()
                        + " Target=" + best.target()
                        + " Score=" + bestScore
        );

        return StudentRouteStep.terrain(best);
    }

    /*
     * 最終目的地へ到達できなかったNavigationから
     * 利用可能な部分経路を取り出す。
     */
    @Nullable
    private StudentRouteStep createPartialStep(

            PathfinderMob mob,

            Vec3 destination,

            @Nullable Path path,

            Predicate<Vec3> positionAllowed,

            boolean unsafePathTruncated

    ) {

        if (path == null

                || (!unsafePathTruncated && path.canReach())

                || path.getNodeCount() <= 1) {

            return null;
        }

        if (!isPathAllowed(
                path,
                positionAllowed
        )) {

            return null;
        }

        Node end = path.getEndNode();

        if (end == null) {

            return null;
        }

        Vec3 partialDestination =
                nodePosition(end);

        if (isFailedPosition(
                mob,
                partialDestination
        )) {

            return null;
        }

        double moveDistance =
                mob.position().distanceTo(
                        partialDestination
                );

        /*
         * 障害物の手前に接近するため、
         * 短い部分経路も許可する。
         */
        if (moveDistance < 0.25D) {

            return null;
        }

        double progress =

                mob.position().distanceTo(destination)

                        - partialDestination.distanceTo(
                        destination
                );

        if (progress < 0.20D) {

            return null;
        }

        return StudentRouteStep.navigate(

                partialDestination,

                path,

                unsafePathTruncated

                        ? "safe_partial_path"

                        : "partial_path"
        );
    }

    /*
     * 経路が指定された移動可能範囲に収まるか。
     */
    private boolean isPathAllowed(

            Path path,

            Predicate<Vec3> positionAllowed

    ) {

        for (int i = 0;
             i < path.getNodeCount();
             i++) {

            Node node = path.getNode(i);

            if (!positionAllowed.test(
                    nodePosition(node)
            )) {

                return false;
            }
        }

        return true;
    }

    private Vec3 nodePosition(Node node) {

        return new Vec3(

                node.x + 0.5D,

                node.y,

                node.z + 0.5D
        );
    }

    private Vec3 horizontalDirection(
            Vec3 direction
    ) {

        return new Vec3(

                direction.x,

                0.0D,

                direction.z

        ).normalize();
    }

    private Vec3 rotateHorizontal(

            Vec3 direction,

            double angle

    ) {

        double radians =
                Math.toRadians(angle);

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

    public void setMovementMemory(
            StudentMovementMemory movementMemory
    ) {

        this.movementMemory =
                movementMemory;
    }

    public void setTerrainPermissions(

            boolean allowJump,

            boolean allowClimb,

            boolean allowDrop

    ) {

        this.allowJump = allowJump;

        this.allowClimb = allowClimb;

        this.allowDrop = allowDrop;
    }

    private boolean isTerrainAllowed(
            StudentTerrainAction action
    ) {

        return switch (action) {

            case JUMP -> allowJump;

            case CLIMB -> allowClimb;

            case DROP -> allowDrop;

            default -> false;
        };
    }

    private boolean isFailedPosition(

            PathfinderMob mob,

            Vec3 position

    ) {

        return movementMemory != null

                && movementMemory.isFailedPosition(

                position,

                mob.level().getGameTime()
        );
    }

    /*
     * 通常移動として危険な落差が
     * 経路に含まれていないか確認する。
     *
     * 戻り値は安全なノード数。
     */
    private int getSafeNodeCount(Path path) {

        int count = path.getNodeCount();

        for (int i = 1; i < count; i++) {

            Node previous =
                    path.getNode(i - 1);

            Node next =
                    path.getNode(i);

            int drop =
                    previous.y - next.y;

            if (drop > MAX_NORMAL_DROP) {

                return i;
            }
        }

        return count;
    }

    /*
     * 現在地から特殊移動ができない場合、
     * 隣接する安全な足場から
     * ジャンプ可能か仮想的に確認する。
     */
    @Nullable
    private StudentRouteStep findTerrainApproach(
            PathfinderMob mob,
            Vec3 destination,
            Predicate<Vec3> positionAllowed
    ) {

        if (!allowJump || !mob.onGround()) {
            return null;
        }

        BlockPos origin =
                StudentTerrainUtil.feetPos(
                        mob.position()
                );

        long now =
                mob.level().getGameTime();

        StudentRouteStep best = null;

        double bestScore =
                Double.NEGATIVE_INFINITY;

        double currentDistance =
                mob.position().distanceTo(destination);

        /*
         * 生徒周辺8方向の足場。
         */
        for (int dx = -1; dx <= 1; dx++) {

            for (int dz = -1; dz <= 1; dz++) {

                if (dx == 0 && dz == 0) {
                    continue;
                }

                BlockPos startBlock =
                        origin.offset(dx, 0, dz);

                Vec3 virtualStart =
                        StudentTerrainUtil.centerOf(
                                startBlock
                        );

                if (!positionAllowed.test(virtualStart)
                        || isFailedPosition(
                        mob,
                        virtualStart
                )) {

                    continue;
                }

                /*
                 * 仮想開始地点は安全な足場に限定。
                 */
                if (!StudentTerrainUtil
                        .isStableStandingPosition(
                                mob,
                                virtualStart
                        )) {

                    continue;
                }

                /*
                 * 実際にそこまで歩いて行けるか。
                 */
                Path path =
                        mob.getNavigation().createPath(
                                startBlock,
                                0
                        );

                if (path == null
                        || !path.canReach()
                        || path.getNodeCount() < 2
                        || path.getNodeCount() > 4
                        || !isPathAllowed(
                        path,
                        positionAllowed
                )) {

                    continue;
                }

                Node end = path.getEndNode();

                if (end == null
                        || nodePosition(end)
                        .distanceToSqr(virtualStart) > 0.01D) {

                    continue;
                }

                /*
                 * 接近中に別の段差へ落ちないようにする。
                 */
                boolean safeApproach = true;

                for (int i = 0;
                     i < path.getNodeCount();
                     i++) {

                    Node node = path.getNode(i);

                    if (node.y != startBlock.getY()
                            || !StudentTerrainUtil
                            .isStableStandingPosition(
                                    mob,
                                    nodePosition(node)
                            )) {

                        safeApproach = false;
                        break;
                    }
                }

                if (!safeApproach) {
                    continue;
                }

                Vec3 direction =
                        horizontalDirection(
                                destination.subtract(
                                        virtualStart
                                )
                        );

                if (direction.lengthSqr() < 1.0E-6D) {
                    continue;
                }

                /*
                 * 仮想位置からジャンプを検証する。
                 */
                for (double angle : SEARCH_ANGLES) {

                    Vec3 virtualDirection =
                            rotateHorizontal(
                                    direction,
                                    angle
                            );

                    var candidates =
                            terrainSensor.analyzeCandidates(
                                    mob,
                                    virtualStart,
                                    virtualDirection
                            );

                    for (StudentTerrainDecision decision
                            : candidates) {

                        /*
                         * 今回は溝のジャンプに限定する。
                         */
                        if (decision.action()
                                != StudentTerrainAction.JUMP
                                || !decision.reason()
                                .startsWith("gap_jump_")) {

                            continue;
                        }

                        Vec3 landing =
                                decision.target();

                        if (!positionAllowed.test(landing)
                                || isFailedPosition(
                                mob,
                                landing
                        )) {

                            continue;
                        }

                        /*
                         * 接近とジャンプを合わせて、
                         * 目的地へ近づけるか。
                         */
                        double progress =
                                currentDistance
                                        - landing.distanceTo(
                                        destination
                                );

                        if (progress < MIN_PROGRESS
                                || virtualStart.distanceTo(
                                destination
                        ) - landing.distanceTo(
                                destination
                        ) < MIN_PROGRESS) {

                            continue;
                        }

                        double score =
                                progress * 4.0D
                                        - virtualStart.distanceTo(
                                        mob.position()
                                )
                                        - virtualStart.distanceTo(
                                        landing
                                ) * 0.3D;

                        if (movementMemory != null) {

                            score -= movementMemory
                                    .getPositionPenalty(
                                            virtualStart,
                                            now
                                    );
                        }

                        if (score > bestScore) {

                            bestScore = score;

                            /*
                             * 今回実行するのは接近だけ。
                             * 到着後に実際の位置から再計算する。
                             */
                            best =
                                    StudentRouteStep.navigate(
                                            virtualStart,
                                            path,
                                            "virtual_jump_approach"
                                    );
                        }
                    }
                }
            }
        }

        if (best != null) {

            StudentAiDebug.log(
                    StudentAiDebug.ROUTE,
                    "[VIRTUAL-APPROACH] SELECTED"
                            + " Origin=" + mob.position()
                            + " Approach=" + best.destination()
                            + " Destination=" + destination
                            + " Score=" + bestScore
            );
        }

        return best;
    }

    /*
     * 下降地点から同じ高さの足場を探索し、
     * 梯子を利用して別の階層へ移動できるか確認する。
     *
     * 実際の生徒は移動させない。
     */
    @Nullable
    private Vec3 findClimbExitAfterDrop(
            PathfinderMob mob,
            Vec3 landing,
            Vec3 destination,
            Predicate<Vec3> positionAllowed
    ) {

        final int SEARCH_RADIUS = 8;
        final int MAX_CLIMB_HEIGHT = 8;

        var level = mob.level();

        if (!StudentTerrainUtil.isStableStandingPosition(
                mob,
                landing
        )) {
            return null;
        }

        BlockPos origin =
                StudentTerrainUtil.feetPos(landing);

        ArrayDeque<BlockPos> queue =
                new ArrayDeque<>();

        Set<BlockPos> visited =
                new HashSet<>();

        queue.add(origin);
        visited.add(origin);

        Vec3 bestExit = null;

        double bestScore =
                Double.POSITIVE_INFINITY;

        while (!queue.isEmpty()) {

            BlockPos current =
                    queue.removeFirst();

            Vec3 currentPosition =
                    StudentTerrainUtil.centerOf(
                            current
                    );

            /*
             * 周囲の梯子と歩行可能な足場を調べる。
             */
            for (Direction direction
                    : Direction.Plane.HORIZONTAL) {

                BlockPos next =
                        current.relative(direction);

                int distance =
                        Math.abs(
                                next.getX() - origin.getX()
                        ) + Math.abs(
                                next.getZ() - origin.getZ()
                        );

                if (distance > SEARCH_RADIUS
                        || !level.hasChunkAt(next)) {

                    continue;
                }

                Vec3 nextPosition =
                        StudentTerrainUtil.centerOf(
                                next
                        );

                if (!positionAllowed.test(
                        nextPosition
                )) {
                    continue;
                }

                /*
                 * 現在の足場から隣へ移動できるか。
                 */
                if (!StudentTerrainUtil.hasClearBodyPath(
                        mob,
                        currentPosition,
                        nextPosition
                )) {
                    continue;
                }

                /*
                 * 梯子を発見。
                 */
                if (StudentTerrainUtil.isClimbable(
                        level,
                        next
                )) {

                    /*
                     * 梯子の根元まで安全に接近できるか。
                     */
                    if (!StudentTerrainUtil.hasStableSupport(
                            mob,
                            nextPosition
                    )) {
                        continue;
                    }

                    /*
                     * 既存の登攀パターンを再利用。
                     */
                    var exits =
                            StudentClimbablePattern
                                    .findClimbExits(
                                            mob,
                                            next,
                                            MAX_CLIMB_HEIGHT,
                                            positionAllowed
                                    );

                    for (var exit : exits) {

                        Vec3 exitPosition =
                                exit.position();

                        /*
                         * 上り直した結果、
                         * 元の位置へ戻るだけの経路は除外。
                         */
                        double progress =
                                mob.position().distanceTo(
                                        destination
                                ) - exitPosition.distanceTo(
                                        destination
                                );

                        if (progress < MIN_PROGRESS) {
                            continue;
                        }

                        double score =
                                exitPosition.distanceTo(
                                        destination
                                )
                                        + distance * 0.2D
                                        + exit.height() * 0.3D;

                        if (score < bestScore) {

                            bestScore = score;

                            bestExit = exitPosition;
                        }
                    }
                }

                /*
                 * 通常歩行で移動できる場合は
                 * 探索範囲を広げる。
                 */
                if (visited.contains(next)
                        || !StudentTerrainUtil
                        .isStableStandingPosition(
                                mob,
                                nextPosition
                        )) {

                    continue;
                }

                visited.add(next);

                queue.addLast(next);
            }
        }

        return bestExit;
    }

    /*
     * 直接ジャンプが成立しない場合、
     *
     * 下降 → 歩行 → 登攀
     *
     * という解法を検討する。
     */
    @Nullable
    private StudentRouteStep findDropClimbRoute(
            PathfinderMob mob,
            Vec3 destination,
            Predicate<Vec3> positionAllowed
    ) {

        if (!allowDrop
                || !allowClimb
                || !mob.onGround()) {

            return null;
        }

        BlockPos origin =
                StudentTerrainUtil.feetPos(
                        mob.position()
                );

        StudentRouteStep best = null;

        Vec3 bestExit = null;

        double bestScore =
                Double.NEGATIVE_INFINITY;

        long now =
                mob.level().getGameTime();

        /*
         * 現在地と周囲8方向を
         * 下降開始地点として検討する。
         */
        for (int dx = -1; dx <= 1; dx++) {

            for (int dz = -1; dz <= 1; dz++) {

                boolean currentStart =
                        dx == 0 && dz == 0;

                BlockPos startBlock =
                        origin.offset(dx, 0, dz);

                Vec3 start =
                        currentStart
                                ? mob.position()
                                : StudentTerrainUtil.centerOf(
                                startBlock
                        );

                if (!positionAllowed.test(start)) {
                    continue;
                }

                Path approachPath = null;

                /*
                 * 現在地以外から下降する場合は、
                 * そこまで安全に歩けることを確認。
                 */
                if (!currentStart) {

                    if (!StudentTerrainUtil
                            .isStableStandingPosition(
                                    mob,
                                    start
                            )
                            || isFailedPosition(
                            mob,
                            start
                    )) {

                        continue;
                    }

                    approachPath =
                            mob.getNavigation().createPath(
                                    startBlock,
                                    0
                            );

                    if (approachPath == null
                            || !approachPath.canReach()
                            || approachPath.getNodeCount() < 1
                            || approachPath.getNodeCount() > 4
                            || !isPathAllowed(
                            approachPath,
                            positionAllowed
                    )) {

                        continue;
                    }

                    Node end =
                            approachPath.getEndNode();

                    if (end == null
                            || nodePosition(end)
                            .distanceToSqr(start) > 0.01D) {

                        continue;
                    }

                    if (start.distanceTo(
                            mob.position()
                    ) <= 0.35D) {
                        continue;
                    }

                    boolean safeApproach = true;

                    for (int i = 0;
                         i < approachPath.getNodeCount();
                         i++) {

                        Node node =
                                approachPath.getNode(i);

                        if (node.y != startBlock.getY()
                                || !StudentTerrainUtil
                                .isStableStandingPosition(
                                        mob,
                                        nodePosition(node)
                                )) {

                            safeApproach = false;
                            break;
                        }
                    }

                    if (!safeApproach) {
                        continue;
                    }

                    /*
                     * 1ノードだけの経路は、
                     * 足元の支持を維持しながら
                     * 足場の中心へ接近できる場合に限定。
                     */
                    if (approachPath.getNodeCount() == 1) {

                        if (!StudentTerrainUtil
                                .hasClearBodyPath(
                                        mob,
                                        mob.position(),
                                        start
                                )) {

                            continue;
                        }

                        boolean supported = true;

                        Vec3 offset =
                                start.subtract(
                                        mob.position()
                                );

                        for (int i = 1; i <= 10; i++) {

                            Vec3 sample =
                                    mob.position().add(
                                            offset.scale(i / 10.0D)
                                    );

                            if (!StudentTerrainUtil
                                    .hasPartialSafeSupport(
                                            mob,
                                            sample
                                    )) {

                                supported = false;
                                break;
                            }
                        }

                        if (!supported) {
                            continue;
                        }
                    }
                }

                /*
                 * 下降可能な方向を検討。
                 */
                for (Direction direction
                        : Direction.Plane.HORIZONTAL) {

                    Vec3 searchDirection =
                            new Vec3(
                                    direction.getStepX(),
                                    0.0D,
                                    direction.getStepZ()
                            );

                    var candidates =
                            terrainSensor.analyzeCandidates(
                                    mob,
                                    start,
                                    searchDirection
                            );

                    for (StudentTerrainDecision decision
                            : candidates) {

                        if (decision.action()
                                != StudentTerrainAction.DROP) {

                            continue;
                        }

                        Vec3 landing =
                                decision.target();

                        if (!positionAllowed.test(landing)
                                || isFailedPosition(
                                mob,
                                landing
                        )) {

                            continue;
                        }

                        if (movementMemory != null) {

                            var history =
                                    movementMemory.getTerrainMemory(
                                            start,
                                            landing,
                                            StudentRouteAction.DROP,
                                            now
                                    );

                            if (history != null
                                    && !history.success()) {

                                continue;
                            }
                        }

                        /*
                         * 下降後に梯子で
                         * 別の階層へ出られるか。
                         */
                        Vec3 exit =
                                findClimbExitAfterDrop(
                                        mob,
                                        landing,
                                        destination,
                                        positionAllowed
                                );

                        if (exit == null) {
                            continue;
                        }

                        double progress =
                                mob.position().distanceTo(
                                        destination
                                ) - exit.distanceTo(
                                        destination
                                );

                        if (progress < MIN_PROGRESS) {
                            continue;
                        }

                        double moveCost =
                                mob.position().distanceTo(start)
                                        + start.distanceTo(landing)
                                        + landing.distanceTo(exit);

                        double score =
                                progress * 4.0D
                                        - moveCost * 0.5D;

                        if (score <= bestScore) {
                            continue;
                        }

                        bestScore = score;

                        bestExit = exit;

                        if (currentStart) {

                            /*
                             * 現在地から下降する。
                             */
                            best =
                                    StudentRouteStep.terrain(
                                            decision
                                    );

                        } else {

                            /*
                             * 下降可能な足場まで接近する。
                             */
                            best =
                                    StudentRouteStep.navigate(
                                            start,
                                            approachPath,
                                            "drop_climb_approach"
                                    );
                        }
                    }
                }
            }
        }

        if (best != null) {

            StudentAiDebug.log(
                    StudentAiDebug.ROUTE,
                    "[DROP-CLIMB-ROUTE] SELECTED"
                            + " Action=" + best.action()
                            + " Origin=" + mob.position()
                            + " Next=" + best.destination()
                            + " ClimbExit=" + bestExit
                            + " Destination=" + destination
                            + " Score=" + bestScore
            );
        }

        return best;
    }
}