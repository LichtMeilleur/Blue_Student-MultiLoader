package com.licht_meilleur.blue_student.ai_archive.movement.action;

import com.licht_meilleur.blue_student.ai.movement.StudentMovementMode;
import com.licht_meilleur.blue_student.ai_archive.debug.StudentAiDebug;

import com.licht_meilleur.blue_student.ai_archive.movement.StudentMovementMemory;
import com.licht_meilleur.blue_student.ai_archive.movement.layer.StudentLayerNavigation;
import com.licht_meilleur.blue_student.ai_archive.movement.route.*;

import com.licht_meilleur.blue_student.ai_archive.movement.route.*;
import com.licht_meilleur.blue_student.ai_archive.movement.terrain.StudentTerrainAction;
import com.licht_meilleur.blue_student.ai_archive.movement.terrain.StudentTerrainDecision;
import com.licht_meilleur.blue_student.ai_archive.movement.terrain.StudentTerrainMonitor;
import com.licht_meilleur.blue_student.ai_archive.movement.tactical.StudentFacingController;

import com.licht_meilleur.blue_student.ai_archive.movement.terrain.StudentTerrainUtil;
import com.licht_meilleur.blue_student.ai.terrain.jump.StudentJumpPlanner;
import com.licht_meilleur.blue_student.ai.terrain.jump.StudentJumpProfile;
import com.licht_meilleur.blue_student.ai.terrain.jump.StudentJumpTrajectory;
import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;
import com.licht_meilleur.blue_student.entity.HoshinoEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

public final class StudentRouteExecutor {

    private static final int SEARCH_INTERVAL = 10;

    private static final int FAILURE_WAIT = 30;

    private static final int STALL_TIMEOUT = 30;

    private static final int FAILED_POSITION_MEMORY = 100;

    private static final int MAX_CONSECUTIVE_FAILURES = 3;

    private static final double MIN_PROGRESS = 0.25D;

    private static final double STEP_ARRIVAL_DISTANCE = 0.8D;

    private final PathfinderMob mob;

    private final StudentRoutePlanner planner;

    private final StudentTerrainExecutor terrainExecutor;

    private StudentRouteStatus status =
            StudentRouteStatus.IDLE;

    @Nullable
    private Vec3 destination;

    @Nullable
    private StudentRouteStep activeStep;

    @Nullable
    private Vec3 progressPosition;

    private long nextSearchTime;

    private long lastProgressTime;

    private int consecutiveFailures;

    private double speed = 1.0D;

    private double arrivalDistance = 1.0D;

    /*
     * 一時的に到達失敗地点を記憶。
     */
    private final Map<BlockPos, Long> failedPositions =
            new HashMap<>();

    private Predicate<Vec3> positionAllowed =
            position -> true;


    @Nullable
    private StudentMovementMemory movementMemory;

    @Nullable
    private Vec3 stepStartPosition;

    private StudentMovementMode requestedMovementMode =
            StudentMovementMode.RUN;


    private final StudentTerrainMonitor terrainMonitor =
            new StudentTerrainMonitor();

    private boolean allowJump = true;

    private boolean allowClimb = true;

    private boolean allowDrop = true;

    private final StudentLayerNavigation layerNavigation;

    public StudentRouteExecutor(PathfinderMob mob) {

        this.mob = mob;

        this.planner =
                new StudentRoutePlanner();

        this.terrainExecutor =
                new StudentTerrainExecutor(mob);

        this.layerNavigation =
                new StudentLayerNavigation(mob);
    }

    /*
     * 新しい移動目的地を設定。
     *
     * 同じ目的地が毎tick渡されても
     * 現在の移動を初期化しない。
     */
    public void moveTo(

            Vec3 destination,

            double speed,

            double arrivalDistance

    ) {

        this.speed = speed;

        /*
         * 移動中にスプリントのスタミナが切れた場合も、
         * 経路を破棄せず速度だけ変更する。
         */
        if (activeStep != null

                && activeStep.action()
                == StudentRouteAction.NAVIGATE) {

            mob.getNavigation().setSpeedModifier(speed);
        }

        this.arrivalDistance =
                Math.max(
                        0.1D,
                        arrivalDistance
                );

        boolean changed =

                this.destination == null

                        || this.destination.distanceToSqr(
                        destination
                ) > 0.25D;

        if (!changed) {

            return;
        }

        this.destination = destination;

        consecutiveFailures = 0;

        failedPositions.clear();

        /*
         * 特殊移動中は中断しない。
         *
         * 着地・登攀終了後に新しい目的地へ向かう。
         */
        if (terrainExecutor.isActive()) {

            log("DESTINATION_CHANGED_DURING_TERRAIN");

            return;
        }

        stopCurrentStep();

        nextSearchTime = 0L;

        status = StudentRouteStatus.SEARCHING;

        log("DESTINATION " + destination);
    }

    public void setPositionAllowed(
            Predicate<Vec3> positionAllowed
    ) {

        this.positionAllowed = positionAllowed;
    }

    /*
     * Goalから毎tick実行する。
     */
    public StudentRouteStatus tick() {

        if (destination == null) {

            return status;
        }

        long now =
                mob.level().getGameTime();

        failedPositions.entrySet().removeIf(
                entry -> entry.getValue() <= now
        );

        /*
         * 特殊移動を最優先。
         *
         * Navigationが停止していても
         * 失敗とは判断しない。
         */
        if (terrainExecutor.isActive()) {

            status =
                    StudentRouteStatus.TERRAIN_MOVEMENT;

            terrainExecutor.tick(speed);

            StudentFacingController.faceMovement(mob);

            if (!terrainExecutor.isActive()) {

                finishTerrainStep(now);
            }

            return status;
        }

        /*
         * 空中では新しい移動を開始しない。
         */
        if (!mob.onGround()) {

            status =
                    StudentRouteStatus.WAITING;

            return status;
        }

        /*
         * 精密歩行中は通常Navigationを実行しない。
         */
        if (layerNavigation.isActive()) {

            tickLayerNavigation(now);

            return status;
        }

        /*
         * はしごへの接近中は、
         * 距離だけでは到着と判定しない。
         */
        boolean approachingClimb =

                activeStep != null

                        && "climb_approach".equals(
                        activeStep.reason()
                );

        boolean reachedDestination =

                approachingClimb

                        ? StudentClimbRouteFinder.canStartClimbing(

                        mob,

                        destination
                )

                        : hasReached(

                        destination,

                        arrivalDistance
                );

        if (reachedDestination) {

            stopCurrentStep();

            status = StudentRouteStatus.ARRIVED;

            return status;
        }

        /*
         * 失敗後は再探索を繰り返さず、
         * 新しい指示を待つ。
         */
        if (status == StudentRouteStatus.FAILED) {

            return status;
        }

        /*
         * 通常経路で移動中。
         */
        if (activeStep != null

                && activeStep.action()
                == StudentRouteAction.NAVIGATE) {

            tickNavigation(now);

            return status;
        }

        if (now < nextSearchTime) {

            status =
                    StudentRouteStatus.WAITING;

            return status;
        }

        /*
         * 次に実行する経路を探索。
         */
        status =
                StudentRouteStatus.SEARCHING;

        StudentRouteStep step =
                planner.plan(

                        mob,

                        destination,

                        positionAllowed
                );

        if (step.action()
                == StudentRouteAction.BLOCKED) {

            failStep(
                    now,
                    step.reason()
            );

            return status;
        }

        /*
         * 同じ失敗地点への連続移動を抑制。
         */
        BlockPos stepPosition =
                BlockPos.containing(
                        step.destination()
                );

        if (failedPositions.containsKey(
                stepPosition
        )) {

            failStep(
                    now,
                    "recently_failed_position"
            );

            return status;
        }

        startStep(step, now);

        return status;
    }

    private void startStep(

            StudentRouteStep step,

            long now

    ) {

        activeStep = step;

        stepStartPosition =
                mob.position();

        progressPosition =
                mob.position();

        lastProgressTime = now;

        releaseGuard();

        applyMovementMode(
                requestedMovementMode
        );


        setMovementMode(
                StudentMovementMode.RUN
        );

        if (step.action()
                == StudentRouteAction.NAVIGATE) {


            if (step.path() == null) {

                failStep(
                        now,
                        "missing_navigation_path"
                );

                return;
            }

            boolean started =
                    mob.getNavigation().moveTo(

                            step.path(),

                            speed
                    );

            if (!started) {

                failStep(
                        now,
                        "navigation_start_failed"
                );

                return;
            }

            status =
                    StudentRouteStatus.NAVIGATING;

            /*
             * 経路開始直後にも前方の安全性を確認。
             */
            if (checkTerrainDuringNavigation(now)) {

                return;
            }

        } else if (step.isTerrainAction()) {

            mob.getNavigation().stop();

            if (step.terrainDecision() == null) {

                failStep(
                        now,
                        "missing_terrain_decision"
                );

                return;
            }

            boolean started =
                    terrainExecutor.start(

                            step.terrainDecision(),

                            speed
                    );

            if (!started) {

                failStep(
                        now,
                        "terrain_start_failed"
                );

                return;
            }

            status =
                    StudentRouteStatus.TERRAIN_MOVEMENT;

        } else {

            failStep(
                    now,
                    "unsupported_route_action"
            );

            return;
        }

        log(

                "START"

                        + " Action=" + step.action()

                        + " Reason=" + step.reason()

                        + " Origin=" + mob.position()

                        + " StepDestination="
                        + step.destination()

                        + " FinalDestination="
                        + destination
        );
    }

    /*
     * Navigationの実行を監視。
     */
    private void tickNavigation(long now) {

        if (activeStep == null) {

            return;
        }

        /*
         * はしごの根元へ向かう経路か。
         */
        boolean climbApproach =

                "climb_approach".equals(
                        activeStep.reason()
                );

        boolean finalStep =

                destination != null

                        && activeStep.destination()
                        .distanceToSqr(destination)
                        < 0.01D;

        /*
         * 登攀開始地点への接近は、
         * 実際に登攀可能な位置まで行う。
         */
        if (climbApproach) {

            if (StudentClimbRouteFinder.canStartClimbing(

                    mob,

                    activeStep.destination()

            )) {

                completeStep(now);

                return;
            }

        } else {

            double stepArrivalDistance =

                    finalStep

                            ? arrivalDistance

                            : 0.35D;

            if (hasReached(

                    activeStep.destination(),

                    stepArrivalDistance

            )) {

                completeStep(now);

                return;
            }
        }

        /*
         * 移動中の地形安全確認。
         */
        if (checkTerrainDuringNavigation(now)) {

            return;
        }

        /*
         * Navigationが終了した場合。
         */
        if (mob.getNavigation().isDone()) {

            /*
             * はしごの接近経路では、
             * 単純な距離だけで到着と判断しない。
             */
            if (climbApproach) {

                failStep(

                        now,

                        "climb_approach_ended"
                );

                return;
            }

            if (!finalStep

                    && hasReached(

                    activeStep.destination(),

                    0.85D

            )) {

                completeStep(now);

                return;
            }

            failStep(

                    now,

                    "navigation_ended"
            );

            return;
        }

        /*
         * 移動進捗の確認。
         */
        if (progressPosition == null

                || mob.position().distanceToSqr(
                progressPosition
        ) >= MIN_PROGRESS * MIN_PROGRESS) {

            progressPosition =
                    mob.position();

            lastProgressTime = now;
        }

        if (now - lastProgressTime
                >= STALL_TIMEOUT) {

            failStep(

                    now,

                    "navigation_stalled"
            );

            return;
        }

        status =
                StudentRouteStatus.NAVIGATING;

        StudentFacingController.faceMovement(mob);
    }

    /*
     * 特殊移動終了時。
     *
     * TerrainExecutorが終了しただけでは
     * 成功とは限らないので、座標も確認する。
     */
    private void finishTerrainStep(long now) {

        if (activeStep == null) {

            failStep(
                    now,
                    "missing_active_step"
            );

            return;
        }

        if (mob.onGround()

                && hasReached(

                activeStep.destination(),

                STEP_ARRIVAL_DISTANCE

        )) {

            completeStep(now);

            return;
        }

        failStep(

                now,

                "terrain_unexpected_landing"
        );
    }

    private void completeStep(long now) {

        if (movementMemory != null

                && activeStep != null) {

            movementMemory.rememberVisited(

                    mob.position(),

                    now
            );

            /*
             * 特殊移動に成功したことを記憶。
             */
            if (activeStep.isTerrainAction()

                    && stepStartPosition != null) {

                movementMemory.rememberTerrain(

                        stepStartPosition,

                        activeStep.destination(),

                        activeStep.action(),

                        true,

                        now
                );
            }
        }

        log(

                "STEP_COMPLETED"

                        + " Action="
                        + (
                        activeStep == null

                                ? "unknown"

                                : activeStep.action()
                )

                        + " Position="
                        + mob.position()
        );

        stopCurrentStep();

        consecutiveFailures = 0;

        nextSearchTime = now + 2;

        status =
                StudentRouteStatus.SEARCHING;
    }

    private void failStep(

            long now,

            String reason

    ) {

        if (activeStep != null) {

            failedPositions.put(

                    BlockPos.containing(
                            activeStep.destination()
                    ),

                    now + FAILED_POSITION_MEMORY
            );

            /*
             * 移動思考の共有記憶にも保存。
             */
            if (movementMemory != null) {

                movementMemory.rememberFailure(

                        activeStep.destination(),

                        now
                );

                if (activeStep.isTerrainAction()

                        && stepStartPosition != null) {

                    movementMemory.rememberTerrain(

                            stepStartPosition,

                            activeStep.destination(),

                            activeStep.action(),

                            false,

                            now
                    );
                }
            }
        }

        consecutiveFailures++;

        log(

                "FAILED"

                        + " Reason=" + reason

                        + " Position=" + mob.position()

                        + " ConsecutiveFailures="
                        + consecutiveFailures
        );

        stopCurrentStep();

        nextSearchTime =
                now + FAILURE_WAIT;

        if (consecutiveFailures
                >= MAX_CONSECUTIVE_FAILURES) {

            status =
                    StudentRouteStatus.FAILED;

            log("ROUTE_FAILED");

        } else {

            status =
                    StudentRouteStatus.WAITING;
        }
    }

    private boolean hasReached(

            Vec3 position,

            double distance

    ) {

        return mob.position().distanceToSqr(
                position
        ) <= distance * distance;
    }

    private void stopCurrentStep() {

        if (terrainExecutor.isActive()) {

            terrainExecutor.stop();
        }

        layerNavigation.stop();

        activeStep = null;

        progressPosition = null;

        stepStartPosition = null;

        mob.getNavigation().stop();

        mob.getMoveControl().setWait();

        mob.setSpeed(0.0F);

        mob.xxa = 0.0F;

        mob.yya = 0.0F;

        mob.zza = 0.0F;

        /*
         * 接地しているときだけ慣性を停止。
         */
        if (mob.onGround()) {

            Vec3 velocity =
                    mob.getDeltaMovement();

            mob.setDeltaMovement(

                    0.0D,

                    Math.min(
                            velocity.y,
                            0.0D
                    ),

                    0.0D
            );
        }

        applyMovementMode(
                StudentMovementMode.IDLE
        );
    }

    private void releaseGuard() {

        if (mob instanceof HoshinoEntity hoshino) {

            hoshino.releaseGuardForMovement();
        }
    }

    private void applyMovementMode(
            StudentMovementMode mode
    ) {

        if (mob instanceof AbstractStudentEntity se) {

            se.setCombatMovementMode(mode);
        }
    }

    public void stop() {

        stopCurrentStep();

        destination = null;

        failedPositions.clear();

        consecutiveFailures = 0;

        nextSearchTime = 0L;

        status =
                StudentRouteStatus.IDLE;
    }

    public boolean isMoving() {

        return terrainExecutor.isActive()

                || status
                == StudentRouteStatus.NAVIGATING;
    }

    public boolean isTerrainMoving() {

        return terrainExecutor.isActive();
    }

    public boolean hasArrived() {

        return status
                == StudentRouteStatus.ARRIVED;
    }

    public boolean hasFailed() {

        return status
                == StudentRouteStatus.FAILED;
    }

    public StudentRouteStatus getStatus() {

        return status;
    }

    @Nullable
    public Vec3 getDestination() {

        return destination;
    }

    @Nullable
    public StudentRouteStep getActiveStep() {

        return activeStep;
    }

    /*
     * 明示的に再探索を要求する。
     */
    public void requestReplan() {

        if (terrainExecutor.isActive()) {

            return;
        }

        stopCurrentStep();

        consecutiveFailures = 0;

        nextSearchTime = 0L;

        status =
                StudentRouteStatus.SEARCHING;
    }

    public void setMovementMemory(
            StudentMovementMemory memory
    ) {

        this.movementMemory = memory;

        planner.setMovementMemory(memory);
    }

    public void setTerrainPermissions(

            boolean allowJump,

            boolean allowClimb,

            boolean allowDrop

    ) {

        this.allowJump = allowJump;

        this.allowClimb = allowClimb;

        this.allowDrop = allowDrop;

        planner.setTerrainPermissions(

                allowJump,

                allowClimb,

                allowDrop
        );
    }

    public void setMovementMode(
            StudentMovementMode mode
    ) {

        requestedMovementMode = mode;

        if (layerNavigation.isActive()) {

            applyMovementMode(
                    StudentMovementMode.WALK
            );

            return;
        }

        if (isMoving()) {

            applyMovementMode(mode);
        }
    }

    private Vec3 getNavigationDirection() {

        Path path =
                mob.getNavigation().getPath();

        if (path == null || path.isDone()) {
            return Vec3.ZERO;
        }

        BlockPos current =
                mob.blockPosition();

        int startIndex =
                path.getNextNodeIndex();

        /*
         * 現在立っている地点ではなく、
         * これから進む経路ノードを確認する。
         */
        for (int index = startIndex;
             index < path.getNodeCount();
             index++) {

            Node node = path.getNode(index);

            /*
             * 現在のブロック中心へ戻る方向を
             * 進行方向として使用しない。
             */
            if (node.x == current.getX()
                    && node.z == current.getZ()) {

                continue;
            }

            Vec3 nextPosition = new Vec3(
                    node.x + 0.5D,
                    node.y,
                    node.z + 0.5D
            );

            Vec3 difference =
                    nextPosition.subtract(
                            mob.position()
                    );

            Vec3 horizontal = new Vec3(
                    difference.x,
                    0.0D,
                    difference.z
            );

            if (horizontal.lengthSqr() <= 0.01D) {
                continue;
            }

            return horizontal.normalize();
        }

        /*
         * 進行方向を確定できない場合は、
         * 慣性や着地直後の速度から推測しない。
         */
        return Vec3.ZERO;
    }

    /*
     * 通常移動中に危険地形を監視する。
     *
     * true:
     * 通常経路を中断した。
     *
     * false:
     * 通常経路を継続できる。
     */
    private boolean checkTerrainDuringNavigation(long now) {

        Vec3 direction =
                getNavigationDirection();

        if (direction.lengthSqr() < 1.0E-6D) {

            return false;
        }

        StudentTerrainDecision decision =
                terrainMonitor.inspect(

                        mob,

                        direction
                );

        if (decision == null) {

            return false;
        }

        /*
         * はしごが壁の向こう側にある場合は、
         * 直接登攀へ切り替えない。
         */
        if (decision.action() == StudentTerrainAction.CLIMB

                && !StudentClimbRouteFinder.canStartClimbing(
                mob,
                decision.actionStart()
        )) {

            if (tryLayerNavigation(now, true)) {

                return true;
            }

            failStep(
                    now,
                    "climb_base_not_reachable"
            );

            return true;
        }

        log(

                "TERRAIN_DETECTED"

                        + " Action=" + decision.action()

                        + " Reason=" + decision.reason()

                        + " Position=" + mob.position()

                        + " Target=" + decision.target()
        );

        /*
         * 危険地形を認識したが通過できない場合。
         */
        if (decision.action() == StudentTerrainAction.BLOCKED) {

            /*
             * 第1案：
             * 通常Navigationでは安全に進めない。
             *
             * 第2案：
             * 同一高度の地続き経路を精密歩行で進む。
             */
            if (tryLayerNavigation(now, true)) {

                return true;
            }

            /*
             * 第2案も成立しなかった場合のみ失敗。
             */
            failStep(
                    now,
                    "terrain_monitor_blocked"
            );

            return true;
        }

        boolean permitted =
                switch (decision.action()) {

                    case JUMP -> allowJump;

                    case CLIMB -> allowClimb;

                    case DROP -> allowDrop;

                    default -> false;
                };

        if (!permitted

                || !positionAllowed.test(
                decision.target()
        )

                || (decision.actionStart() != null

                && !positionAllowed.test(
                decision.actionStart()
        ))) {

            stopCurrentStep();

            failStep(
                    now,
                    "terrain_action_not_allowed"
            );

            return true;
        }

        /*
         * 以前失敗した特殊移動を繰り返さない。
         */
        if (movementMemory != null

                && movementMemory.isFailedPosition(

                decision.target(),

                now

        )) {

            stopCurrentStep();

            failStep(
                    now,
                    "terrain_recently_failed"
            );

            return true;
        }

        /*
         * 通常経路を停止し、
         * 慣性も消去してから特殊移動へ切り替える。
         */
        stopCurrentStep();

        StudentRouteStep terrainStep =
                StudentRouteStep.terrain(decision);

        startStep(
                terrainStep,
                now
        );

        return true;
    }

    /*
     * WaypointPlannerが選択した移動行動を実行する。
     */
    public StudentRouteStatus startPreparedWaypoint(

            StudentRouteStep step,

            double speed,

            double arrivalDistance

    ) {

        if (terrainExecutor.isActive()) {

            return status;
        }

        stopCurrentStep();

        this.destination =
                step.destination();

        this.speed = speed;

        this.arrivalDistance =
                Math.max(0.1D, arrivalDistance);

        consecutiveFailures = 0;

        nextSearchTime = 0L;

        long now =
                mob.level().getGameTime();

        /*
         * 登攀開始直前にも到達条件を再確認。
         */
        if (step.action() == StudentRouteAction.CLIMB) {

            if (step.terrainDecision() == null

                    || !StudentClimbRouteFinder.canStartClimbing(

                    mob,

                    step.terrainDecision().actionStart()

            )) {

                failStep(

                        now,

                        "prepared_climb_base_unreachable"
                );

                return status;
            }
        }

        if (step.action() == StudentRouteAction.JUMP

                && !allowJump) {

            failStep(now, "prepared_jump_not_allowed");

            return status;
        }

        if (step.action() == StudentRouteAction.CLIMB

                && !allowClimb) {

            failStep(now, "prepared_climb_not_allowed");

            return status;
        }

        if (step.action() == StudentRouteAction.DROP

                && !allowDrop) {

            failStep(now, "prepared_drop_not_allowed");

            return status;
        }

        if (!positionAllowed.test(step.destination())) {

            failStep(now, "prepared_destination_not_allowed");

            return status;
        }

        startStep(step, now);

        return status;
    }

    public boolean isPreciseWalking() {

        return layerNavigation.isActive();
    }

    private boolean tryLayerNavigation(
            long now,
            boolean force
    ) {

        if (!(mob instanceof AbstractStudentEntity student)) {
            return false;
        }

        /*
         * シロコだけで先行テスト。
         */
        if (!"shiroko".equals(
                student.getStudentId().asString()
        )) {
            return false;
        }

        if (activeStep == null
                || terrainExecutor.isActive()
                || !mob.onGround()) {

            return false;
        }

        /*
         * 登攀開始地点への接近は、
         * 既存の登攀用経路を優先する。
         */
        if ("climb_approach".equals(
                activeStep.reason()
        )) {

            return false;
        }

        /*
         * 通常の歩行経路だけを対象にする。
         */
        if (activeStep.action()
                != StudentRouteAction.NAVIGATE) {

            return false;
        }

        Vec3 target =
                activeStep.destination();

        if (!layerNavigation.tryStart(
                target,
                positionAllowed,
                force
        )) {
            return false;
        }

        mob.getNavigation().stop();

        mob.getMoveControl().setWait();

        mob.setDeltaMovement(
                0.0D,
                mob.getDeltaMovement().y,
                0.0D
        );

        progressPosition = mob.position();

        lastProgressTime = now;

        applyMovementMode(
                StudentMovementMode.WALK
        );

        status = StudentRouteStatus.NAVIGATING;

        log(
                "LAYER_NAVIGATION_SELECTED"
                        + " Target=" + target
                        + " Forced=" + force
        );

        return true;
    }

    private void tickLayerNavigation(long now) {

        if (activeStep == null) {

            layerNavigation.stop();

            status = StudentRouteStatus.SEARCHING;

            return;
        }

        setMovementMode(StudentMovementMode.WALK);

        StudentLayerNavigation.Status layerStatus =
                layerNavigation.tick(positionAllowed);

        switch (layerStatus) {

            case MOVING -> {

                status = StudentRouteStatus.NAVIGATING;
            }

            case ARRIVED -> {

                boolean climbApproach =
                        "climb_approach".equals(
                                activeStep.reason()
                        );

                /*
                 * はしごへの接近経路は、
                 * 登攀開始条件も確認する。
                 */
                if (climbApproach

                        && !StudentClimbRouteFinder.canStartClimbing(

                        mob,

                        activeStep.destination()

                )) {

                    failStep(

                            now,

                            "layer_climb_entry_unreachable"
                    );

                    return;
                }

                log(

                        "LAYER_NAVIGATION_COMPLETED"

                                + " Position=" + mob.position()

                                + " Target=" + activeStep.destination()
                );

                completeStep(now);
            }

            case FAILED -> {

                failStep(

                        now,

                        "layer_navigation_failed"
                );
            }

            default -> {

                failStep(

                        now,

                        "layer_navigation_interrupted"
                );
            }
        }
    }


    public StudentRouteStatus startSimulationWalk(
            Vec3 target
    ) {

        if (terrainExecutor.isActive()
                || !mob.onGround()) {

            return StudentRouteStatus.FAILED;
        }

        stop();

        if (!positionAllowed.test(target)) {

            status = StudentRouteStatus.FAILED;

            return status;
        }

        long now = mob.level().getGameTime();

        this.destination = target;

        this.arrivalDistance = 0.15D;

        this.speed = 1.0D;

        this.activeStep = new StudentRouteStep(

                StudentRouteAction.NAVIGATE,

                target,

                null,

                null,

                "virtual_simulation_walk"
        );

        this.stepStartPosition = mob.position();

        this.progressPosition = mob.position();

        this.lastProgressTime = now;

        /*
         * 仮想生徒が決めた足場を使用する。
         *
         * LayerPathFinderによる再探索は行わない。
         */
        if (!layerNavigation.startPreparedStep(

                target,

                positionAllowed

        )) {

            stop();

            status = StudentRouteStatus.FAILED;

            return status;
        }

        mob.getNavigation().stop();

        mob.getMoveControl().setWait();

        mob.setDeltaMovement(

                0.0D,

                mob.getDeltaMovement().y,

                0.0D
        );

        releaseGuard();

        requestedMovementMode =
                StudentMovementMode.WALK;

        applyMovementMode(
                StudentMovementMode.WALK
        );

        status = StudentRouteStatus.NAVIGATING;

        log(

                "SIMULATION_WALK_START"

                        + " From=" + mob.position()

                        + " To=" + target
        );

        return status;
    }

    public StudentRouteStatus startSimulationJump(

            Vec3 target

    ) {

        if (!allowJump

                || terrainExecutor.isActive()

                || !mob.onGround()

                || !positionAllowed.test(target)) {

            return StudentRouteStatus.FAILED;
        }

        /*
         * 仮想生徒の探索時点から
         * 地形が変化している可能性もある。
         *
         * 実行直前にジャンプ可能か確認する。
         */
        StudentJumpTrajectory trajectory =
                StudentJumpPlanner.plan(

                        mob,

                        target
                );

        if (trajectory == null) {

            log(

                    "SIMULATION_JUMP_REJECTED"

                            + " From=" + mob.position()

                            + " To=" + target
            );

            return StudentRouteStatus.FAILED;
        }

        /*
         * 着地点の誤差を確認。
         */
        if (trajectory.landingPosition()
                .distanceTo(target) > 0.15D) {

            log("SIMULATION_JUMP_LANDING_ERROR");

            return StudentRouteStatus.FAILED;
        }

        StudentTerrainDecision decision =
                new StudentTerrainDecision(

                        StudentTerrainAction.JUMP,

                        target,

                        1.0D,

                        "virtual_simulation_jump",

                        mob.position()
                );

        StudentRouteStep step =
                StudentRouteStep.terrain(decision);

        log(

                "SIMULATION_JUMP_START"

                        + " From=" + mob.position()

                        + " To=" + target

                        + " PredictedLanding="
                        + trajectory.landingPosition()

                        + " FlightTicks="
                        + trajectory.flightTicks()
        );

        return startPreparedWaypoint(

                step,

                1.0D,

                0.15D
        );
    }

    public StudentRouteStatus startSimulationDrop(

            Vec3 target

    ) {

        if (!allowDrop

                || terrainExecutor.isActive()

                || !mob.onGround()

                || !positionAllowed.test(target)) {

            return StudentRouteStatus.FAILED;
        }

        double dropHeight =
                mob.getY() - target.y;

        /*
         * 現在の仮想生徒は
         * 1マス下への移動のみ対応している。
         */
        if (dropHeight <= 0.0D

                || dropHeight > 1.1D) {

            return StudentRouteStatus.FAILED;
        }

        StudentJumpProfile profile =
                StudentJumpProfile.capture(mob);

        if (dropHeight > profile.safeFallDistance()) {

            return StudentRouteStatus.FAILED;
        }

        BlockPos feet =
                StudentTerrainUtil.feetPos(target);

        if (!mob.level().hasChunkAt(feet)

                || !StudentTerrainUtil.isStandable(

                mob.level(),

                feet

        )) {

            return StudentRouteStatus.FAILED;
        }

        StudentTerrainDecision decision =
                StudentTerrainDecision.drop(

                        target,

                        "virtual_simulation_drop"
                );

        log(

                "SIMULATION_DROP_START"

                        + " From=" + mob.position()

                        + " To=" + target

                        + " Drop=" + dropHeight
        );

        return startPreparedWaypoint(

                StudentRouteStep.terrain(decision),

                1.0D,

                0.15D
        );
    }


    public StudentRouteStatus tickSimulationStep() {

        long now = mob.level().getGameTime();

        /*
         * ジャンプ・降下などの特殊移動。
         */
        if (terrainExecutor.isActive()) {

            status = StudentRouteStatus.TERRAIN_MOVEMENT;

            terrainExecutor.tick(speed);

            StudentFacingController.faceMovement(mob);

            if (!terrainExecutor.isActive()) {

                finishTerrainStep(now);

                status =
                        status == StudentRouteStatus.SEARCHING

                                ? StudentRouteStatus.ARRIVED

                                : StudentRouteStatus.FAILED;
            }

            return status;
        }

        /*
         * 仮想経路に基づく精密歩行。
         */
        if (layerNavigation.isActive()) {

            if (!mob.onGround()) {

                stop();

                status = StudentRouteStatus.FAILED;

                return status;
            }

            tickLayerNavigation(now);

            if (!layerNavigation.isActive()) {

                status =
                        status == StudentRouteStatus.SEARCHING

                                ? StudentRouteStatus.ARRIVED

                                : StudentRouteStatus.FAILED;
            }

            return status;
        }

        if (status == StudentRouteStatus.ARRIVED
                || status == StudentRouteStatus.FAILED) {

            return status;
        }

        status = StudentRouteStatus.FAILED;

        return status;
    }

    private void log(String message) {

        StudentAiDebug.log(

                StudentAiDebug.ROUTE,

                "[STUDENT-ROUTE] "

                        + mob.getName().getString()

                        + " "

                        + message
        );
    }


}