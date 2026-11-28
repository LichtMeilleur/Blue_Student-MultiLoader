package com.licht_meilleur.blue_student.ai;

import com.licht_meilleur.blue_student.ai.prediction.EnemyIntentAnalyzer;
import com.licht_meilleur.blue_student.ai.prediction.EnemyIntentRead;
import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;
import com.licht_meilleur.blue_student.student.IStudentEntity;
import com.licht_meilleur.blue_student.student.StudentAiMode;
import com.licht_meilleur.blue_student.weapon.WeaponSpec;
import com.licht_meilleur.blue_student.weapon.WeaponSpecs;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

public class StudentEvadeGoal extends Goal {

    private final PathfinderMob mob;
    private final IStudentEntity student;

    private LivingEntity target;

    private int evadeTicks = 0;
    private int stepCooldown = 0;

    private static final int EVADE_DURATION = 10;
    private static final int STEP_COOLDOWN = 60;
    private static final double STEP_DIST = 3.0;
    private static final double STEP_SPEED = 0.65D;
    private static final double MAX_DROP = 2.0;

    private static final int EVADE_GLOBAL_COOLDOWN = 60;
    private int lastEvadeStartAge = -999999;

    private static final double GUARD_RADIUS = 14.0;

    public StudentEvadeGoal(PathfinderMob mob, IStudentEntity student) {
        this.mob = mob;
        this.student = student;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {

        if (mob.level().isClientSide()) {
            return false;
        }

        if (mob instanceof AbstractStudentEntity ase) {

            if (ase.isLifeLockedForGoal()
                    || ase.isBrActionActiveServer()) {

                return false;
            }
        }

        if (!StudentCombatArea.canCombat(
                mob,
                student
        )) {
            return false;
        }

        if (mob.isNoGravity()
                || !mob.onGround()) {
            return false;
        }

        if (mob.tickCount - lastEvadeStartAge
                < EVADE_GLOBAL_COOLDOWN) {

            return false;
        }

        target = mob.getTarget();

        if (target == null || !target.isAlive()) {

            target = findNearestHostile();
        }

        if (target == null) {
            return false;
        }

        if (!StudentCombatArea.isTargetInsideArea(
                student,
                target
        )) {
            return false;
        }

        double dist = mob.distanceTo(target);

        if (target instanceof Creeper
                && dist <= 5.0D) {

            return true;
        }

        EnemyIntentRead read =
                EnemyIntentAnalyzer.analyze(
                        mob,
                        target
                );

        /*
         * 距離だけではなく、接近動作や
         * 攻撃の危険性によって回避。
         */
        return dist <= 3.0D
                && read.meleeThreat >= 0.65D
                && read.targetingSelf
                && (
                read.closingIn
                        || mob.hurtTime > 0
        );
    }

    @Override
    public boolean canContinueToUse() {
        /*
         * 退避先がない場所でこのGoalを保持し続けると、
         * MOVEとLOOKを占有して射撃AIまで止めてしまう。
         * 10tickの回避動作が終わったら必ず明け渡し、
         * 次の60tickは再発動クールダウン中に迎撃可能にする。
         */
        return evadeTicks > 0
                && target != null
                && target.isAlive();
    }

    @Override
    public void start() {
        mob.getNavigation().stop();
        evadeTicks = EVADE_DURATION;
        stepCooldown = 0;
        student.setEvading(true);
    }

    @Override
    public void stop() {
        evadeTicks = 0;
        stepCooldown = 0;
        target = null;
        student.setEvading(false);
        lastEvadeStartAge = mob.tickCount;
    }

    @Override
    public void tick() {
        if (evadeTicks > 0) evadeTicks--;
        if (stepCooldown > 0) stepCooldown--;

        if (stepCooldown == 0) {

            boolean stepped = tryStep8DirFreeSpace();

            if (stepped) {

                stepCooldown = STEP_COOLDOWN;

            } else {

                /*
                 * 回避先が存在しなければ、
                 * 直ちに通常戦闘へ戻す。
                 */
                evadeTicks = 0;

                return;
            }
        }

        if (mob.horizontalCollision && mob.onGround()) {
            mob.getJumpControl().jump();
            if (mob instanceof AbstractStudentEntity se) {
                se.requestJump();
            }
        }
    }

    private boolean tryStep8DirFreeSpace() {
        float yaw = mob.getYRot();
        Vec3 forward =
                target.position().subtract(
                        mob.position()
                );

        forward = new Vec3(
                forward.x,
                0.0D,
                forward.z
        );

        if (forward.lengthSqr() < 1.0E-6D) {

            forward = yawToDir(mob.getYRot());

        } else {

            forward = forward.normalize();
        }

        Vec3 right = new Vec3(
                -forward.z,
                0.0D,
                forward.x
        );

        Vec3[] dirs = new Vec3[] {
                forward.scale(-1.0),
                forward.scale(-1.0).add(right).normalize(),
                forward.scale(-1.0).subtract(right).normalize(),
                right,
                right.scale(-1.0),
                forward.scale(-0.5).add(right).normalize(),
                forward.scale(-0.5).subtract(right).normalize(),
                forward
        };

        Vec3 start = mob.position();

        Vec3 bestDir = null;
        Vec3 bestPos = null;
        double bestScore = Double.NEGATIVE_INFINITY;

        for (Vec3 d : dirs) {
            Vec3 desired = start.add(d.scale(STEP_DIST));
            desired = clampToGuardAreaIfNeeded(desired);

            if (!isSafeStepDestination(start, desired)) continue;

            double open = opennessScore(start, d, 3.0);
            double align = d.dot(forward.scale(-1.0));

            double score = open * 2.0 + align * 0.2;

            if (score > bestScore) {
                bestScore = score;
                bestDir = d;
                bestPos = desired;
            }
        }

        if (bestDir == null || bestPos == null) return false;

        mob.setDeltaMovement(bestDir.x * STEP_SPEED, mob.getDeltaMovement().y, bestDir.z * STEP_SPEED);

        if (mob instanceof AbstractStudentEntity se) {
            se.requestDodge();
        }

        mob.getNavigation().moveTo(bestPos.x, bestPos.y, bestPos.z, 1.2);
        return true;
    }

    private Vec3 yawToDir(float yawDeg) {
        double rad = Math.toRadians(yawDeg);
        double x = -Math.sin(rad);
        double z = Math.cos(rad);
        return new Vec3(x, 0, z).normalize();
    }

    private double opennessScore(Vec3 start, Vec3 dir, double rayDistance) {
        var w = mob.level();
        double score = 0.0;

        Vec3 d = new Vec3(dir.x, 0, dir.z);
        if (d.lengthSqr() < 1e-6) return 0.0;
        d = d.normalize();

        for (double t = 0.5; t <= rayDistance; t += 0.5) {
            Vec3 p = start.add(d.scale(t));
            BlockPos bp = BlockPos.containing(p.x, p.y, p.z);

            if (!w.getBlockState(bp).getCollisionShape(w, bp).isEmpty()) score -= 2.0;
            if (!w.getBlockState(bp.above()).getCollisionShape(w, bp.above()).isEmpty()) score -= 2.0;

            if (w.getBlockState(bp).isAir() && w.getBlockState(bp.above()).isAir()) score += 1.0;
        }

        return score;
    }

    private Vec3 clampToGuardAreaIfNeeded(
            Vec3 desired
    ) {

        return StudentCombatArea.clampMovePosition(
                student,
                desired
        );
    }

    private boolean isSafeStepDestination(Vec3 from, Vec3 to) {
        var w = mob.level();
        BlockPos bp = BlockPos.containing(to.x, to.y, to.z);

        double dy = from.y - to.y;
        if (dy > MAX_DROP) return false;

        BlockPos below = bp.below();
        if (isDangerousFloor(below)) return false;

        if (w.getBlockState(below).isAir()) return false;
        if (w.getBlockState(below).getCollisionShape(w, below).isEmpty()) return false;

        if (!w.getBlockState(bp).isAir()) return false;
        if (!w.getBlockState(bp.above()).isAir()) return false;

        var shape = w.getBlockState(bp).getCollisionShape(w, bp);
        return shape.isEmpty();
    }

    private LivingEntity findNearestHostile() {
        WeaponSpec spec = WeaponSpecs.forStudent(student.getStudentId());
        AABB box = mob.getBoundingBox().inflate(Math.max(10.0, spec.range));

        return mob.level().getEntitiesOfClass(LivingEntity.class, box, e ->
                        e.isAlive() && e instanceof Monster)
                .stream()
                .min(Comparator.comparingDouble(mob::distanceToSqr))
                .orElse(null);
    }

    private List<LivingEntity> findCloseThreats(double r) {
        AABB box = mob.getBoundingBox().inflate(r);
        return mob.level().getEntitiesOfClass(LivingEntity.class, box, e ->
                e.isAlive() && e instanceof Monster
        );
    }

    private double dangerScoreAt(Vec3 pos, List<LivingEntity> threats) {
        double score = 0.0;
        for (LivingEntity e : threats) {
            double d2 = e.distanceToSqr(pos);
            score += 1.0 / Math.max(0.25, d2);
        }
        return score;
    }

    private boolean isDangerousFloor(BlockPos below) {
        var w = mob.level();
        BlockState st = w.getBlockState(below);

        if (st.is(Blocks.MAGMA_BLOCK)) return true;
        return !w.getFluidState(below).isEmpty() && w.getFluidState(below).is(Fluids.LAVA);
    }
}