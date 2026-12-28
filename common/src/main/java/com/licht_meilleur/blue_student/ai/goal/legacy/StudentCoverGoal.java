package com.licht_meilleur.blue_student.ai.goal.legacy;

import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;
import com.licht_meilleur.blue_student.student.StudentAiMode;
import com.licht_meilleur.blue_student.student.StudentTacticalRole;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

public class StudentCoverGoal extends Goal {

    private static final int SEARCH_INTERVAL = 10;
    private static final int MOVE_TIMEOUT = 45;
    private static final int HOLD_TICKS = 30;
    private static final int REUSE_COOLDOWN = 60;
    private static final double[] SEARCH_RADII = {
            3.0D,
            5.0D,
            7.0D
    };

    private final AbstractStudentEntity student;

    private LivingEntity threat;
    private Vec3 coverPosition;
    private int moveTicks;
    private int holdTicks;
    private int cooldownTicks;

    public StudentCoverGoal(AbstractStudentEntity student) {
        this.student = student;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (cooldownTicks > 0) {
            cooldownTicks--;
            return false;
        }

        if (student.level().isClientSide()
                || student.isLifeLockedForGoal()
                || student.isNoGravity()
                || student.tickCount % SEARCH_INTERVAL != 0) {
            return false;
        }

        threat = student.getTarget();
        if (threat == null
                || !threat.isAlive()
                || !student.hasLineOfSight(threat)
                || student.distanceToSqr(threat) < 4.0D * 4.0D
                || !shouldSeekCover()) {
            threat = null;
            return false;
        }

        coverPosition = findCoverPosition(threat);
        return coverPosition != null;
    }

    @Override
    public boolean canContinueToUse() {

        return coverPosition != null
                && threat != null
                && threat.isAlive()
                && student.getTarget() == threat
                && (moveTicks > 0 || holdTicks > 0)
                && !student.isLifeLockedForGoal()
                && isInsideCommandArea(coverPosition);
    }

    @Override
    public void start() {
        moveTicks = MOVE_TIMEOUT;
        holdTicks = 0;
        moveToCover();
    }

    @Override
    public void tick() {
        if (holdTicks > 0) {
            holdTicks--;
            student.getNavigation().stop();
            return;
        }

        moveTicks--;

        if (student.distanceToSqr(coverPosition) <= 1.4D * 1.4D) {
            moveTicks = 0;
            holdTicks = HOLD_TICKS;
            student.getNavigation().stop();
            return;
        }

        if (moveTicks > 0 && moveTicks % 8 == 0) {
            moveToCover();
        }
    }

    @Override
    public void stop() {
        student.getNavigation().stop();
        threat = null;
        coverPosition = null;
        moveTicks = 0;
        holdTicks = 0;
        cooldownTicks = REUSE_COOLDOWN;
    }

    private boolean shouldSeekCover() {
        double healthRatio = student.getHealth()
                / Math.max(1.0D, student.getMaxHealth());
        StudentTacticalRole role = student.getStudentId()
                .getTacticalRole();

        return switch (role) {
            case BACKLINE, SUPPORT -> true;
            case MIDLINE -> healthRatio <= 0.60D;
            case FRONTLINE -> healthRatio <= 0.35D;
        };
    }

    private Vec3 findCoverPosition(LivingEntity enemy) {
        Vec3 origin = student.position();
        Vec3 enemyEye = enemy.getEyePosition();
        Vec3 best = null;
        double bestScore = Double.NEGATIVE_INFINITY;

        for (double radius : SEARCH_RADII) {
            for (int index = 0; index < 16; index++) {
                double angle = Math.PI * 2.0D * index / 16.0D;
                Vec3 candidate = origin.add(
                        Math.cos(angle) * radius,
                        0.0D,
                        Math.sin(angle) * radius
                );

                if (!isSafe(candidate)
                        || !isInsideCommandArea(candidate)
                        || !isHiddenFrom(enemyEye, candidate)) {
                    continue;
                }

                BlockPos blockPosition = BlockPos.containing(candidate);
                if (student.getNavigation().createPath(
                        blockPosition,
                        1
                ) == null) {
                    continue;
                }

                double enemyDistance = candidate.distanceTo(enemy.position());
                double moveDistance = candidate.distanceTo(origin);
                double score = enemyDistance * 0.35D - moveDistance;

                if (score > bestScore) {
                    bestScore = score;
                    best = new Vec3(
                            blockPosition.getX() + 0.5D,
                            blockPosition.getY(),
                            blockPosition.getZ() + 0.5D
                    );
                }
            }
        }

        return best;
    }

    private boolean isHiddenFrom(
            Vec3 enemyEye,
            Vec3 candidate
    ) {
        Vec3 candidateBody = candidate.add(
                0.0D,
                student.getBbHeight() * 0.6D,
                0.0D
        );

        HitResult hit = student.level().clip(new ClipContext(
                enemyEye,
                candidateBody,
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                student
        ));

        return hit.getType() == HitResult.Type.BLOCK;
    }

    private boolean isInsideCommandArea(
            Vec3 candidate
    ) {
        if (student.getEffectiveAiMode()
                != StudentAiMode.SECURITY) {
            return true;
        }

        BlockPos center =
                student.getEffectiveSecurityPos();

        if (center == null) {
            return true;
        }

        return candidate.distanceToSqr(
                center.getX() + 0.5D,
                center.getY(),
                center.getZ() + 0.5D
        ) <= 14.0D * 14.0D;
    }

    private boolean isSafe(Vec3 position) {
        BlockPos feet = BlockPos.containing(position);
        BlockPos floor = feet.below();

        return student.level().getBlockState(feet)
                .getCollisionShape(student.level(), feet).isEmpty()
                && student.level().getBlockState(feet.above())
                .getCollisionShape(student.level(), feet.above()).isEmpty()
                && !student.level().getBlockState(floor)
                .getCollisionShape(student.level(), floor).isEmpty()
                && student.level().getFluidState(feet).isEmpty()
                && student.level().getFluidState(floor).isEmpty();
    }

    private void moveToCover() {
        student.getNavigation().moveTo(
                coverPosition.x,
                coverPosition.y,
                coverPosition.z,
                1.35D
        );
    }
}