package com.licht_meilleur.blue_student.ai_archive.movement;

import com.licht_meilleur.blue_student.ai.movement.StudentMovementMode;
import com.licht_meilleur.blue_student.ai.movement.StudentSprintController;
import com.licht_meilleur.blue_student.ai_archive.movement.action.StudentRouteExecutor;

import com.licht_meilleur.blue_student.ai_archive.debug.StudentAiDebug;

import com.licht_meilleur.blue_student.ai_archive.movement.action.StudentSimulationRouteExecutor;
import com.licht_meilleur.blue_student.ai_archive.movement.route.StudentClimbRouteFinder;
import com.licht_meilleur.blue_student.ai_archive.movement.route.StudentRouteStatus;
import com.licht_meilleur.blue_student.ai_archive.movement.route.StudentRouteStep;
import com.licht_meilleur.blue_student.ai_archive.movement.strategy.StudentMovementCandidate;
import com.licht_meilleur.blue_student.ai_archive.movement.strategy.StudentMovementContext;
import com.licht_meilleur.blue_student.ai_archive.movement.strategy.StudentMovementStrategyRegistry;
import com.licht_meilleur.blue_student.ai_archive.movement.terrain.StudentTerrainUtil;

import com.licht_meilleur.blue_student.ai_archive.movement.waypoint.*;
import com.licht_meilleur.blue_student.ai_archive.movement.waypoint.*;
import com.licht_meilleur.blue_student.ai_archive.simulation.StudentMovementSimulation;
import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;

import net.minecraft.core.BlockPos;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;

import net.minecraft.world.level.Level;

import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Predicate;

public final class StudentMovementBrain {

    /*
     * 動く対象に対する目的地の再評価間隔。
     */
    private static final int THINK_INTERVAL = 10;

    private static final int FAILURE_RETRY_INTERVAL = 60;

    private static final double DESTINATION_UPDATE_DISTANCE = 1.5D;

    private final PathfinderMob mob;

    private final StudentMovementMemory memory;

    private final StudentRouteExecutor routeExecutor;

    @Nullable
    private StudentMovementRequest currentRequest;

    @Nullable
    private Vec3 resolvedDestination;

    @Nullable
    private Level currentLevel;

    private StudentMovementResult result =
            StudentMovementResult.idle();

    private long nextThinkTime;

    private long nextRetryTime;

    private long lastTickTime = Long.MIN_VALUE;

    /*
     * 特殊移動後に停止する要求。
     */
    private boolean pendingStop;

    private boolean requestChanged;

    /*
     * 行動可能範囲の制限。
     *
     * 戦闘思考などから設定できるようにする。
     */
    private Predicate<Vec3> positionAllowed =
            position -> true;

    private final StudentMovementStrategyRegistry strategyRegistry =
            new StudentMovementStrategyRegistry();

    private List<StudentMovementCandidate> movementCandidates =
            List.of();


    /*
     * 中継地点の探索・管理。
     */
    private final StudentWaypointPlanner waypointPlanner =
            new StudentWaypointPlanner();

    private final StudentWaypointRoute waypointRoute =
            new StudentWaypointRoute();

    private final StudentWaypointMemory waypointMemory =
            new StudentWaypointMemory();


    /*
     * 現在の中継地点への移動を開始したか。
     */
    private boolean waypointStarted = false;

    private static final int WAYPOINT_RETRY_INTERVAL = 20;

    private long nextWaypointSearchTime = 0L;

    /*
     * 通常移動中に予定外の空中状態へ移行した。
     *
     * 特殊ジャンプ・登攀とは区別する。
     */
    private boolean waitingForGround;

    @Nullable
    private StudentMovementCandidate selectedCandidate;

    private static final double FOLLOW_MARKER_ARRIVAL_DISTANCE =
            0.65D;

    private static final double FOLLOW_MARKER_VERTICAL_TOLERANCE =
            0.15D;

    private static final int FOLLOW_SAMPLE_INTERVAL = 5;

    private long nextFollowSampleTime;


    private boolean lastFollowOwnerOnGround;

    private boolean lastFollowOwnerClimbing;

    @Nullable
    private Vec3 lastFollowGroundPosition;


    private static final int NORMAL_AIRBORNE_LIMIT = 20;

    private static final double NORMAL_AIRBORNE_MAX_DROP = 1.25D;

    private long airborneStartedTime;

    private double airborneStartedY;

    private boolean airborneDuringNavigation;

    private long activeFollowMarkerId = -1L;

    private static final int MAX_FOLLOW_SHORTCUT_CHECKS = 4;

    public List<StudentMovementCandidate> getMovementCandidates() {

        return movementCandidates;
    }

    @Nullable
    public StudentMovementCandidate getSelectedCandidate() {

        return selectedCandidate;
    }

    public StudentMovementStrategyRegistry getStrategyRegistry() {

        return strategyRegistry;
    }

    @Nullable
    public StudentWaypoint getCurrentWaypoint() {

        return waypointRoute.current();
    }

    public List<StudentWaypoint> getRemainingWaypoints() {

        return waypointRoute.getWaypoints();
    }


    /*
     * 移動計画の判断状態。
     */
    public enum RouteThinkingState {

        PLANNING,

        EXECUTING,

        EXPLORING,

        REFLECTING,

        BACKTRACKING,

        WAITING_FOR_CHANGE
    }

    private RouteThinkingState routeThinkingState =
            RouteThinkingState.PLANNING;

    /*
     * 局所探索を何回まで継続するか。
     */
    private static final int MAX_EXPLORATION_STEPS = 6;

    /*
     * 同じ目的に対する連続失敗回数。
     */
    private static final int MAX_PLAN_FAILURES = 3;

    /*
     * 解決できない場合の再考間隔。
     */
    private static final int REFLECTION_WAIT_TICKS = 60;

    private static final int MAX_BACKTRACK_ATTEMPTS = 3;

    private int explorationSteps;

    private int planFailures;

    private int backtrackAttempts;

    private long nextReflectionTime;

    @Nullable
    private Vec3 waypointAttemptStart;

    @Nullable
    private Vec3 backtrackDestination;

    private final StudentSimulationRouteExecutor
            simulationRouteExecutor;


    private long lastSimulationTickTime =
            Long.MIN_VALUE;

    public StudentMovementBrain(PathfinderMob mob) {

        this.mob = mob;

        this.memory =
                new StudentMovementMemory();

        this.routeExecutor =
                new StudentRouteExecutor(mob);

        this.routeExecutor.setMovementMemory(memory);

        this.simulationRouteExecutor =
                new StudentSimulationRouteExecutor(

                        mob,

                        routeExecutor
                );
    }

    /*
     * 上位思考から移動要求を受け取る。
     *
     * 同一要求を毎tick渡しても
     * 現在の経路を初期化しない。
     */
    public void submit(
            StudentMovementRequest request
    ) {

        ensureLevel();

        boolean changed =

                currentRequest == null

                        || !isSameRequest(
                        currentRequest,
                        request
                );

        currentRequest = request;

        pendingStop = false;

        if (!changed) {

            return;
        }

        if (simulationRouteExecutor.getStatus()

                != StudentSimulationRouteExecutor.Status.IDLE) {

            stopSimulationRoute();
        }

        resetRouteThinking();

        resetFollowObservation();

        requestChanged = true;

        nextThinkTime = 0L;

        nextRetryTime = 0L;

        log(

                "REQUEST"

                        + " Purpose=" + request.purpose()

                        + " Destination=" + request.destination()

                        + " Mode=" + request.movementMode()
        );

        /*
         * ジャンプ中などは、
         * 現在の行動を完了してから再評価する。
         */
        if (routeExecutor.isTerrainMoving()) {

            return;
        }

        routeExecutor.stop();

        clearWaypointRoute();

        nextWaypointSearchTime = 0L;

        waypointMemory.clear();

        resolvedDestination = null;
    }

    private boolean isSameRequest(

            StudentMovementRequest previous,

            StudentMovementRequest next

    ) {

        if (previous.purpose() != next.purpose()) {

            return false;
        }

        if (previous.referenceEntity()
                != next.referenceEntity()) {

            return false;
        }

        if (Math.abs(

                previous.preferredDistance()
                        - next.preferredDistance()

        ) > 0.1D) {

            return false;
        }

        if (Math.abs(

                previous.arrivalDistance()
                        - next.arrivalDistance()

        ) > 0.1D) {

            return false;
        }

        if (previous.allowJump() != next.allowJump()

                || previous.allowClimb() != next.allowClimb()

                || previous.allowDrop() != next.allowDrop()) {

            return false;
        }

        /*
         * WALK・RUN・SPRINTの変更だけでは
         * 経路を破棄しない。
         */

        if (previous.destination() == null

                || next.destination() == null) {

            return previous.destination()
                    == next.destination();
        }

        return previous.destination()
                .distanceToSqr(next.destination()) <= 0.01D;
    }

    /*
     * 1tickに1回だけ実行する。
     */
    public StudentMovementResult tick() {

        ensureLevel();

        /*
         * 仮想経路が実行中の場合。
         */
        if (simulationRouteExecutor.isExecuting()) {

            tickSimulationRoute();

            return result;
        }

        /*
         * 実行結果は上位AIが受け取るまで保持する。
         *
         * 通常移動へ勝手に戻らない。
         */
        if (simulationRouteExecutor.getStatus()

                != StudentSimulationRouteExecutor.Status.IDLE) {

            return result;
        }

        long now =
                mob.level().getGameTime();

        if (lastTickTime == now) {

            return result;
        }

        lastTickTime = now;

        memory.tick(

                mob.level(),

                mob.position(),

                now
        );

        /*
         * 安全に移動できない状態。
         */
        if (!canMove()) {

            stopImmediately();

            return result;
        }

        /*
         * 特殊移動中でもプレイヤーの移動履歴は
         * 継続して記録する。
         */
        updateFollowMarkers(now);

        /*
         * 特殊地形移動を優先して完了させる。
         */
        if (routeExecutor.isTerrainMoving()) {

            StudentRouteStatus routeStatus =
                    routeExecutor.tick();

            if (!routeExecutor.isTerrainMoving()) {

                routeStatus =
                        finishWaypointTick(

                                routeStatus,

                                now
                        );
            }

            result = createResult(routeStatus);

            if (!routeExecutor.isTerrainMoving()) {

                if (pendingStop) {

                    stopImmediately();

                } else if (requestChanged) {

                    routeExecutor.stop();

                    clearWaypointRoute();

                    waypointMemory.clear();

                    nextWaypointSearchTime = 0L;

                    resolvedDestination = null;

                    nextThinkTime = 0L;
                }
            }

            return result;

        }

        if (pendingStop || currentRequest == null) {

            stopImmediately();

            return result;
        }

        /*
         * ========================================
         * 通常移動中の予定外の落下。
         * ========================================
         *
         * 特殊地形移動は、この処理より前で
         * RouteExecutorが処理している。
         */
        if (!mob.onGround()) {

            if (!waitingForGround) {

                waitingForGround = true;

                airborneStartedTime = now;

                airborneStartedY = mob.getY();

                airborneDuringNavigation =

                        routeExecutor.isMoving()

                                && !mob.getNavigation().isDone()

                                && !routeExecutor.isTerrainMoving()

                                && !routeExecutor.isPreciseWalking();

                log(

                        "AIRBORNE"

                                + " Navigation="
                                + airborneDuringNavigation

                                + " Position="
                                + mob.position()

                                + " Destination="
                                + resolvedDestination
                );
            }

            /*
             * 通常Navigation中の短いジャンプや
             * 小さな段差からの降下は許容する。
             *
             * 空中で新しい経路を探索しない。
             */
            result = new StudentMovementResult(

                    StudentMovementResult.Status.WAITING,

                    currentRequest.purpose(),

                    resolvedDestination,

                    getRemainingDistance(),

                    "waiting_for_ground"
            );

            return result;
        }

        /*
         * 予定外の落下後に着地した。
         */
        if (waitingForGround) {

            waitingForGround = false;

            long airborneTicks =
                    now - airborneStartedTime;

            double dropHeight =
                    airborneStartedY - mob.getY();

            boolean resumeNavigation =

                    airborneDuringNavigation

                            && !requestChanged

                            && !pendingStop

                            && airborneTicks <= NORMAL_AIRBORNE_LIMIT

                            && dropHeight <= NORMAL_AIRBORNE_MAX_DROP

                            && !mob.getNavigation().isDone()

                            && !waypointRoute.isEmpty();

            airborneDuringNavigation = false;

            airborneStartedTime = 0L;

            airborneStartedY = 0.0D;

            if (resumeNavigation) {

                /*
                 * 通常の段差移動だった場合。
                 *
                 * 確定済み経路をそのまま維持する。
                 */
                log(

                        "RESUME_AFTER_NORMAL_AIRBORNE"

                                + " Position=" + mob.position()

                                + " AirborneTicks=" + airborneTicks

                                + " Drop=" + dropHeight

                                + " RemainingWaypoints="
                                + waypointRoute.size()
                );

            } else {

                /*
                 * 予定外の転落など。
                 *
                 * 実行経路のみ再構築する。
                 * 移動目的地・マーキングは維持する。
                 */
                routeExecutor.stop();

                clearWaypointRoute();

                nextRetryTime = 0L;

                nextWaypointSearchTime = 0L;

                log(

                        "RECOVER_AFTER_LANDING"

                                + " Position=" + mob.position()

                                + " Purpose="
                                + currentRequest.purpose()

                                + " Destination="
                                + resolvedDestination

                                + " AirborneTicks="
                                + airborneTicks

                                + " Drop="
                                + dropHeight
                );
            }
        }

        /*
         * 実際に到達したマーキングだけを消費。
         */
        consumeReachedFollowMarkers();

        /*
         * 目的が既に達成されているか。
         */
        if (isPurposeSatisfied(currentRequest)) {

            routeExecutor.stop();

            clearWaypointRoute();

            result = new StudentMovementResult(

                    StudentMovementResult.Status.ARRIVED,

                    currentRequest.purpose(),

                    resolvedDestination,

                    0.0D,

                    "purpose_satisfied"
            );

            return result;
        }

        /*
         * 経路失敗後は一定時間待機する。
         */
        if (now < nextRetryTime) {

            return result;
        }

        /*
         * 移動目的地の再評価。
         */
        /*
         * FOLLOWはマーキングによって目的地を管理する。
         */
        boolean movingReference =

                currentRequest.purpose()
                        == StudentMovementPurpose.APPROACH

                        || (

                        isFollowRequest()

                                && !waypointMemory.hasFollowMarkers()
                );

        /*
         * 通常追従からマーキング追従への切り替え。
         */
        var nextMarker =

                isFollowRequest()

                        ? getActiveFollowMarker()

                        : null;

        boolean markerDestinationChanged =

                nextMarker != null

                        && (

                        resolvedDestination == null

                                || resolvedDestination.distanceToSqr(

                                nextMarker.position()

                        ) > 0.0001D
                );

        boolean shouldResolveDestination =

                resolvedDestination == null

                        || requestChanged

                        || markerDestinationChanged

                        || (

                        now >= nextThinkTime

                                && currentRequest.destination() == null

                                && (

                                movingReference

                                        || routeExecutor.hasFailed()

                                        || routeExecutor.hasArrived()
                        )
                );


        if (shouldResolveDestination

                && !shouldPreserveFollowRoute()) {

            nextThinkTime =
                    now + THINK_INTERVAL;

            Vec3 candidate =
                    resolveDestination(
                            currentRequest,
                            now
                    );

            requestChanged = false;

            if (candidate == null

                    || !positionAllowed.test(candidate)) {

                if (isFollowRequest()) {

                    routeExecutor.stop();

                    clearWaypointRoute();

                    resolvedDestination = null;

                    result = new StudentMovementResult(

                            StudentMovementResult.Status.WAITING,

                            currentRequest.purpose(),

                            null,

                            0.0D,

                            "waiting_for_follow_marker"
                    );

                    return result;
                }

                routeExecutor.stop();

                resolvedDestination = null;

                nextRetryTime =
                        now + FAILURE_RETRY_INTERVAL;

                result = new StudentMovementResult(

                        StudentMovementResult.Status.FAILED,

                        currentRequest.purpose(),

                        null,

                        Double.POSITIVE_INFINITY,

                        "no_valid_destination"
                );

                log("FAILED no_valid_destination");

                return result;
            }

            if (resolvedDestination == null

                    || markerDestinationChanged

                    || !routeExecutor.isMoving()

                    || resolvedDestination.distanceToSqr(candidate)

                    > DESTINATION_UPDATE_DISTANCE
                    * DESTINATION_UPDATE_DISTANCE) {

                resolvedDestination = candidate;

                log(

                        "DESTINATION"

                                + " Purpose="
                                + currentRequest.purpose()

                                + " Position="
                                + resolvedDestination
                );
            }
        }



        StudentMovementMode mode =
                resolveMovementMode(
                        currentRequest.movementMode()
                );

        double speed =
                getMovementSpeed(mode);

        /*
         * 地形移動の許可・禁止を設定。
         */
        routeExecutor.setTerrainPermissions(

                currentRequest.allowJump(),

                currentRequest.allowClimb(),

                currentRequest.allowDrop()
        );

        routeExecutor.setMovementMode(mode);

        routeExecutor.setPositionAllowed(
                positionAllowed
        );

        StudentRouteStatus routeStatus =
                tickWaypointMovement(

                        speed,

                        getArrivalDistance(currentRequest),

                        now
                );

        result = createResult(routeStatus);

        if (result.isFailed()) {

            /*
             * 自律的に選択した移動先への失敗。
             *
             * 別の候補を選択できるよう記憶する。
             */
            if (currentRequest.destination() == null

                    && resolvedDestination != null) {

                memory.rememberFailure(

                        resolvedDestination,

                        now
                );

                log(

                        "CANDIDATE_FAILED"

                                + " Purpose=" + currentRequest.purpose()

                                + " Position=" + resolvedDestination
                );
            }

            nextRetryTime =

                    now + FAILURE_RETRY_INTERVAL;

            nextThinkTime = 0L;

            resolvedDestination = null;

            selectedCandidate = null;

            log(

                    "FAILED"

                            + " Purpose="
                            + currentRequest.purpose()
            );
        }

        /*
         * 次のtickで移動目的を再確認する。
         */
        if (result.isArrived()) {

            nextThinkTime = 0L;
        }

        return result;
    }

    /*
     * 移動できる状態か。
     */
    private boolean canMove() {

        if (mob.level().isClientSide()

                || !mob.isAlive()

                || mob.isRemoved()

                || mob.isPassenger()

                || mob.isInLiquid()

                || mob.isNoGravity()) {

            return false;
        }

        if (mob instanceof AbstractStudentEntity se) {

            return !se.isLifeLockedForGoal();
        }

        return true;
    }

    /*
     * 要求された移動目的を達成しているか。
     */
    private boolean isPurposeSatisfied(
            StudentMovementRequest request
    ) {

        /*
         * 明示的な座標指定。
         */
        if (request.destination() != null) {

            double distance =
                    request.arrivalDistance();

            return mob.position().distanceToSqr(

                    request.destination()

            ) <= distance * distance;
        }

        LivingEntity reference =
                request.referenceEntity();

        if (!isValidReference(reference)) {

            return false;
        }

        double distance =
                mob.distanceTo(reference);

        return switch (request.purpose()) {

            case FOLLOW ->

                    !waypointMemory.hasFollowMarkers()

                            && Math.abs(
                            mob.getY() - reference.getY()
                    ) <= 0.5D

                            && distance <= request.preferredDistance();

            case APPROACH ->

                    distance <= request.preferredDistance();

            case RETREAT, EVADE ->

                    distance >= request.preferredDistance();

            /*
             * Strategyが選んだ戦術地点へ到着。
             *
             * 到着後の射撃や遮蔽物の維持は
             * 上位思考が判断する。
             */
            case REPOSITION,

                 TAKE_COVER,

                 TAKE_HIGH_GROUND -> {

                if (resolvedDestination == null) {

                    yield false;
                }

                double arrivalDistance =
                        getArrivalDistance(request);

                yield mob.position().distanceToSqr(

                        resolvedDestination

                ) <= arrivalDistance * arrivalDistance;
            }

            default -> false;
        };
    }

    /*
     * 上位思考の要求から、
     * 実際の移動目的地を決定する。
     */
    @Nullable
    private Vec3 resolveDestination(

            StudentMovementRequest request,

            long now

    ) {

        if (request.purpose()
                == StudentMovementPurpose.FOLLOW) {

            var marker =
                    selectFollowMarker(now);

            if (marker != null) {

                return marker.position();
            }

            /*
             * マーキングがない場合は
             * 従来のStrategyへ進む。
             */
        }

        StudentMovementContext context =
                new StudentMovementContext(

                        mob,

                        request,

                        memory,

                        positionAllowed,

                        now
                );

        movementCandidates =
                strategyRegistry.findCandidates(context);

        selectedCandidate = null;



        /*
         * Strategyが評価した候補から、
         * 最も適切な地点を選択する。
         */
        for (StudentMovementCandidate candidate :
                movementCandidates) {

            if (!positionAllowed.test(
                    candidate.position()
            )) {

                continue;
            }

            /*
             * 自律的に選択した候補の場合は、
             * 移動失敗地点を避ける。
             *
             * 明示的なプレイヤー指示は維持する。
             */
            if (request.destination() == null

                    && memory.isFailedPosition(

                    candidate.position(),

                    now

            )) {

                continue;
            }

            selectedCandidate = candidate;

            log(

                    "STRATEGY_SELECTED"

                            + " Purpose=" + request.purpose()

                            + " Candidate=" + candidate.position()

                            + " Score=" + candidate.score()

                            + " Reason=" + candidate.reason()

                            + " Candidates=" + movementCandidates.size()
            );

            return candidate.position();
        }

        log(

                "STRATEGY_NO_CANDIDATE"

                        + " Purpose=" + request.purpose()
        );

        return null;
    }


    private boolean isValidReference(
            @Nullable LivingEntity reference
    ) {

        return reference != null

                && reference.isAlive()

                && !reference.isRemoved()

                && reference.level() == mob.level();
    }

    /*
     * スタミナなどから実際の移動モードを決定。
     */
    private StudentMovementMode resolveMovementMode(
            StudentMovementMode requestedMode
    ) {

        if (requestedMode == StudentMovementMode.SPRINT

                && mob instanceof AbstractStudentEntity se

                && !se.canCombatSprint()) {

            return StudentMovementMode.RUN;
        }

        return switch (requestedMode) {

            case WALK -> StudentMovementMode.WALK;

            case SPRINT -> StudentMovementMode.SPRINT;

            default -> StudentMovementMode.RUN;
        };
    }

    private double getMovementSpeed(
            StudentMovementMode mode
    ) {

        return switch (mode) {

            case WALK -> 1.0D;

            case SPRINT ->
                    StudentSprintController.SPRINT_SPEED;

            default ->
                    StudentSprintController.RUN_SPEED;
        };
    }

    private double getArrivalDistance(
            StudentMovementRequest request
    ) {

        if (request.purpose()
                == StudentMovementPurpose.FOLLOW

                && waypointMemory.hasFollowMarkers()) {

            return FOLLOW_MARKER_ARRIVAL_DISTANCE;
        }

        return Math.max(

                0.1D,

                request.arrivalDistance()
        );
    }

    private StudentMovementResult createResult(
            StudentRouteStatus routeStatus
    ) {

        StudentMovementResult.Status status =
                switch (routeStatus) {

                    case IDLE ->

                            StudentMovementResult.Status.IDLE;

                    case SEARCHING ->

                            StudentMovementResult.Status.THINKING;

                    case NAVIGATING ->

                            StudentMovementResult.Status.MOVING;

                    case TERRAIN_MOVEMENT ->

                            StudentMovementResult.Status.TERRAIN_MOVING;

                    case WAITING ->

                            StudentMovementResult.Status.WAITING;

                    case ARRIVED ->

                            StudentMovementResult.Status.ARRIVED;

                    case FAILED ->

                            StudentMovementResult.Status.FAILED;
                };

        return new StudentMovementResult(

                status,

                currentRequest == null

                        ? null

                        : currentRequest.purpose(),

                resolvedDestination,

                getRemainingDistance(),

                routeStatus.name()
        );
    }

    /*
     * 通常の停止要求。
     *
     * 特殊移動中なら終了してから停止する。
     * 呼び出し元は完了までtickを継続すること。
     */
    public void requestStop() {

        if (routeExecutor.isTerrainMoving()) {

            pendingStop = true;

            return;
        }

        stopImmediately();
    }

    /*
     * Goalの強制終了などで使用。
     *
     * 地形記憶自体は消去しない。
     */
    public void stopImmediately() {

        simulationRouteExecutor.stop();

        lastSimulationTickTime =
                Long.MIN_VALUE;

        routeExecutor.stop();

        currentRequest = null;

        resolvedDestination = null;

        nextThinkTime = 0L;

        nextRetryTime = 0L;

        pendingStop = false;

        requestChanged = false;

        waitingForGround = false;

        nextWaypointSearchTime = 0L;

        positionAllowed =
                position -> true;

        movementCandidates = List.of();

        selectedCandidate = null;

        clearWaypointRoute();

        waypointMemory.clear();

        resetFollowObservation();

        waypointRoute.reset();


        waitingForGround = false;

        airborneDuringNavigation = false;

        airborneStartedTime = 0L;

        airborneStartedY = 0.0D;

        resetRouteThinking();

        result =
                StudentMovementResult.idle();
    }

    private void ensureLevel() {

        if (currentLevel != mob.level()) {

            stopImmediately();

            memory.clear();

            currentLevel = mob.level();

            lastTickTime = Long.MIN_VALUE;
        }
    }

    public void setPositionAllowed(
            Predicate<Vec3> positionAllowed
    ) {

        this.positionAllowed =
                positionAllowed;
    }

    public StudentMovementMemory getMemory() {

        return memory;
    }

    public StudentMovementResult getResult() {

        return result;
    }

    @Nullable
    public StudentMovementRequest getCurrentRequest() {

        return currentRequest;
    }

    @Nullable
    public Vec3 getResolvedDestination() {

        return resolvedDestination;
    }

    public boolean isTerrainMoving() {

        return routeExecutor.isTerrainMoving();
    }

    public boolean isBusy() {

        return result.isBusy();
    }

    private double getRemainingDistance() {

        if (resolvedDestination == null) {

            return 0.0D;
        }

        return mob.position().distanceTo(
                resolvedDestination
        );
    }



    private void clearWaypointRoute() {

        waypointRoute.clear();

        waypointStarted = false;

    }

    private StudentRouteStatus tickWaypointMovement(

            double speed,

            double arrivalDistance,

            long now

    ) {

        if (resolvedDestination == null

                || currentRequest == null) {

            return StudentRouteStatus.IDLE;
        }

        waypointMemory.tick(now);

        /*
         * ジャンプ・登攀などは途中で中断しない。
         */
        if (routeExecutor.isTerrainMoving()) {

            StudentRouteStatus status =
                    routeExecutor.tick();

            if (routeExecutor.isTerrainMoving()) {

                return status;
            }

            /*
             * 特殊移動終了後は、
             * 下の中継地点到着判定へ進む。
             */
            return finishWaypointTick(status, now);
        }

        if (!mob.onGround()) {

            return StudentRouteStatus.WAITING;
        }


        /*
         * 解決できなかった場合の待機。
         */
        if (routeThinkingState

                == RouteThinkingState.WAITING_FOR_CHANGE) {

            if (now < nextReflectionTime) {

                return StudentRouteStatus.WAITING;
            }

            /*
             * 待機後は、新しい地形認識などを
             * 利用して再検討する。
             *
             * 到達履歴と失敗区間は消さない。
             */
            explorationSteps = 0;

            planFailures = 0;

            backtrackAttempts = 0;

            setRouteThinkingState(

                    RouteThinkingState.PLANNING
            );
        }

        /*
         * 最終目的地が変更された場合。
         */
        Vec3 oldDestination =
                waypointRoute.getFinalDestination();

        if (oldDestination != null

                && oldDestination.distanceToSqr(

                resolvedDestination

        ) > 0.25D

                && !shouldPreserveFollowRoute()) {

            routeExecutor.stop();

            clearWaypointRoute();

            /*
             * FOLLOWではマーキングと探索経験を残す。
             */
            if (!isFollowRequest()) {

                waypointMemory.clearSearchHistory();
            }
        }

        /*
         * 最終目的地への到着。
         */
        if (isPurposeSatisfied(currentRequest)) {

            routeExecutor.stop();

            clearWaypointRoute();

            return StudentRouteStatus.ARRIVED;
        }



        /*
         * ========================================
         * 中継地点がなければ新しく探索する。
         * ========================================
         */
        if (waypointRoute.isEmpty()) {

            if (now < nextWaypointSearchTime) {

                return StudentRouteStatus.WAITING;
            }

            nextWaypointSearchTime =
                    now + WAYPOINT_RETRY_INTERVAL;

            setRouteThinkingState(

                    RouteThinkingState.PLANNING
            );

            List<StudentWaypoint> points =
                    waypointPlanner.plan(

                            mob,

                            resolvedDestination,

                            arrivalDistance,

                            currentRequest.allowJump(),

                            currentRequest.allowClimb(),

                            currentRequest.allowDrop(),

                            positionAllowed,

                            memory,

                            waypointMemory
                    );

            if (points.isEmpty()) {

                planFailures++;

                log(

                        "WAYPOINT_NO_ROUTE"

                                + " Failures=" + planFailures
                );

                if (planFailures >= MAX_PLAN_FAILURES) {

                    return reflectOnRoute(now);
                }

                nextWaypointSearchTime =

                        now + WAYPOINT_RETRY_INTERVAL;

                return StudentRouteStatus.WAITING;
            }

            waypointRoute.setRoute(

                    resolvedDestination,

                    points
            );

            waypointStarted = false;

            /*
             * 逆算による完全な経路なのか、
             * 一時的な局所探索なのか区別する。
             */
            boolean reverseRoute = false;

            for (StudentWaypoint point : points) {

                if (point.reason().startsWith("reverse_")

                        || point.reason()
                        .equals("remembered_reverse_route")) {

                    reverseRoute = true;

                    break;
                }
            }

            if (reverseRoute

                    && waypointRoute.isConfirmedRoute()) {

                setRouteThinkingState(

                        RouteThinkingState.EXECUTING
                );

            } else {

                setRouteThinkingState(

                        RouteThinkingState.EXPLORING
                );
            }

            /*
             * 移動開始時点も帰還候補として保持。
             */
            if (mob.onGround()

                    && waypointMemory.getReachedPointCount() == 0) {

                waypointMemory.rememberReachedPoint(

                        mob.position(),

                        now
                );
            }

            log(

                    "WAYPOINT_ROUTE"

                            + " Final=" + resolvedDestination

                            + " Count=" + points.size()
            );

            for (StudentWaypoint point : points) {

                log(

                        "WAYPOINT"

                                + " Type=" + point.type()

                                + " Position=" + point.position()

                                + " Reason=" + point.reason()
                );
            }
        }

        StudentWaypoint waypoint =
                waypointRoute.current();

        if (waypoint == null) {

            return StudentRouteStatus.SEARCHING;
        }

        /*
         * ========================================
         * 現在の中継地点への移動開始。
         * ========================================
         */
        if (!waypointStarted) {

            waypointStarted = true;

            routeExecutor.stop();

            waypointAttemptStart = mob.position();

            /*
             * 逆算探索で決定したはしごへの接近。
             *
             * 現在位置から実際のNavigation Pathを生成する。
             */
            if (waypoint.type() == StudentWaypointType.CLIMB_ENTRY

                    && waypoint.plannedStep() == null) {

                /*
                 * 既に登攀可能な距離なら、
                 * 接近処理を省略する。
                 */
                if (StudentClimbRouteFinder.canStartClimbing(

                        mob,

                        waypoint.position()

                )) {

                    return finishWaypointTick(

                            StudentRouteStatus.ARRIVED,

                            now
                    );
                }

                StudentRouteStep approach =
                        waypointPlanner.createClimbApproachStep(

                                mob,

                                waypoint.position(),

                                positionAllowed
                        );

                if (approach == null) {

                    return finishWaypointTick(

                            StudentRouteStatus.FAILED,

                            now
                    );
                }

                StudentRouteStatus status =
                        routeExecutor.startPreparedWaypoint(

                                approach,

                                speed,

                                waypoint.arrivalDistance()
                        );

                return finishWaypointTick(

                        status,

                        now
                );
            }

            /*
             * 既に決定されたジャンプ・登攀など。
             */
            if (waypoint.plannedStep() != null) {

                StudentRouteStatus status =
                        routeExecutor.startPreparedWaypoint(

                                waypoint.plannedStep(),

                                speed,

                                waypoint.arrivalDistance()
                        );

                /*
                 * 開始したtickには、ジャンプActionを
                 * 余分にtickしない。
                 */
                return finishWaypointTick(

                        status,

                        now
                );
            }

            /*
             * 通常の中継地点。
             */
            routeExecutor.moveTo(

                    waypoint.position(),

                    speed,

                    waypoint.arrivalDistance()
            );

        } else if (waypoint.plannedStep() == null) {

            /*
             * 速度変更を反映。
             *
             * 同じ中継地点なので経路は維持される。
             */
            routeExecutor.moveTo(

                    waypoint.position(),

                    speed,

                    waypoint.arrivalDistance()
            );
        }

        StudentRouteStatus status =
                routeExecutor.tick();

        return finishWaypointTick(

                status,

                now
        );
    }

    private StudentRouteStatus finishWaypointTick(

            StudentRouteStatus status,

            long now

    ) {

        StudentWaypoint waypoint =
                waypointRoute.current();

        if (waypoint == null) {

            return status;
        }

        /*
         * 特殊移動・精密歩行が実行中の場合は、
         * 行動の完了を優先する。
         */
        if (routeExecutor.isTerrainMoving()) {

            return StudentRouteStatus.TERRAIN_MOVEMENT;
        }

        if (routeExecutor.isPreciseWalking()) {

            return StudentRouteStatus.NAVIGATING;
        }

        boolean reached =

                waypoint.type()
                        == StudentWaypointType.CLIMB_ENTRY

                        ? StudentClimbRouteFinder.canStartClimbing(

                        mob,

                        waypoint.position()

                )

                        : mob.onGround()

                          && mob.position().distanceToSqr(

                        waypoint.position()

                ) <= waypoint.arrivalDistance()
                     * waypoint.arrivalDistance();

        /*
         * ========================================
         * 到着成功
         * ========================================
         */
        if (reached) {

            boolean isFinal =
                    waypoint.isFinalDestination();

            boolean wasExploring =

                    routeThinkingState

                            == RouteThinkingState.EXPLORING;

            boolean wasBacktracking =

                    routeThinkingState

                            == RouteThinkingState.BACKTRACKING;

            /*
             * 記憶する前に再訪問かどうか確認する。
             */
            boolean revisited =
                    waypointMemory.wasRecentlyReached(

                            mob.position()
                    );

            waypointMemory.rememberVisited(

                    waypoint.position(),

                    now
            );

            /*
             * 実際の地上座標だけを帰還用履歴に登録。
             */
            if (mob.onGround()) {

                waypointMemory.rememberReachedPoint(

                        mob.position(),

                        now
                );
            }

            log(

                    "WAYPOINT_ARRIVED"

                            + " Type=" + waypoint.type()

                            + " Position=" + mob.position()

                            + " Revisited=" + revisited

                            + " Remaining="
                            + (waypointRoute.size() - 1)

                            + " History="
                            + waypointMemory.getReachedPointCount()
            );

            routeExecutor.stop();

            waypointRoute.advance();

            waypointStarted = false;

            waypointAttemptStart = null;

            nextWaypointSearchTime = 0L;

            /*
             * ========================================
             * 後退完了
             * ========================================
             */
            if (wasBacktracking) {

                log(

                        "BACKTRACK_SUCCESS"

                                + " Position="
                                + mob.position()

                                + " OriginalDestination="
                                + resolvedDestination
                );

                backtrackDestination = null;

                explorationSteps = 0;

                planFailures = 0;

                /*
                 * 失敗区間の記憶は維持する。
                 */
                clearWaypointRoute();

                setRouteThinkingState(

                        RouteThinkingState.PLANNING
                );

                return StudentRouteStatus.SEARCHING;
            }

            /*
             * ========================================
             * 最終目的地への到着
             * ========================================
             */
            if (isFinal) {

                explorationSteps = 0;

                planFailures = 0;

                backtrackAttempts = 0;

                clearWaypointRoute();

                setRouteThinkingState(

                        RouteThinkingState.PLANNING
                );

                return StudentRouteStatus.ARRIVED;
            }

            /*
             * ========================================
             * 局所探索の評価
             * ========================================
             */
            if (wasExploring) {

                explorationSteps++;

                /*
                 * 何度も同じ地点へ戻る場合や、
                 * 完全経路がないまま移動し続ける場合。
                 */
                if (revisited

                        || explorationSteps
                        >= MAX_EXPLORATION_STEPS) {

                    log(

                            "EXPLORATION_STALLED"

                                    + " Position=" + mob.position()

                                    + " Steps=" + explorationSteps

                                    + " Revisited=" + revisited
                    );

                    return reflectOnRoute(now);
                }
            }

            /*
             * 完全な経路を実行している場合は、
             * 目的地から一時的に離れても正常。
             */
            if (routeThinkingState

                    == RouteThinkingState.EXECUTING) {

                planFailures = 0;
            }

            return StudentRouteStatus.SEARCHING;
        }

        /*
         * ========================================
         * 移動失敗の確認
         * ========================================
         */
        boolean failed =

                status == StudentRouteStatus.FAILED

                        || status == StudentRouteStatus.ARRIVED;

        /*
         * 事前に計画された特殊移動が
         * 実行できず終了した場合。
         */
        if (waypoint.plannedStep() != null

                && routeExecutor.getActiveStep() == null

                && (

                status == StudentRouteStatus.WAITING

                        || status == StudentRouteStatus.SEARCHING

                        || status == StudentRouteStatus.ARRIVED

        )) {

            failed = true;
        }

        if (!failed) {

            return status;
        }

        /*
         * ========================================
         * 失敗した移動区間の記憶
         * ========================================
         */
        Vec3 attemptStart =

                waypointAttemptStart != null

                        ? waypointAttemptStart

                        : mob.position();

        String method =

                switch (waypoint.type()) {

                    case JUMP_LANDING -> "JUMP";

                    case CLIMB_EXIT -> "CLIMB";

                    default ->

                            routeThinkingState

                                    == RouteThinkingState.BACKTRACKING

                                    ? "BACKTRACK"

                                    : "WALK";
                };

        waypointMemory.rememberFailedSegment(

                attemptStart,

                waypoint.position(),

                method,

                now
        );

        /*
         * 局所探索の失敗地点は従来の記憶にも残す。
         *
         * 完全経路のジャンプ失敗などでは、
         * 目的の足場そのものを一律禁止しない。
         */
        if (routeThinkingState

                == RouteThinkingState.EXPLORING) {

            waypointMemory.rememberFailed(

                    waypoint.position(),

                    now
            );
        }

        boolean wasBacktracking =

                routeThinkingState

                        == RouteThinkingState.BACKTRACKING;

        planFailures++;

        log(

                "WAYPOINT_FAILED"

                        + " Method=" + method

                        + " From=" + attemptStart

                        + " To=" + waypoint.position()

                        + " Failures=" + planFailures
        );

        routeExecutor.stop();

        clearWaypointRoute();

        waypointAttemptStart = null;

        backtrackDestination = null;

        /*
         * 後退にも失敗した場合は、
         * 連続して動き回らないよう再評価する。
         */
        if (wasBacktracking

                || planFailures >= MAX_PLAN_FAILURES) {

            return reflectOnRoute(now);
        }

        /*
         * まず同じ最終目的地への別経路を考える。
         */
        setRouteThinkingState(

                RouteThinkingState.PLANNING
        );

        nextWaypointSearchTime =

                now + WAYPOINT_RETRY_INTERVAL;

        return StudentRouteStatus.WAITING;
    }

    public boolean isMoving() {

        return routeExecutor.isMoving();
    }

    public boolean isPreciseWalking() {

        return routeExecutor.isPreciseWalking();
    }

    private boolean isFollowRequest() {

        return currentRequest != null

                && currentRequest.purpose()
                == StudentMovementPurpose.FOLLOW;
    }

    public boolean hasPendingFollowMarkers() {

        return isFollowRequest()

                && waypointMemory.hasFollowMarkers();
    }

    /*
     * プレイヤーが実際に立っている地点を記録する。
     */
    private void updateFollowMarkers(long now) {

        if (!isFollowRequest() || pendingStop) {

            return;
        }

        LivingEntity reference =
                currentRequest.referenceEntity();

        if (!isValidReference(reference)) {

            return;
        }

        /*
         * 飛行・騎乗・液体内の移動は、
         * 通常の地上追従経路には採用しない。
         */
        if (reference.isInLiquid()

                || reference.isPassenger()

                || reference.isNoGravity()) {

            resetFollowObservation();

            return;
        }

        if (reference instanceof net.minecraft.world.entity.player.Player player

                && player.getAbilities().flying) {

            resetFollowObservation();

            return;
        }

        boolean onGround =
                reference.onGround();

        boolean climbing =
                reference.onClimbable();

        /*
         * 状態変化を毎tick確認する。
         */
        boolean justLanded =

                onGround && !lastFollowOwnerOnGround;

        boolean justJumped =

                !onGround && lastFollowOwnerOnGround;

        boolean justStartedClimbing =

                climbing && !lastFollowOwnerClimbing;

        boolean justStoppedClimbing =

                !climbing && lastFollowOwnerClimbing;

        lastFollowOwnerOnGround = onGround;

        lastFollowOwnerClimbing = climbing;

        /*
         * ジャンプ開始・登攀開始時には、
         * 最後に立っていた安全な足場を記録。
         */
        if (justJumped || justStartedClimbing) {

            if (lastFollowGroundPosition != null) {

                addFollowMarker(

                        lastFollowGroundPosition,

                        now,

                        true
                );
            }
        }

        /*
         * 空中座標やはしごの途中そのものは、
         * まだ地上マーキングにはしない。
         */
        if (!onGround || climbing) {

            return;
        }

        BlockPos feet =
                StudentTerrainUtil.feetPos(

                        reference.position()
                );

        if (!mob.level().hasChunkAt(feet)) {

            return;
        }

        if (!StudentTerrainUtil.isStandable(

                mob.level(),

                feet

        )) {

            return;
        }

        Vec3 position =
                StudentTerrainUtil.centerOf(feet);

        /*
         * 今回の方式は通常のフルブロック上を対象とする。
         */
        if (Math.abs(reference.getY() - position.y) > 0.15D) {

            return;
        }

        if (!positionAllowed.test(position)) {

            return;
        }

        /*
         * 前回の安全な地上座標を毎tick保持する。
         *
         * マーキングを生成しないtickでも更新する。
         */
        lastFollowGroundPosition = position;

        Vec3 previous =
                waypointMemory.getLastRecordedPosition();

        boolean heightChanged =

                previous != null

                        && Math.abs(previous.y - position.y)
                        >= 0.9D;

        boolean force =

                previous == null

                        || justLanded

                        || justStoppedClimbing

                        || heightChanged;

        /*
         * 通常の歩行だけサンプリング間隔を適用する。
         *
         * 着地や登攀終了は間隔を無視する。
         */
        if (!force && now < nextFollowSampleTime) {

            return;
        }

        nextFollowSampleTime =
                now + FOLLOW_SAMPLE_INTERVAL;

        addFollowMarker(

                position,

                now,

                force
        );
    }

    private void addFollowMarker(

            Vec3 position,

            long now,

            boolean force

    ) {

        BlockPos feet =
                StudentTerrainUtil.feetPos(position);

        if (!mob.level().hasChunkAt(feet)

                || !StudentTerrainUtil.isStandable(
                mob.level(), feet
        )

                || !positionAllowed.test(position)) {

            return;
        }

        boolean recorded =
                waypointMemory.recordFollowMarker(

                        position,

                        now,

                        force
                );

        if (!recorded) {

            return;
        }

        var marker =
                waypointMemory.getLatestFollowMarker();

        if (marker == null) {

            return;
        }

        log(

                "FOLLOW_MARKER_ADDED"

                        + " Id=" + marker.id()

                        + " Position=" + marker.position()

                        + " Force=" + force

                        + " Pending="
                        + waypointMemory.getFollowMarkerCount()
        );

        /*
         * 既存の経路をここで破棄しない。
         */
        if (resolvedDestination == null) {

            nextThinkTime = 0L;
        }
    }

    private void resetFollowObservation() {

        lastFollowOwnerOnGround = false;

        lastFollowOwnerClimbing = false;

        lastFollowGroundPosition = null;

        nextFollowSampleTime = 0L;

        activeFollowMarkerId = -1L;
    }

    /*
     * マーキングへの実際の到着を判定。
     */
    private boolean hasReachedFollowMarker(
            Vec3 position
    ) {

        if (!mob.onGround()) {

            return false;
        }

        if (Math.abs(
                mob.getY() - position.y
        ) > FOLLOW_MARKER_VERTICAL_TOLERANCE) {

            return false;
        }

        return mob.position().distanceToSqr(position)

                <= FOLLOW_MARKER_ARRIVAL_DISTANCE
                * FOLLOW_MARKER_ARRIVAL_DISTANCE;
    }

    /*
     * 到達したマーキング以下をまとめて削除する。
     */
    private boolean consumeReachedFollowMarkers() {

        if (!isFollowRequest()

                || routeExecutor.isTerrainMoving()

                || routeExecutor.isPreciseWalking()

                || !mob.onGround()) {

            return false;
        }

        StudentWaypointMemory.FollowMarker reached = null;

        /*
         * 同じ地点を再び通った場合など、
         * 実際に到達している最新のポイントを採用。
         */
        for (var marker : waypointMemory.getFollowMarkers()) {

            if (hasReachedFollowMarker(
                    marker.position()
            )) {

                reached = marker;
            }
        }

        if (reached == null) {

            return false;
        }

        int removed =
                waypointMemory.consumeFollowMarkersThrough(
                        reached.id()
                );

        if (removed <= 0) {

            return false;
        }

        activeFollowMarkerId = -1L;




        log(

                "FOLLOW_MARKER_REACHED"

                        + " Id=" + reached.id()

                        + " Position=" + reached.position()

                        + " Removed=" + removed

                        + " Remaining="
                        + waypointMemory.getFollowMarkerCount()
        );


        /*
         * マーキングが消費されても、
         * 現在実行中の完全経路は可能な限り維持する。
         */
        if (hasCommittedRoute()

                && !waypointRoute.isEmpty()) {

            log(

                    "FOLLOW_MARKER_CONSUMED_KEEP_ROUTE"

                            + " RemainingWaypoints="
                            + waypointRoute.size()
            );

            return true;
        }

        /*
         * 古いマーキングへの移動は完了。
         * 次のマーキングへ移行する。
         */
        routeExecutor.stop();

        clearWaypointRoute();

        resolvedDestination = null;

        selectedCandidate = null;

        nextThinkTime = 0L;

        nextRetryTime = 0L;

        nextWaypointSearchTime = 0L;

        return true;
    }

    @Nullable
    private StudentWaypointMemory.FollowMarker selectFollowMarker(

            long now

    ) {

        var markers =
                waypointMemory.getFollowMarkers();

        if (markers.isEmpty()) {

            activeFollowMarkerId = -1L;

            return null;
        }

        /*
         * 一度選択したマーキングは、
         * 失敗が確認されるまで維持する。
         */
        for (var marker : markers) {

            if (marker.id() != activeFollowMarkerId) {

                continue;
            }

            if (!waypointMemory.isFailed(

                    marker.position(),

                    now

            ) && !memory.isFailedPosition(

                    marker.position(),

                    now

            )) {

                return marker;
            }

            break;
        }

        var first = markers.getFirst();

        boolean firstFailed =

                waypointMemory.isFailed(

                        first.position(),

                        now

                ) || memory.isFailedPosition(

                        first.position(),

                        now
                );

        /*
         * 先頭のマーキングが正常なら、
         * 従来どおり順番に移動する。
         */
        if (!firstFailed) {

            activeFollowMarkerId = first.id();

            return first;
        }

        /*
         * 先頭への移動に失敗した場合、
         * 後続の到達可能なポイントを検索する。
         */
        int checked = 0;

        for (int i = 1; i < markers.size(); i++) {

            var candidate = markers.get(i);

            if (waypointMemory.isFailed(

                    candidate.position(),

                    now

            ) || memory.isFailedPosition(

                    candidate.position(),

                    now

            )) {

                continue;
            }

            if (mob.position().distanceToSqr(

                    candidate.position()

            ) > 16.0D * 16.0D) {

                continue;
            }

            if (checked >= MAX_FOLLOW_SHORTCUT_CHECKS) {

                break;
            }

            checked++;

            if (!waypointPlanner.canReachFollowMarker(

                    mob,

                    candidate.position(),

                    positionAllowed

            )) {

                continue;
            }

            activeFollowMarkerId = candidate.id();

            log(

                    "FOLLOW_MARKER_SHORTCUT"

                            + " FromId=" + first.id()

                            + " ToId=" + candidate.id()

                            + " Destination="
                            + candidate.position()

                            + " Pending=" + markers.size()
            );

            /*
             * ここではマーキングを削除しない。
             * 実際に到着するまで全て維持する。
             */
            return candidate;
        }

        /*
         * 安全な近道がなければ、
         * 元のマーキングを維持する。
         */
        activeFollowMarkerId = first.id();

        return first;
    }

    @Nullable
    private StudentWaypointMemory.FollowMarker getActiveFollowMarker() {

        for (var marker : waypointMemory.getFollowMarkers()) {

            if (marker.id() == activeFollowMarkerId) {

                return marker;
            }
        }

        return waypointMemory.getNextFollowMarker();
    }


    private void setRouteThinkingState(

            RouteThinkingState next

    ) {

        if (routeThinkingState == next) {

            return;
        }

        RouteThinkingState previous =
                routeThinkingState;

        routeThinkingState = next;

        log(

                "ROUTE_THINKING"

                        + " From=" + previous

                        + " To=" + next

                        + " Exploration=" + explorationSteps

                        + " Failures=" + planFailures

                        + " Backtracks=" + backtrackAttempts
        );
    }

    public RouteThinkingState getRouteThinkingState() {

        return routeThinkingState;
    }

    private void resetRouteThinking() {

        explorationSteps = 0;

        planFailures = 0;

        backtrackAttempts = 0;

        nextReflectionTime = 0L;

        waypointAttemptStart = null;

        backtrackDestination = null;

        setRouteThinkingState(

                RouteThinkingState.PLANNING
        );
    }

    /*
     * 目的地までの具体的な経路が
     * 作成されているか確認する。
     */
    private boolean hasCommittedRoute() {

        if (!waypointRoute.isConfirmedRoute()) {

            return false;
        }

        /*
         * 逆算探索由来の経路を優先的に維持。
         */
        for (StudentWaypoint point :

                waypointRoute.getWaypoints()) {

            if (point.reason().startsWith("reverse_")

                    || point.reason()
                    .equals("remembered_reverse_route")) {

                return true;
            }
        }

        /*
         * 逆算経路の特殊移動部分を通過し、
         * 最後のWaypointだけが残った場合も維持する。
         */
        return routeThinkingState

                == RouteThinkingState.EXECUTING;
    }

    /*
     * 移動中の計画を保護する。
     */
    private boolean shouldPreserveFollowRoute() {

        return isFollowRequest()

                && !requestChanged

                && !pendingStop

                && (

                hasCommittedRoute()

                        || routeExecutor.isTerrainMoving()

                        || routeExecutor.isPreciseWalking()

                        || routeThinkingState
                        == RouteThinkingState.BACKTRACKING
        );
    }


    /*
     * 以前到達した地点から、
     * 安全に戻れる場所を検索する。
     */
    private boolean tryStartBacktracking(long now) {

        if (!mob.onGround()

                || routeExecutor.isTerrainMoving()

                || routeExecutor.isPreciseWalking()) {

            return false;
        }

        if (backtrackAttempts >= MAX_BACKTRACK_ATTEMPTS) {

            return false;
        }

        for (var point :

                waypointMemory.getBacktrackCandidates()) {

            Vec3 target = point.position();

            if (waypointMemory.isFailedSegment(

                    mob.position(),

                    target,

                    "BACKTRACK",

                    now

            )) {

                continue;
            }

            if (!waypointPlanner.canBacktrackTo(

                    mob,

                    target,

                    positionAllowed

            )) {

                continue;
            }

            backtrackAttempts++;

            routeExecutor.stop();

            clearWaypointRoute();

            backtrackDestination = target;

            waypointAttemptStart = mob.position();

            /*
             * resolvedDestinationは変更しない。
             *
             * 帰還は最終目的ではなく、
             * 元の目的を達成するための一時行動。
             */
            StudentWaypoint pointToReturn =
                    new StudentWaypoint(

                            target,

                            StudentWaypointType.DETOUR,

                            0.4D,

                            null,

                            "backtrack"
                    );

            waypointRoute.setRoute(

                    resolvedDestination,

                    List.of(pointToReturn)
            );

            waypointStarted = false;

            setRouteThinkingState(

                    RouteThinkingState.BACKTRACKING
            );

            log(

                    "BACKTRACK_START"

                            + " From=" + mob.position()

                            + " To=" + target

                            + " OriginalDestination="
                            + resolvedDestination

                            + " Attempt=" + backtrackAttempts
            );

            return true;
        }

        return false;
    }


    private void waitForRouteChange(

            long now,

            String reason

    ) {

        routeExecutor.stop();

        clearWaypointRoute();

        backtrackDestination = null;

        waypointAttemptStart = null;

        nextReflectionTime =

                now + REFLECTION_WAIT_TICKS;

        nextWaypointSearchTime = nextReflectionTime;

        setRouteThinkingState(

                RouteThinkingState.WAITING_FOR_CHANGE
        );

        log(

                "ROUTE_REFLECTION_WAIT"

                        + " Reason=" + reason

                        + " Destination="
                        + resolvedDestination

                        + " History="
                        + waypointMemory.getReachedPointCount()

                        + " FailedSegments="
                        + waypointMemory.getFailedSegmentCount()
        );
    }


    private StudentRouteStatus reflectOnRoute(

            long now

    ) {

        setRouteThinkingState(

                RouteThinkingState.REFLECTING
        );

        routeExecutor.stop();

        clearWaypointRoute();

        /*
         * 一定回数の再探索後、
         * 現在地からの解決が難しい場合は戻る。
         */
        if (tryStartBacktracking(now)) {

            return StudentRouteStatus.SEARCHING;
        }

        /*
         * 戻れる地点も存在しない場合、
         * 無意味に歩き続けない。
         */
        waitForRouteChange(

                now,

                "no_safe_alternative"
        );

        return StudentRouteStatus.WAITING;
    }

    public boolean startSimulationRoute(

            StudentMovementSimulation.Result simulationResult

    ) {

        ensureLevel();

        if (!canMove()

                || !mob.onGround()

                || routeExecutor.isTerrainMoving()

                || simulationRouteExecutor.isExecuting()) {

            return false;
        }

        if (simulationResult.steps().isEmpty()) {

            return false;
        }

        if (mob.position().distanceToSqr(

                simulationResult.origin()

        ) > 0.25D * 0.25D) {

            return false;
        }

        for (var step : simulationResult.steps()) {

            if (!positionAllowed.test(step.from())

                    || !positionAllowed.test(step.to())) {

                return false;
            }
        }

        routeExecutor.stop();

        clearWaypointRoute();

        /*
         * 通常の移動要求を解除し、
         * 仮想経路だけが生徒を制御する。
         */
        currentRequest = null;

        pendingStop = false;

        requestChanged = false;

        waitingForGround = false;

        resolvedDestination =
                simulationResult.destination();

        routeExecutor.setPositionAllowed(
                positionAllowed
        );

        routeExecutor.setTerrainPermissions(

                true,

                false,

                true
        );

        routeExecutor.setMovementMode(
                StudentMovementMode.WALK
        );

        lastSimulationTickTime =
                Long.MIN_VALUE;

        return simulationRouteExecutor.start(
                simulationResult
        );
    }

    public boolean isSimulationMoving() {

        return simulationRouteExecutor.isExecuting();
    }

    public StudentSimulationRouteExecutor.Status
    getSimulationStatus() {

        return simulationRouteExecutor.getStatus();
    }

    public StudentSimulationRouteExecutor.Status
    tickSimulationRoute() {

        ensureLevel();

        var previousStatus =
                simulationRouteExecutor.getStatus();

        /*
         * 終了済みの結果を上書きしない。
         */
        if (previousStatus

                != StudentSimulationRouteExecutor.Status.EXECUTING) {

            return previousStatus;
        }

        long now =
                mob.level().getGameTime();

        /*
         * 同じtickでの二重実行を禁止。
         */
        if (lastSimulationTickTime == now) {

            return simulationRouteExecutor.getStatus();
        }

        lastSimulationTickTime = now;

        /*
         * 通常のMovementBrain.tick()との
         * 二重更新も防止する。
         */
        boolean memoryAlreadyUpdated =
                lastTickTime == now;

        lastTickTime = now;

        if (!canMove()) {

            simulationRouteExecutor.fail(

                    "body_movement_locked"
            );

        } else {

            if (!memoryAlreadyUpdated) {

                memory.tick(

                        mob.level(),

                        mob.position(),

                        now
                );
            }

            simulationRouteExecutor.tick();
        }

        var status =
                simulationRouteExecutor.getStatus();

        StudentMovementResult.Status movementStatus =

                switch (status) {

                    case IDLE ->

                            StudentMovementResult.Status.IDLE;

                    case EXECUTING ->

                            routeExecutor.isTerrainMoving()

                                    ? StudentMovementResult.Status.TERRAIN_MOVING

                                    : StudentMovementResult.Status.MOVING;

                    case ARRIVED ->

                            StudentMovementResult.Status.ARRIVED;

                    case FAILED ->

                            StudentMovementResult.Status.FAILED;
                };

        result = new StudentMovementResult(

                movementStatus,

                StudentMovementPurpose.FOLLOW,

                resolvedDestination,

                getRemainingDistance(),

                "virtual_simulation_" + status.name()
        );

        /*
         * 特殊移動終了後の停止要求。
         */
        if (pendingStop

                && !routeExecutor.isTerrainMoving()

                && status
                == StudentSimulationRouteExecutor.Status.EXECUTING) {

            stopSimulationRoute();

            pendingStop = false;

            return simulationRouteExecutor.getStatus();
        }

        return status;
    }

    public int getSimulationStepIndex() {

        return simulationRouteExecutor.getCurrentIndex();
    }

    public void stopSimulationRoute() {

        simulationRouteExecutor.stop();

        lastSimulationTickTime =
                Long.MIN_VALUE;

        if (currentRequest == null) {

            resolvedDestination = null;

            result = StudentMovementResult.idle();
        }
    }


    private void log(String message) {

        StudentAiDebug.log(

                StudentAiDebug.MOVEMENT_BRAIN,

                "[MOVEMENT-BRAIN] "

                        + mob.getName().getString()

                        + " "

                        + message
        );
    }
}