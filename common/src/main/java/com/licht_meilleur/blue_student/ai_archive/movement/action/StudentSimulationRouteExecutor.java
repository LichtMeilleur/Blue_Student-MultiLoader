package com.licht_meilleur.blue_student.ai_archive.movement.action;

import com.licht_meilleur.blue_student.ai_archive.movement.route.StudentRouteStatus;
import com.licht_meilleur.blue_student.ai_archive.simulation.StudentMovementSimulation;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class StudentSimulationRouteExecutor {

    /*
     * 仮想経路との許容誤差。
     */
    private static final double ORIGIN_TOLERANCE = 0.25D;

    private static final double ARRIVAL_TOLERANCE = 0.15D;

    private static final double VERTICAL_TOLERANCE = 0.10D;

    /*
     * 1区間あたりの最大実行時間。
     */
    private static final int STEP_TIMEOUT = 100;

    public enum Status {

        IDLE,

        EXECUTING,

        ARRIVED,

        FAILED
    }

    private final PathfinderMob mob;

    private List<StudentMovementSimulation.SimulatedStep> steps =
            List.of();

    @Nullable
    private Vec3 destination;

    private int currentIndex;

    private boolean stepStarted;

    private long stepStartedTime;

    private Status status = Status.IDLE;

    private final StudentRouteExecutor routeExecutor;


    public StudentSimulationRouteExecutor(
            PathfinderMob mob,
            StudentRouteExecutor routeExecutor
    ) {

        this.mob = mob;

        this.routeExecutor = routeExecutor;
    }

    /*
     * ========================================
     * 仮想経路の受け取り。
     * ========================================
     */
    public boolean start(
            StudentMovementSimulation.Result result
    ) {

        reset();

        if (result.steps().isEmpty()) {

            return false;
        }

        /*
         * 探索開始時から実体が移動している場合、
         * 古い計画は使用しない。
         */
        double originError =
                mob.position().distanceTo(
                        result.origin()
                );

        if (originError > ORIGIN_TOLERANCE
                || !mob.onGround()) {

            fail("invalid_origin");

            return false;
        }

        this.steps = List.copyOf(result.steps());

        this.destination = result.destination();

        this.status = Status.EXECUTING;

        log("START"

                + " Origin=" + mob.position()

                + " Destination=" + destination

                + " Steps=" + steps.size()

                + " OriginError=" + originError
        );

        return true;
    }

    public void stop() {

        if (status == Status.EXECUTING) {

            routeExecutor.stop();
        }

        reset();
    }

    /*
     * 現在実行する移動区間。
     */
    @Nullable
    public StudentMovementSimulation.SimulatedStep
    getCurrentStep() {

        if (status != Status.EXECUTING

                || currentIndex >= steps.size()) {

            return null;
        }

        return steps.get(currentIndex);
    }

    /*
     * 現在の区間を開始したことを記録。
     */
    public boolean beginCurrentStep() {

        var step = getCurrentStep();

        if (step == null || stepStarted) {

            return false;
        }

        if (!mob.onGround()) {

            return false;
        }

        double error =
                mob.position().distanceTo(
                        step.from()
                );

        if (error > ORIGIN_TOLERANCE) {

            fail("step_origin_mismatch");

            return false;
        }

        stepStarted = true;

        stepStartedTime =
                mob.level().getGameTime();

        log("STEP_START"

                + " Index=" + currentIndex

                + " Type=" + step.type()

                + " From=" + mob.position()

                + " To=" + step.to()

                + " Error=" + error
        );

        return true;
    }

    /*
     * ========================================
     * 実行中の状態確認。
     * ========================================
     */
    public Status tick() {

        if (status != Status.EXECUTING) {

            return status;
        }

        if (!mob.isAlive()

                || mob.isRemoved()

                || mob.isPassenger()

                || mob.isInLiquid()

                || mob.isNoGravity()) {

            fail("invalid_body_state");

            return status;
        }

        var step = getCurrentStep();

        if (step == null) {

            fail("missing_simulation_step");

            return status;
        }

        /*
         * 新しい移動区間の開始。
         */
        if (!stepStarted) {

            if (!mob.onGround()) {

                fail("unexpected_airborne_before_step");

                return status;
            }

            if (!beginCurrentStep()) {

                return status;
            }

            StudentRouteStatus startedStatus =
                    startMovementStep(step);

            switch (startedStatus) {

                case NAVIGATING, TERRAIN_MOVEMENT -> {

                    /*
                     * 開始したtickには追加実行しない。
                     */
                }

                case ARRIVED -> {

                    if (!completeCurrentStep()) {

                        fail("instant_arrival_invalid");
                    }
                }

                default -> {

                    fail("movement_start_failed");
                }
            }

            return status;
        }

        /*
         * 移動区間の実行時間。
         */
        long elapsed =

                mob.level().getGameTime()

                        - stepStartedTime;

        if (elapsed > STEP_TIMEOUT) {

            fail("step_timeout");

            return status;
        }

        StudentRouteStatus movementStatus =
                routeExecutor.tickSimulationStep();

        switch (movementStatus) {

            case ARRIVED -> {

                if (!completeCurrentStep()) {

                    fail("arrival_validation_failed");
                }
            }

            case FAILED, IDLE -> {

                fail("movement_execution_failed");
            }

            default -> {

                /*
                 * 移動継続。
                 */
            }
        }

        return status;
    }

    /*
     * 既存の移動Actionが終了した際に呼び出す。
     */
    public boolean completeCurrentStep() {

        var step = getCurrentStep();

        if (step == null || !stepStarted) {

            return false;
        }

        if (!mob.onGround()) {

            return false;
        }

        Vec3 actual =
                mob.position();

        Vec3 expected =
                step.to();

        double error =
                actual.distanceTo(expected);

        double verticalError =
                Math.abs(actual.y - expected.y);

        if (error > ARRIVAL_TOLERANCE

                || verticalError > VERTICAL_TOLERANCE) {

            fail("step_destination_mismatch");

            return false;
        }

        long elapsed =
                mob.level().getGameTime()
                        - stepStartedTime;

        log("STEP_ARRIVED"

                + " Index=" + currentIndex

                + " Type=" + step.type()

                + " Expected=" + expected

                + " Actual=" + actual

                + " Error=" + error

                + " Ticks=" + elapsed
        );

        currentIndex++;

        stepStarted = false;

        if (currentIndex >= steps.size()) {

            status = Status.ARRIVED;

            log("ARRIVED"

                    + " Expected=" + destination

                    + " Actual=" + mob.position()

                    + " Error="
                    + mob.position().distanceTo(destination)
            );
        }

        return true;
    }

    /*
     * 実体側の移動失敗。
     */
    public void fail(String reason) {

        /*
         * 同じ失敗処理の二重実行を防止。
         */
        if (status == Status.FAILED) {

            return;
        }

        var failedStep = getCurrentStep();

        status = Status.FAILED;

        stepStarted = false;

        routeExecutor.stop();

        log(

                "FAILED"

                        + " Reason=" + reason

                        + " Index=" + currentIndex

                        + " Position=" + mob.position()

                        + " Type="
                        + (failedStep == null
                        ? "unknown"
                        : failedStep.type())

                        + " Target="
                        + (failedStep == null
                        ? "unknown"
                        : failedStep.to())
        );
    }

    public void reset() {

        steps = List.of();

        destination = null;

        currentIndex = 0;

        stepStarted = false;

        stepStartedTime = 0L;

        status = Status.IDLE;
    }

    public boolean isExecuting() {

        return status == Status.EXECUTING;
    }

    public boolean isStepStarted() {

        return stepStarted;
    }

    public Status getStatus() {

        return status;
    }

    public int getCurrentIndex() {

        return currentIndex;
    }

    public int getRemainingSteps() {

        return Math.max(
                0,
                steps.size() - currentIndex
        );
    }

    @Nullable
    public Vec3 getDestination() {

        return destination;
    }

    private StudentRouteStatus startMovementStep(

            StudentMovementSimulation.SimulatedStep step

    ) {

        return switch (step.type()) {

            case WALK ->

                    routeExecutor.startSimulationWalk(

                            step.to()
                    );

            case STEP_UP ->

                    routeExecutor.startSimulationJump(

                            step.to()
                    );

            case STEP_DOWN ->

                    routeExecutor.startSimulationDrop(

                            step.to()
                    );
        };
    }

    private void log(String message) {

        System.out.println(

                "[VIRTUAL-EXECUTOR] "

                        + mob.getName().getString()

                        + " "

                        + message
        );
    }
}