package com.licht_meilleur.blue_student.ai.goal;

import com.licht_meilleur.blue_student.ai_archive.debug.StudentVirtualDebugRenderer;
import com.licht_meilleur.blue_student.ai.movement.StudentMovementMode;

import com.licht_meilleur.blue_student.ai_archive.movement.StudentMovementBrain;
import com.licht_meilleur.blue_student.ai_archive.movement.StudentFlightMovement;
import com.licht_meilleur.blue_student.ai_archive.movement.StudentMovementPurpose;
import com.licht_meilleur.blue_student.ai_archive.movement.StudentMovementRequest;
import com.licht_meilleur.blue_student.ai_archive.movement.StudentMovementResult;
import com.licht_meilleur.blue_student.ai_archive.simulation.StudentMovementSimulation;
import com.licht_meilleur.blue_student.ai_archive.simulation.StudentVirtualEntity;
import com.licht_meilleur.blue_student.ai_archive.vision.StudentVisionSensor;
import com.licht_meilleur.blue_student.ai_archive.movement.action.StudentSimulationRouteExecutor;
import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;

import com.licht_meilleur.blue_student.student.StudentAiMode;
import com.licht_meilleur.blue_student.student.StudentForm;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

public class StudentBrainFollowGoal extends Goal {

    /*
     * ========================================
     * 追従設定。
     * ========================================
     */

    private static final double START_DISTANCE = 4.0D;

    private static final double STOP_DISTANCE = 2.5D;

    private static final double START_DISTANCE_SQ =
            START_DISTANCE * START_DISTANCE;

    private static final double STOP_DISTANCE_SQ =
            STOP_DISTANCE * STOP_DISTANCE;

    /*
     * デバッグログの出力間隔。
     */
    private static final int DEBUG_INTERVAL = 40;

    private final AbstractStudentEntity student;

    private Player owner;

    private boolean following;

    private long nextDebugTime;

    /*
     * 仮想生徒試験モード。
     *
     * true  : 実体生徒を停止させ、仮想生徒を試験。
     * false : 従来のFOLLOWを使用。
     */
    private static final boolean VIRTUAL_TEST_MODE = true;

    /*
     * オーナーの移動に対する再思考間隔。
     */
    private static final int VIRTUAL_REPLAN_INTERVAL = 40;

    /*
     * デバッグ描画間隔。
     */
    private static final int VIRTUAL_RENDER_INTERVAL = 10;

    /*
     * オーナーが大きく移動した場合は
     * シミュレーションをやり直す。
     */
    private static final double VIRTUAL_OWNER_UPDATE_DISTANCE = 3.0D;

    private final StudentMovementSimulation virtualSimulation =
            new StudentMovementSimulation();

    @Nullable
    private StudentVirtualEntity virtualBody;

    @Nullable
    private Vec3 virtualOwnerPosition;

    private long nextVirtualPlanTime;

    private long nextVirtualRenderTime;

    /*
     * 確定経路の再生位置。
     */
    private int virtualReplayIndex;

    private boolean virtualReplayFinished;

    /*
     * 仮想生徒の移動経路を
     * 実体にも実行させる。
     */
    private static final boolean VIRTUAL_EXECUTION_ENABLED = true;

    private static final int VIRTUAL_FAILURE_RETRY = 20;

    private static final int VIRTUAL_SUCCESS_RETRY = 5;

    private boolean virtualRouteSubmitted;

    public StudentBrainFollowGoal(
            AbstractStudentEntity student
    ) {

        this.student = student;

        /*
         * MovementBrainは移動・視線・跳躍を制御する。
         *
         * SecurityGoalと同じ制御フラグを使用。
         */
        this.setFlags(

                EnumSet.of(

                        Flag.MOVE,

                        Flag.LOOK,

                        Flag.JUMP
                )
        );
    }

    /*
     * ========================================
     * 追従開始条件。
     * ========================================
     */

    @Override
    public boolean canUse() {

        if (!isFollowingAllowed()) {

            return false;
        }

        Player candidate =
                student.getOwnerPlayer();

        if (!isValidOwner(candidate)) {

            return false;
        }

        double distanceSq =
                student.distanceToSqr(candidate);

        if (!VIRTUAL_TEST_MODE

                && distanceSq <= START_DISTANCE_SQ) {

            return false;
        }

        owner = candidate;

        return true;
    }

    /*
     * ========================================
     * 追従継続条件。
     * ========================================
     */

    @Override
    public boolean canContinueToUse() {

        if (!isFollowingAllowed()

                || !isValidOwner(owner)) {

            return false;
        }

        /*
         * 仮想生徒の試験中は、
         * 距離だけを理由にGoalを終了しない。
         */
        if (VIRTUAL_TEST_MODE) {

            return true;
        }

        StudentMovementBrain movementBrain =
                student.getMovementBrain();

        /*
         * 特殊移動中は完了を優先する。
         */
        if (movementBrain.isTerrainMoving()

                || movementBrain.isPreciseWalking()

                || !student.onGround()) {

            return true;
        }

        /*
         * 未到達のマーキングが残っている場合、
         * プレイヤーとの直線距離だけで終了しない。
         */
        if (movementBrain.hasPendingFollowMarkers()) {

            return true;
        }

        /*
         * プレイヤーの真上・真下にいるだけでは、
         * 追従完了としない。
         */
        if (Math.abs(

                student.getY() - owner.getY()

        ) > 0.5D) {

            return true;
        }

        return student.distanceToSqr(owner)
                > STOP_DISTANCE_SQ;
    }

    @Override
    public boolean requiresUpdateEveryTick() {

        return true;
    }

    /*
     * ========================================
     * 追従開始。
     * ========================================
     */

    @Override
    public void start() {

        following = true;

        nextDebugTime = 0L;

        /*
         * 以前の移動要求が残っている場合は終了。
         */
        StudentMovementBrain movementBrain =
                student.getMovementBrain();

        movementBrain.stopImmediately();

        System.out.println(

                "[BRAIN-FOLLOW] START"

                        + " Student="
                        + student.getStudentId().asString()

                        + " Position="
                        + student.position()

                        + " Owner="
                        + owner.position()
        );

        if (VIRTUAL_TEST_MODE) {

            resetVirtualSimulation();

            /*
             * 実体の移動要求は送信しない。
             */
            return;
        }

        submitFollowRequest(
                movementBrain
        );
    }

    /*
     * ========================================
     * 追従終了。
     * ========================================
     */

    @Override
    public void stop() {

        StudentMovementBrain movementBrain =
                student.getMovementBrain();

        if (virtualRouteSubmitted) {

            movementBrain.stopSimulationRoute();
        }

        resetVirtualSimulation();

        StudentMovementRequest currentRequest =
                movementBrain.getCurrentRequest();

        if (currentRequest != null

                && currentRequest.purpose()
                == StudentMovementPurpose.FOLLOW

                && currentRequest.referenceEntity()
                == owner) {

            movementBrain.stopImmediately();
        }

        if (following) {

            System.out.println(

                    "[BRAIN-FOLLOW] STOP"

                            + " Student="
                            + student.getStudentId().asString()

                            + " Position="
                            + student.position()

                            + " Mode="
                            + student.getEffectiveAiMode()
            );
        }

        following = false;

        owner = null;
    }

    /*
     * ========================================
     * 毎tickの追従更新。
     * ========================================
     */

    @Override
    public void tick() {

        if (!isFollowingAllowed()

                || !isValidOwner(owner)) {

            stop();

            return;
        }

        if (VIRTUAL_TEST_MODE) {

            tickVirtualSimulation();

            return;
        }

        StudentMovementBrain movementBrain =
                student.getMovementBrain();

        /*
         * 同じオーナーへのFOLLOW要求を維持する。
         *
         * 目的地の更新や終了判定は
         * MovementBrain側へ任せる。
         */
        submitFollowRequest(movementBrain);

        movementBrain.tick();

        debugStatus(movementBrain);
    }

    /*
     * ========================================
     * 共通移動システムへ要求を送る。
     * ========================================
     */

    private void submitFollowRequest(
            StudentMovementBrain movementBrain
    ) {

        if (owner == null) {

            return;
        }

        StudentMovementRequest request =
                StudentMovementRequest.relativeTo(

                        StudentMovementPurpose.FOLLOW,

                        owner,

                        STOP_DISTANCE,

                        StudentMovementMode.RUN
                );

        /*
         * ジャンプ・登攀・降下を許可する。
         *
         * 実際に安全かどうかは
         * MovementBrainとRouteExecutor側が判定する。
         */
        request = request.withTerrainPermission(

                true,

                true,

                true
        );

        movementBrain.submit(
                request
        );
    }

    /*
     * ========================================
     * 追従可能状態の確認。
     * ========================================
     */

    private boolean isFollowingAllowed() {



        if (student.isLifeLockedForGoal()) {

            return false;
        }

        if (student.level().isClientSide()

                || !student.isAlive()

                || student.isRemoved()

                || student.isLifeLockedForGoal()) {

            return false;
        }

        /*
         * UIおよびトランシーバーによる
         * 実際のAIモードを参照する。
         */
        if (student.getEffectiveAiMode()
                != StudentAiMode.FOLLOW) {

            return false;
        }

        /*
         * 現段階では地上移動型のみ対応。
         */
        if (student.getForm() == StudentForm.BR

                || StudentFlightMovement.isFlying(student)

                || student.isNoGravity()

                || student.isInLiquid()

                || student.isPassenger()) {

            return false;
        }

        /*
         * 戦闘時は戦闘思考を優先する。
         */
        LivingEntity target =
                student.getTarget();

        return target == null

                || !target.isAlive();
    }

    /*
     * ========================================
     * オーナーの確認。
     * ========================================
     */

    private boolean isValidOwner(
            Player player
    ) {

        if (player == null

                || !player.isAlive()

                || player.isRemoved()

                || player.level() != student.level()) {

            return false;
        }

        return player.getUUID().equals(

                student.getOwnerUuid()
        );
    }


    /*
     * ========================================
     * 仮想生徒のシミュレーション。
     * ========================================
     */
    private void tickVirtualSimulation() {

        if (!(student.level() instanceof ServerLevel level)

                || owner == null) {

            return;
        }

        long now = level.getGameTime();

        StudentMovementBrain movementBrain =
                student.getMovementBrain();

        Vec3 currentOwnerPosition =
                owner.position();

        /*
         * 視覚認識は探索・実行の両方で継続。
         */
        StudentVisionSensor sensor =
                StudentVisionSensor.of(student);

        if (!sensor.isEnabled()) {

            sensor.start(student);
        }

        /*
         * ========================================
         * 実体による仮想経路の実行。
         * ========================================
         *
         * 探索処理より先に実行する。
         *
         * ジャンプ中や降下中に仮想身体を
         * 初期化してしまわないようにする。
         */
        if (virtualRouteSubmitted) {

            var executionStatus =
                    movementBrain.tickSimulationRoute();

            synchronizeVirtualBody(movementBrain);

            renderVirtualSimulation(

                    level,

                    currentOwnerPosition,

                    now
            );

            switch (executionStatus) {

                case EXECUTING -> {

                    return;
                }

                case ARRIVED -> {

                    System.out.println(

                            "[VIRTUAL-STUDENT] REAL_ROUTE_ARRIVED"

                                    + " Position="
                                    + student.position()

                                    + " Owner="
                                    + currentOwnerPosition
                    );

                    finishVirtualExecution(

                            movementBrain,

                            now,

                            true
                    );

                    return;
                }

                case FAILED, IDLE -> {

                    System.out.println(

                            "[VIRTUAL-STUDENT] REAL_ROUTE_FAILED"

                                    + " Position="
                                    + student.position()
                    );

                    finishVirtualExecution(

                            movementBrain,

                            now,

                            false
                    );

                    return;
                }
            }
        }

        /*
         * ========================================
         * 新しい経路の探索。
         * ========================================
         *
         * 実体の停止は探索中だけ行う。
         */
        haltRealBodyForSimulation();

        student.getLookControl().setLookAt(

                owner,

                10.0F,

                (float) student.getMaxHeadXRot()
        );

        /*
         * 記憶のディメンション確認。
         */
        if (sensor.getMemory()
                .getDimensionId() == null) {

            return;
        }

        if (!level.dimension()

                .identifier()

                .toString()

                .equals(

                        sensor.getMemory()
                                .getDimensionId()

                )) {

            return;
        }

        /*
         * 空中では新しい地上経路を探索しない。
         */
        if (!student.onGround()) {

            resetVirtualSimulation();

            return;
        }

        /*
         * 適正距離まで近づいた場合は停止する。
         *
         * 高低差がある場合は引き続き探索する。
         */
        if (VIRTUAL_EXECUTION_ENABLED

                && student.distanceToSqr(owner)
                <= STOP_DISTANCE_SQ

                && Math.abs(

                student.getY() - owner.getY()

        ) <= 0.5D) {

            resetVirtualSimulation();

            return;
        }

        /*
         * 探索中に実体が押された場合。
         */
        boolean realPositionChanged =

                virtualBody != null

                        && virtualBody.getOrigin()
                        .distanceToSqr(

                                student.position()

                        ) > 0.25D * 0.25D;

        if (realPositionChanged) {

            resetVirtualSimulation();
        }

        boolean ownerMoved =

                virtualOwnerPosition != null

                        && virtualOwnerPosition.distanceToSqr(

                        currentOwnerPosition

                ) >= VIRTUAL_OWNER_UPDATE_DISTANCE
                        * VIRTUAL_OWNER_UPDATE_DISTANCE;

        boolean searching =

                virtualSimulation.getStatus()

                        == StudentMovementSimulation.Status.SEARCHING;

        boolean shouldReplan =

                now >= nextVirtualPlanTime

                        && !searching

                        && (

                        virtualBody == null

                                || ownerMoved

                                || virtualSimulation.getStatus()

                                == StudentMovementSimulation.Status.WAITING

                                || virtualSimulation.getStatus()

                                == StudentMovementSimulation.Status.FAILED
                );

        if (shouldReplan) {

            startVirtualSimulation(

                    sensor,

                    currentOwnerPosition,

                    now
            );

        } else if (searching

                && virtualOwnerPosition != null

                && virtualOwnerPosition.distanceToSqr(

                currentOwnerPosition

        ) > 8.0D * 8.0D

                && now >= nextVirtualPlanTime) {

            startVirtualSimulation(

                    sensor,

                    currentOwnerPosition,

                    now
            );
        }

        if (virtualBody == null) {

            return;
        }

        /*
         * 1tick分の仮想探索。
         */
        virtualSimulation.tick();

        var simulationStatus =
                virtualSimulation.getStatus();

        /*
         * ========================================
         * 仮想経路確定。
         * ========================================
         */
        if (simulationStatus
                == StudentMovementSimulation.Status.FOUND) {

            if (VIRTUAL_EXECUTION_ENABLED) {

                var simulationResult =
                        virtualSimulation.getResult();

                if (simulationResult == null

                        || simulationResult.steps().isEmpty()) {

                    resetVirtualSimulation();

                    nextVirtualPlanTime =
                            now + VIRTUAL_FAILURE_RETRY;

                    return;
                }

                /*
                 * 実体へ仮想経路を渡す。
                 *
                 * このtickではまだ実行しない。
                 */
                virtualRouteSubmitted =
                        movementBrain.startSimulationRoute(

                                simulationResult
                        );

                if (!virtualRouteSubmitted) {

                    System.out.println(

                            "[VIRTUAL-STUDENT] REAL_ROUTE_REJECTED"
                    );

                    resetVirtualSimulation();

                    nextVirtualPlanTime =
                            now + VIRTUAL_FAILURE_RETRY;

                    return;
                }

                System.out.println(

                        "[VIRTUAL-STUDENT] REAL_ROUTE_ACCEPTED"

                                + " Steps="
                                + simulationResult.steps().size()

                                + " Destination="
                                + simulationResult.destination()
                );

                synchronizeVirtualBody(movementBrain);

            } else {

                /*
                 * 従来の仮想生徒だけの再生試験。
                 */
                replayVirtualRoute();
            }
        }

        renderVirtualSimulation(

                level,

                currentOwnerPosition,

                now
        );
    }

    private void haltRealBodyForSimulation() {

        student.getNavigation().stop();

        student.getMoveControl().setWait();

        student.setSpeed(0.0F);

        student.xxa = 0.0F;

        student.yya = 0.0F;

        student.zza = 0.0F;

        if (student.onGround()) {

            Vec3 velocity =
                    student.getDeltaMovement();

            student.setDeltaMovement(

                    0.0D,

                    Math.min(velocity.y, 0.0D),

                    0.0D
            );
        }

        student.setCombatMovementMode(
                StudentMovementMode.IDLE
        );
    }

    private void synchronizeVirtualBody(

            StudentMovementBrain movementBrain

    ) {

        if (virtualBody == null) {

            return;
        }

        var simulationResult =
                virtualSimulation.getResult();

        if (simulationResult == null) {

            return;
        }

        var steps =
                simulationResult.steps();

        int realIndex =
                movementBrain.getSimulationStepIndex();

        /*
         * 実体が完了した区間より
         * 1区間先まで仮想身体を進める。
         */
        int previewIndex = Math.min(

                steps.size(),

                realIndex + 1
        );

        while (virtualReplayIndex < previewIndex) {

            var step =
                    steps.get(virtualReplayIndex);

            virtualBody.moveTo(

                    step.to(),

                    1
            );

            virtualBody.setGroundState(

                    true,

                    false,

                    false
            );

            virtualReplayIndex++;
        }

        if (realIndex >= steps.size()) {

            virtualBody.halt();

            virtualReplayFinished = true;
        }
    }

    private void renderVirtualSimulation(

            ServerLevel level,

            Vec3 currentOwnerPosition,

            long now

    ) {

        if (virtualBody == null

                || now < nextVirtualRenderTime) {

            return;
        }

        nextVirtualRenderTime =
                now + VIRTUAL_RENDER_INTERVAL;

        var status =
                virtualSimulation.getStatus();

        StudentVirtualDebugRenderer.render(

                level,

                virtualBody,

                status
        );

        StudentVirtualDebugRenderer.renderTether(

                level,

                virtualBody.getPosition(),

                currentOwnerPosition
        );

        var simulationResult =
                virtualSimulation.getResult();

        if (simulationResult != null) {

            StudentVirtualDebugRenderer.renderRoute(

                    level,

                    simulationResult
            );
        }
    }

    private void finishVirtualExecution(

            StudentMovementBrain movementBrain,

            long now,

            boolean success

    ) {

        virtualRouteSubmitted = false;

        /*
         * 実行結果を初期化する前に、
         * 失敗した区間を取得する。
         */
        if (!success

                && movementBrain.getSimulationStatus()

                == StudentSimulationRouteExecutor
                .Status.FAILED) {

            var simulationResult =
                    virtualSimulation.getResult();

            int failedIndex =
                    movementBrain.getSimulationStepIndex();

            if (simulationResult != null

                    && failedIndex >= 0

                    && failedIndex
                    < simulationResult.steps().size()) {

                var failedStep =
                        simulationResult.steps()
                                .get(failedIndex);

                virtualSimulation.rememberFailedStep(

                        failedStep,

                        now
                );
            }
        }

        movementBrain.stopSimulationRoute();

        resetVirtualSimulation();

        nextVirtualPlanTime =

                now + (

                        success

                                ? VIRTUAL_SUCCESS_RETRY

                                : VIRTUAL_FAILURE_RETRY
                );

        System.out.println(

                "[VIRTUAL-STUDENT] EXECUTION_FINISHED"

                        + " Success=" + success

                        + " NextPlan=" + nextVirtualPlanTime

                        + " Position=" + student.position()
        );
    }


    private void startVirtualSimulation(

            StudentVisionSensor sensor,

            Vec3 currentOwnerPosition,

            long now

    ) {

        /*
         * 仮想身体を生成する前に、
         * 自分の身体周辺を認識する。
         */
        StudentVirtualEntity.recognizeBodyEnvironment(

                student,

                sensor.getMemory()
        );

        /*
         * 実体生徒の現在位置をコピー。
         */
        virtualBody =
                new StudentVirtualEntity(student);

        virtualOwnerPosition =
                currentOwnerPosition;

        virtualReplayIndex = 0;

        virtualReplayFinished = false;

        virtualRouteSubmitted = false;

        nextVirtualPlanTime =

                now + VIRTUAL_REPLAN_INTERVAL;

        virtualSimulation.start(

                virtualBody,

                sensor.getMemory(),

                currentOwnerPosition
        );
    }

    private void replayVirtualRoute() {

        if (virtualBody == null

                || virtualReplayFinished) {

            return;
        }

        var result =
                virtualSimulation.getResult();

        if (result == null) {

            return;
        }

        if (virtualReplayIndex >= result.steps().size()) {

            virtualBody.halt();

            virtualReplayFinished = true;

            System.out.println(

                    "[VIRTUAL-STUDENT] REPLAY_FINISHED"

                            + " Position="
                            + virtualBody.getPosition()

                            + " Traveled="
                            + virtualBody.getTraveledDistance()

                            + " Descent="
                            + virtualBody.getTotalDescent()

                            + " NetDescent="
                            + virtualBody.getNetDescent()
            );

            return;
        }

        var step =
                result.steps().get(virtualReplayIndex);

        Vec3 current =
                virtualBody.getPosition();

        Vec3 offset =
                step.to().subtract(current);

        double distance =
                offset.length();

        if (distance <= 0.5D) {

            virtualBody.moveTo(

                    step.to(),

                    1
            );

            virtualReplayIndex++;

            return;
        }

        Vec3 next = current.add(

                offset.normalize().scale(0.5D)
        );

        virtualBody.moveTo(

                next,

                1
        );
    }


    private void resetVirtualSimulation() {

        virtualRouteSubmitted = false;

        virtualSimulation.reset();

        virtualBody = null;

        virtualOwnerPosition = null;

        virtualReplayIndex = 0;

        virtualReplayFinished = false;

        nextVirtualPlanTime = 0L;

        nextVirtualRenderTime = 0L;
    }

    /*
     * ========================================
     * デバッグ。
     * ========================================
     */

    private void debugStatus(
            StudentMovementBrain movementBrain
    ) {

        long now =
                student.level().getGameTime();

        if (now < nextDebugTime) {

            return;
        }

        nextDebugTime =
                now + DEBUG_INTERVAL;

        StudentMovementResult result =
                movementBrain.getResult();

        System.out.println(

                "[BRAIN-FOLLOW] STATUS"

                        + " Student="
                        + student.getStudentId().asString()

                        + " Position="
                        + student.position()

                        + " Owner="
                        + (
                        owner == null

                                ? "null"

                                : owner.position()
                )

                        + " Distance="
                        + (
                        owner == null

                                ? -1.0D

                                : student.distanceTo(owner)
                )

                        + " OnGround="
                        + student.onGround()

                        + " NavigationDone="
                        + student.getNavigation().isDone()

                        + " TerrainMoving="
                        + movementBrain.isTerrainMoving()

                        + " Destination="
                        + movementBrain.getResolvedDestination()

                        + " Waypoint="
                        + movementBrain.getCurrentWaypoint()

                        + " Result="
                        + result
        );
    }
}