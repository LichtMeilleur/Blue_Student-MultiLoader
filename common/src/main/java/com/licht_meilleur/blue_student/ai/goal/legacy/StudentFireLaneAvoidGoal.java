package com.licht_meilleur.blue_student.ai.goal.legacy;

import com.licht_meilleur.blue_student.ai_archive.combat.weapon.FriendlyFireUtil;
import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

public class StudentFireLaneAvoidGoal extends Goal {

    private static final double SIDE_STEP_DISTANCE = 2.6D;
    private static final int AVOID_TICKS = 10;
    private static final int CHECK_INTERVAL = 3;

    private final AbstractStudentEntity student;

    private FriendlyFireUtil.FireLane lane;
    private Vec3 destination;
    private int remainingTicks;

    public StudentFireLaneAvoidGoal(
            AbstractStudentEntity student
    ) {
        this.student = student;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (student.level().isClientSide()
                || student.isLifeLockedForGoal()
                || student.isNoGravity()
                || student.tickCount % CHECK_INTERVAL != 0) {
            return false;
        }

        lane = FriendlyFireUtil.findLaneContaining(student);
        if (lane == null) {
            return false;
        }

        destination = chooseEscapeDestination(lane);
        return destination != null;
    }

    @Override
    public boolean canContinueToUse() {
        return remainingTicks > 0
                && destination != null
                && !student.isLifeLockedForGoal();
    }

    @Override
    public void start() {
        remainingTicks = AVOID_TICKS;

        Vec3 movement = student.getDeltaMovement();
        Vec3 horizontalMovement = new Vec3(
                movement.x,
                0.0D,
                movement.z
        );

        Vec3 laneDirection = lane.horizontalDirection();
        Vec3 perpendicular = new Vec3(
                -laneDirection.z,
                0.0D,
                laneDirection.x
        );

        /*
         * すでに射線を横切っているなら、その向きを保って
         * 短時間だけ加速し、射線上で立ち止まらないようにする。
         */
        if (horizontalMovement.lengthSqr() > 0.025D
                && Math.abs(horizontalMovement.normalize()
                .dot(perpendicular)) > 0.55D) {
            Vec3 passThrough = horizontalMovement.normalize()
                    .scale(0.42D);
            student.setDeltaMovement(
                    passThrough.x,
                    movement.y,
                    passThrough.z
            );
        }

        student.getNavigation().moveTo(
                destination.x,
                destination.y,
                destination.z,
                1.5D
        );
    }

    @Override
    public void tick() {
        remainingTicks--;

        if (destination == null) {
            return;
        }

        if (student.distanceToSqr(destination) <= 0.8D) {
            remainingTicks = 0;
            return;
        }

        if (remainingTicks % 4 == 0) {
            student.getNavigation().moveTo(
                    destination.x,
                    destination.y,
                    destination.z,
                    1.5D
            );
        }
    }

    @Override
    public void stop() {
        lane = null;
        destination = null;
        remainingTicks = 0;
    }

    private Vec3 chooseEscapeDestination(
            FriendlyFireUtil.FireLane fireLane
    ) {
        Vec3 laneDirection = fireLane.horizontalDirection();
        if (laneDirection.lengthSqr() < 1.0E-8D) {
            return null;
        }

        Vec3 perpendicular = new Vec3(
                -laneDirection.z,
                0.0D,
                laneDirection.x
        );

        Vec3 current = student.position();
        Vec3 left = current.add(
                perpendicular.scale(SIDE_STEP_DISTANCE)
        );
        Vec3 right = current.subtract(
                perpendicular.scale(SIDE_STEP_DISTANCE)
        );

        boolean leftSafe = isSafe(left);
        boolean rightSafe = isSafe(right);

        if (!leftSafe && !rightSafe) {
            return null;
        }
        if (leftSafe && !rightSafe) {
            return left;
        }
        if (rightSafe && !leftSafe) {
            return right;
        }

        Vec3 movement = student.getDeltaMovement();
        Vec3 horizontalMovement = new Vec3(
                movement.x,
                0.0D,
                movement.z
        );

        /*
         * すでに横切り始めている場合は同じ側へ抜ける。
         * 射線上で反転して滞在時間が延びるのを避ける。
         */
        if (horizontalMovement.lengthSqr() > 0.025D) {
            return horizontalMovement.dot(perpendicular) >= 0.0D
                    ? left
                    : right;
        }

        return student.getRandom().nextBoolean()
                ? left
                : right;
    }

    private boolean isSafe(Vec3 position) {
        BlockPos feet = BlockPos.containing(position);
        BlockPos floor = feet.below();

        if (!student.level().getBlockState(feet)
                .getCollisionShape(student.level(), feet).isEmpty()) {
            return false;
        }
        if (!student.level().getBlockState(feet.above())
                .getCollisionShape(student.level(), feet.above()).isEmpty()) {
            return false;
        }
        if (student.level().getBlockState(floor)
                .getCollisionShape(student.level(), floor).isEmpty()) {
            return false;
        }

        return !student.level().getBlockState(floor).is(Blocks.MAGMA_BLOCK)
                && student.level().getFluidState(floor).isEmpty();
    }
}