package com.licht_meilleur.blue_student.ai_archive.movement.layer;

import com.licht_meilleur.blue_student.ai.movement.layer.StudentMovementLayer;
import com.licht_meilleur.blue_student.ai.movement.action.terrain.StudentPreciseWalkAction;
import com.licht_meilleur.blue_student.ai_archive.vision.StudentVisionSensor;
import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.function.Predicate;

public final class StudentLayerNavigation {

    public enum Status {

        IDLE,

        MOVING,

        ARRIVED,

        FAILED
    }

    private final PathfinderMob mob;

    private final StudentPreciseWalkAction action;

    private final StudentMovementLayerBuilder builder =
            new StudentMovementLayerBuilder();

    private final StudentLayerPathFinder pathFinder =
            new StudentLayerPathFinder();

    private final ArrayDeque<BlockPos> path =
            new ArrayDeque<>();

    private Status status = Status.IDLE;

    private Vec3 destination;

    private boolean stepStarted;

    private static final double SIMULATION_WALK_SPEED =
            0.18D;

    private boolean preparedStepMode;

    public StudentLayerNavigation(
            PathfinderMob mob
    ) {

        this.mob = mob;

        this.action =
                new StudentPreciseWalkAction(mob);
    }

    /*
     * ========================================
     * レイヤー0の経路作成。
     * ========================================
     */

    public boolean tryStart(

            Vec3 destination,

            Predicate<Vec3> positionAllowed,

            boolean force

    ) {

        if (!(mob instanceof AbstractStudentEntity student)) {

            return false;
        }

        if (!mob.onGround()) {

            return false;
        }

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

        /*
         * 同一高度のみを検索。
         */
        if (originFloor.getY()
                != destinationFloor.getY()) {

            return reject(

                    force,

                    "different_layer",

                    originFloor,

                    destinationFloor
            );
        }

        StudentVisionSensor sensor =
                StudentVisionSensor.of(student);

        var memory =
                sensor.getMemory().getChunkMap();

        var terrain =
                sensor.getTerrainIndex();

        StudentMovementLayer layer =
                builder.buildLayer(

                        memory,

                        terrain,

                        originFloor,

                        0,

                        12
                );

        /*
         * 視覚認識の死角になる現在の足元と
         * 近距離の足場を補完する。
         */
        builder.updateNearFooting(

                mob,

                layer,

                originFloor,

                2
        );

        if (!layer.contains(

                destinationFloor.getX(),

                destinationFloor.getZ()

        )) {

            return reject(

                    force,

                    "destination_outside_layer",

                    originFloor,

                    destinationFloor
            );
        }

        if (!layer.isWalkable(

                originFloor.getX(),

                originFloor.getZ()

        )) {

            return reject(

                    force,

                    "origin_not_walkable",

                    originFloor,

                    destinationFloor
            );
        }

        if (!layer.isWalkable(

                destinationFloor.getX(),

                destinationFloor.getZ()

        )) {

            return reject(

                    force,

                    "destination_not_walkable",

                    originFloor,

                    destinationFloor
            );
        }

        long started =
                System.nanoTime();

        StudentLayerPathFinder.Result result =
                pathFinder.findReversePath(

                        layer,

                        originFloor,

                        destinationFloor,

                        positionAllowed
                );

        if (!result.reached()

                || result.path().isEmpty()) {

            return reject(

                    force,

                    "no_connected_path",

                    originFloor,

                    destinationFloor
            );
        }

        boolean needsPreciseWalk = false;

        for (BlockPos floor : result.path()) {

            Vec3 position =
                    standingPosition(floor);

            if (!positionAllowed.test(position)) {

                return reject(

                        force,

                        "position_not_allowed",

                        originFloor,

                        destinationFloor
                );
            }

            if (!StudentLayerPathFinder.isOpenFooting(

                    layer,

                    floor.getX(),

                    floor.getZ()

            )) {

                needsPreciseWalk = true;
            }
        }

        /*
         * 通常時は狭い足場だけ。
         *
         * 通常Navigationが失敗した場合は
         * 広い足場でも第2案として許可する。
         */
        if (!force && !needsPreciseWalk) {

            return false;
        }

        stop();

        this.destination = destination;

        /*
         * 現在の足場中央へ移動してから、
         * 一歩ずつ次の足場へ進む。
         */
        path.addAll(result.path());

        stepStarted = false;

        status = Status.MOVING;

        System.out.println(

                "[LAYER-NAVIGATION] START"

                        + " Method=REVERSE_DIJKSTRA"

                        + " Forced=" + force

                        + " LayerY=" + originFloor.getY()

                        + " Origin=" + originFloor

                        + " Destination=" + destinationFloor

                        + " Steps=" + path.size()

                        + " Expanded=" + result.expandedNodes()

                        + " SearchMs="

                        + (System.nanoTime() - started)
                        / 1_000_000.0D
        );

        return true;
    }

    private boolean reject(

            boolean force,

            String reason,

            BlockPos origin,

            BlockPos destination

    ) {

        /*
         * 通常の候補確認ではログを抑制し、
         * 第2案として失敗した場合だけ出力する。
         */
        if (force) {

            System.out.println(

                    "[LAYER-NAVIGATION] REJECTED"

                            + " Reason=" + reason

                            + " Origin=" + origin

                            + " Destination=" + destination
            );
        }

        return false;
    }

    public Status tick(
            Predicate<Vec3> positionAllowed
    ) {

        if (status != Status.MOVING) {

            return status;
        }

        BlockPos next = path.peekFirst();

        if (next == null) {

            status = Status.ARRIVED;

            return status;
        }

        if (!stepStarted) {

            boolean started =

                    preparedStepMode

                            ? action.start(
                            next,
                            SIMULATION_WALK_SPEED
                    )

                            : action.start(next);

            if (!started) {

                return fail();
            }

            stepStarted = true;
        }

        StudentPreciseWalkAction.Status stepStatus =
                action.tick(positionAllowed);

        if (stepStatus
                == StudentPreciseWalkAction.Status.FAILED) {

            return fail();
        }

        if (stepStatus
                == StudentPreciseWalkAction.Status.ARRIVED) {

            path.pollFirst();

            stepStarted = false;

            System.out.println(

                    "[LAYER-NAVIGATION] STEP_ARRIVED"

                            + " Floor=" + next

                            + " Remaining=" + path.size()
            );

            if (path.isEmpty()) {

                action.stop();

                status = Status.ARRIVED;

                System.out.println(

                        "[LAYER-NAVIGATION] ARRIVED"

                                + " Position=" + mob.position()
                );
            }
        }

        return status;
    }

    private Status fail() {

        action.stop();

        path.clear();

        stepStarted = false;

        status = Status.FAILED;

        return status;
    }

    public void stop() {

        action.stop();

        path.clear();

        destination = null;

        stepStarted = false;

        preparedStepMode = false;

        status = Status.IDLE;
    }

    public boolean isActive() {

        return status == Status.MOVING;
    }

    public boolean isDestinationChanged(
            Vec3 nextDestination
    ) {

        return destination == null

                || destination.distanceToSqr(
                nextDestination
        ) > 2.25D;
    }

    private static Vec3 standingPosition(
            BlockPos floor
    ) {

        return new Vec3(

                floor.getX() + 0.5D,

                floor.getY() + 1.0D,

                floor.getZ() + 0.5D
        );
    }

    /*
     * 仮想生徒が決定した歩行区間を実行する。
     *
     * 経路探索は行わず、指定された足場へ直接移動する。
     */
    public boolean startPreparedStep(

            Vec3 target,

            Predicate<Vec3> positionAllowed

    ) {

        if (!mob.onGround()

                || !positionAllowed.test(target)) {

            return false;
        }

        BlockPos originFloor =
                BlockPos.containing(

                        mob.getX(),

                        mob.getY() - 0.05D,

                        mob.getZ()
                );

        BlockPos targetFloor =
                BlockPos.containing(

                        target.x,

                        target.y - 0.05D,

                        target.z
                );

        /*
         * 歩行は同じ高さのみ。
         */
        if (originFloor.getY() != targetFloor.getY()) {

            return false;
        }

        int dx = Math.abs(

                targetFloor.getX()
                        - originFloor.getX()
        );

        int dz = Math.abs(

                targetFloor.getZ()
                        - originFloor.getZ()
        );

        /*
         * 現在の足場中央、または隣接する足場のみ。
         *
         * 仮想生徒が決めた区間を飛ばして
         * 移動することは禁止する。
         */
        if (dx + dz > 1) {

            return false;
        }

        Vec3 standing =
                standingPosition(targetFloor);

        if (standing.distanceToSqr(target)
                > 0.01D) {

            return false;
        }

        stop();

        this.destination = target;

        preparedStepMode = true;

        path.addLast(targetFloor);

        stepStarted = false;

        status = Status.MOVING;

        System.out.println(

                "[LAYER-NAVIGATION] PREPARED_STEP"

                        + " From=" + mob.position()

                        + " To=" + target

                        + " Floor=" + targetFloor
        );

        return true;
    }
}