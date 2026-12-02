package com.licht_meilleur.blue_student.ai.movement.brain;

import com.licht_meilleur.blue_student.ai.action.StudentRouteExecutor;

import com.licht_meilleur.blue_student.ai.brain.StudentMovementMode;

import com.licht_meilleur.blue_student.ai.debug.StudentAiDebug;

import com.licht_meilleur.blue_student.ai.movement.StudentSprintController;
import com.licht_meilleur.blue_student.ai.movement.route.StudentRouteStatus;
import com.licht_meilleur.blue_student.ai.movement.strategy.StudentMovementCandidate;
import com.licht_meilleur.blue_student.ai.movement.strategy.StudentMovementContext;
import com.licht_meilleur.blue_student.ai.movement.strategy.StudentMovementStrategyRegistry;
import com.licht_meilleur.blue_student.ai.movement.terrain.StudentTerrainUtil;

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

    @Nullable
    private StudentMovementCandidate selectedCandidate;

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

    public StudentMovementBrain(PathfinderMob mob) {

        this.mob = mob;

        this.memory =
                new StudentMovementMemory();

        this.routeExecutor =
                new StudentRouteExecutor(mob);

        this.routeExecutor.setMovementMemory(memory);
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
         * 特殊地形移動を優先して完了させる。
         */
        if (routeExecutor.isTerrainMoving()) {

            StudentRouteStatus routeStatus =
                    routeExecutor.tick();

            result = createResult(routeStatus);

            if (!routeExecutor.isTerrainMoving()) {

                if (pendingStop) {

                    stopImmediately();

                } else if (requestChanged) {

                    routeExecutor.stop();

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
         * 通常移動中の落下など。
         *
         * 空中から新しい経路を開始しない。
         */
        if (!mob.onGround()) {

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
         * 目的が既に達成されているか。
         */
        if (isPurposeSatisfied(currentRequest)) {

            routeExecutor.stop();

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
        boolean movingReference =

                currentRequest.purpose()
                        == StudentMovementPurpose.FOLLOW

                        || currentRequest.purpose()
                        == StudentMovementPurpose.APPROACH;

        boolean shouldResolveDestination =

                resolvedDestination == null

                        || requestChanged

                        || (

                        now >= nextThinkTime

                                && currentRequest.destination() == null

                                && (

                                movingReference

                                        || routeExecutor.hasFailed()

                                        || routeExecutor.hasArrived()

                        )
                );

        if (shouldResolveDestination) {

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

        /*
         * 以前の経路が失敗した場合は、
         * 再探索を許可する。
         */
        if (routeExecutor.hasFailed()) {

            routeExecutor.requestReplan();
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

        routeExecutor.moveTo(

                resolvedDestination,

                speed,

                getArrivalDistance(currentRequest)
        );

        StudentRouteStatus routeStatus =
                routeExecutor.tick();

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

            case FOLLOW, APPROACH ->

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

    /*
     * 対象へ近づく目的地。
     */
    @Nullable
    private Vec3 findApproachDestination(

            LivingEntity reference,

            double preferredDistance,

            long now

    ) {

        Vec3 direction =
                horizontalDirection(

                        mob.position().subtract(
                                reference.position()
                        )
                );

        if (direction.lengthSqr() < 0.0001D) {

            direction = new Vec3(
                    0.0D,
                    0.0D,
                    1.0D
            );
        }

        Vec3 desired =
                reference.position().add(

                        direction.scale(
                                Math.max(
                                        0.5D,
                                        preferredDistance * 0.7D
                                )
                        )
                );

        return findStandableNear(

                desired,

                now
        );
    }

    /*
     * 対象から離れる目的地。
     *
     * 今回は基本的な距離確保のみ。
     * 戦闘時の本格的な逃走評価は後で統合する。
     */
    @Nullable
    private Vec3 findRetreatDestination(

            LivingEntity reference,

            double preferredDistance,

            long now

    ) {

        Vec3 away =
                horizontalDirection(

                        mob.position().subtract(
                                reference.position()
                        )
                );

        if (away.lengthSqr() < 0.0001D) {

            away = new Vec3(
                    0.0D,
                    0.0D,
                    1.0D
            );
        }

        Vec3 best = null;

        double bestScore =
                Double.NEGATIVE_INFINITY;

        double currentDistance =
                mob.distanceTo(reference);

        double retreatDistance =
                Math.max(

                        3.0D,

                        preferredDistance
                                - currentDistance
                                + 1.5D
                );

        retreatDistance =
                Math.min(
                        15.0D,
                        retreatDistance
                );

        double[] angles = {

                0.0D,

                -30.0D,

                30.0D,

                -60.0D,

                60.0D,

                -90.0D,

                90.0D
        };

        for (double angle : angles) {

            Vec3 direction =
                    rotateHorizontal(
                            away,
                            angle
                    );

            Vec3 desired =
                    mob.position().add(

                            direction.scale(
                                    retreatDistance
                            )
                    );

            Vec3 candidate =
                    findStandableNear(
                            desired,
                            now
                    );

            if (candidate == null) {

                continue;
            }

            double enemyDistance =
                    candidate.distanceTo(
                            reference.position()
                    );

            double gain =
                    enemyDistance - currentDistance;

            if (gain < 1.0D) {

                continue;
            }

            double score =

                    gain * 4.0D

                            - Math.abs(angle) * 0.03D

                            - memory.getPositionPenalty(
                            candidate,
                            now
                    );

            if (enemyDistance >= preferredDistance) {

                score += 10.0D;
            }

            if (score > bestScore) {

                bestScore = score;

                best = candidate;
            }
        }

        return best;
    }

    /*
     * 指定位置付近に立てる場所を探索する。
     */
    @Nullable
    private Vec3 findStandableNear(

            Vec3 desired,

            long now

    ) {

        BlockPos base =
                BlockPos.containing(desired);

        Vec3 best = null;

        double bestScore =
                Double.POSITIVE_INFINITY;

        int[] heights = {

                0,

                1,

                -1,

                2,

                -2
        };

        for (int dx = -2; dx <= 2; dx++) {

            for (int dz = -2; dz <= 2; dz++) {

                for (int dy : heights) {

                    BlockPos feet =
                            base.offset(
                                    dx,
                                    dy,
                                    dz
                            );

                    if (!mob.level().hasChunkAt(feet)) {

                        continue;
                    }

                    if (!StudentTerrainUtil.isStandable(

                            mob.level(),

                            feet

                    )) {

                        continue;
                    }

                    Vec3 position =
                            StudentTerrainUtil.centerOf(
                                    feet
                            );

                    if (!positionAllowed.test(position)) {

                        continue;
                    }

                    if (memory.isFailedPosition(
                            position,
                            now
                    )) {

                        continue;
                    }

                    /*
                     * 生徒の身体が収まるか。
                     */
                    if (!mob.level().noCollision(

                            mob,

                            mob.getBoundingBox().move(

                                    position.subtract(
                                            mob.position()
                                    )
                            )

                    )) {

                        continue;
                    }

                    /*
                     * 危険な足場を除外する。
                     */
                    var floor = mob.level()
                            .getBlockState(feet.below());

                    if (floor.is(
                            net.minecraft.world.level.block.Blocks.MAGMA_BLOCK
                    )

                            || floor.is(
                            net.minecraft.world.level.block.Blocks.CACTUS
                    )

                            || floor.is(
                            net.minecraft.world.level.block.Blocks.CAMPFIRE
                    )

                            || floor.is(
                            net.minecraft.world.level.block.Blocks.SOUL_CAMPFIRE
                    )) {

                        continue;
                    }

                    double score =

                            position.distanceToSqr(desired)

                                    + memory.getPositionPenalty(

                                    position,

                                    now
                            );

                    if (score < bestScore) {

                        bestScore = score;

                        best = position;
                    }
                }
            }
        }

        return best;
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

        routeExecutor.stop();

        currentRequest = null;

        resolvedDestination = null;

        nextThinkTime = 0L;

        nextRetryTime = 0L;

        pendingStop = false;

        requestChanged = false;

        positionAllowed =
                position -> true;

        movementCandidates = List.of();

        selectedCandidate = null;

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

    public boolean isMoving() {

        return routeExecutor.isMoving();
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

    private Vec3 horizontalDirection(Vec3 direction) {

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