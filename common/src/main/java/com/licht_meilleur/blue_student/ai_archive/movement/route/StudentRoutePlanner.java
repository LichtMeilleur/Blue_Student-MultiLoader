package com.licht_meilleur.blue_student.ai_archive.movement.route;

import com.licht_meilleur.blue_student.ai_archive.debug.StudentAiDebug;
import com.licht_meilleur.blue_student.ai_archive.movement.StudentMovementMemory;
import com.licht_meilleur.blue_student.ai_archive.movement.terrain.StudentTerrainAction;
import com.licht_meilleur.blue_student.ai_archive.movement.terrain.StudentTerrainDecision;
import com.licht_meilleur.blue_student.ai_archive.movement.terrain.StudentTerrainSensor;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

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
                mob.position().distanceTo(
                        destination
                );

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

            StudentTerrainDecision decision =
                    terrainSensor.analyze(

                            mob,

                            searchDirection
                    );

            if (decision == null) {

                continue;
            }

            /*
             * 移動思考から許可された
             * 特殊地形移動だけを使用する。
             */
            if (!isTerrainAllowed(
                    decision.action()
            )) {

                continue;
            }

            /*
             * はしごを認識しても、
             * 根元まで直接到達できない場合は
             * その場で登攀を開始しない。
             *
             * 回り込みが必要な場合は
             * ClimbRouteFinderへ任せる。
             */
            if (decision.action()
                    == StudentTerrainAction.CLIMB

                    && !StudentClimbRouteFinder.canStartClimbing(

                    mob,

                    decision.actionStart()
            )) {

                continue;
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

            /*
             * 以前失敗した地点を避ける。
             */
            if (isFailedPosition(

                    mob,

                    landing

            )) {

                continue;
            }

            StudentRouteStep terrainStep =
                    StudentRouteStep.terrain(decision);

            /*
             * 特殊移動の成功・失敗記憶。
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
                    landing.distanceTo(
                            destination
                    );

            double progress =
                    currentDistance - remaining;

            if (progress < MIN_PROGRESS) {

                continue;
            }

            double moveDistance =
                    landing.distanceTo(
                            mob.position()
                    );

            double score =

                    progress * 4.0D

                            - moveDistance * 0.3D

                            - Math.abs(angle) * 0.02D;

            if (decision.action()
                    == StudentTerrainAction.DROP) {

                score -= 1.0D;
            }

            /*
             * 同じ場所を往復することを抑制。
             */
            if (movementMemory != null) {

                score -= movementMemory.getPositionPenalty(

                        landing,

                        now
                );
            }

            /*
             * 過去に成功した特殊移動を少し優先。
             *
             * ただし地形認識・軌道計算は毎回行う。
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

        return best == null

                ? null

                : StudentRouteStep.terrain(best);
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
}