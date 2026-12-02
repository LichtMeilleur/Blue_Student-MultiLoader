package com.licht_meilleur.blue_student.ai;

import com.licht_meilleur.blue_student.ai.prediction.EnemyIntentAnalyzer;
import com.licht_meilleur.blue_student.ai.prediction.EnemyIntentRead;
import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;
import com.licht_meilleur.blue_student.entity.HoshinoEntity;
import com.licht_meilleur.blue_student.student.IStudentEntity;
import com.licht_meilleur.blue_student.student.StudentAiMode;
import com.licht_meilleur.blue_student.student.StudentForm;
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
    private static final double STEP_SPEED = 0.95D;
    private static final double MAX_DROP = 2.0;

    private int lastEvadeStartAge = -999999;


    private static final int EVADE_GLOBAL_COOLDOWN = 40;

    private static final int EMERGENCY_EVADE_COOLDOWN = 12;

    /*
     * 被弾したことを一時的に記憶する。
     */
    private static final int DAMAGE_MEMORY_TICKS = 25;

    /*
     * 敵からの危険な接近を認識する距離。
     */
    private static final double MELEE_DANGER_RANGE = 4.5D;

    private static final double GUARD_RADIUS = 14.0;


    private int lastHurtAge = -999999;

    private int lastHandledHurtAge = -999999;

    private boolean wasHurt = false;

    private float previousHealth = -1.0F;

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

        /*
         * 空中やノックバック中であっても、
         * 被弾した事実は記憶する。
         */
        observeDamage();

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
                || !mob.onGround()
                || mob.isPassenger()) {

            return false;
        }

        target = mob.getTarget();

        if (target == null || !target.isAlive()) {

            target = findNearestHostile();
        }

        if (target == null
                || !target.isAlive()) {

            return false;
        }

        if (!StudentCombatArea.isTargetInsideArea(
                student,
                target
        )) {

            return false;
        }

        /*
         * ホシノは盾で正面の攻撃を
         * 防げる場合、迎撃を優先する。
         */
        if (mob instanceof HoshinoEntity hoshino
                && hoshino.getForm() != StudentForm.BR
                && hoshino.isGuarding()
                && !(target instanceof Creeper)) {

            EnemyIntentRead guardRead =
                    EnemyIntentAnalyzer.analyze(
                            mob,
                            target
                    );

            if (!hasRecentUnhandledDamage()
                    && guardRead.targetingSelf) {

                return false;
            }
        }

        double dist = mob.distanceTo(target);

        EnemyIntentRead read =
                EnemyIntentAnalyzer.analyze(
                        mob,
                        target
                );

        boolean recentDamage =
                hasRecentUnhandledDamage();

        /*
         * 爆発の危険。
         */
        boolean explosionDanger =
                target instanceof Creeper
                        && dist <= 6.0D;

        /*
         * 敵がこちらに向かって
         * 危険な距離まで接近している。
         */
        boolean approachingDanger =
                dist <= MELEE_DANGER_RANGE
                        && read.closingIn
                        && (
                        read.targetingSelf
                                || read.targetFacingSelf
                );

        /*
         * 接近されている状態で被弾した。
         */
        boolean damageDanger =
                recentDamage
                        && dist <= 8.0D;

        /*
         * 既に攻撃される寸前まで
         * 接近されている。
         */
        boolean criticalDistance =
                dist <= 2.5D
                        && read.targetingSelf;

        boolean emergency =
                explosionDanger
                        || damageDanger
                        || criticalDistance;

        int requiredCooldown =
                emergency
                        ? EMERGENCY_EVADE_COOLDOWN
                        : EVADE_GLOBAL_COOLDOWN;

        if (mob.tickCount - lastEvadeStartAge
                < requiredCooldown) {

            return false;
        }

        return emergency || approachingDanger;
    }


    private void observeDamage() {

        float health = mob.getHealth();

        boolean damaged =
                previousHealth >= 0.0F
                        && health < previousHealth;

        boolean hurt = mob.hurtTime > 0;

        if (damaged || (hurt && !wasHurt)) {

            lastHurtAge = mob.tickCount;
        }

        previousHealth = health;

        wasHurt = hurt;
    }

    private boolean hasRecentUnhandledDamage() {

        return lastHurtAge != lastHandledHurtAge

                && mob.tickCount - lastHurtAge
                <= DAMAGE_MEMORY_TICKS;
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

        lastEvadeStartAge = mob.tickCount;

        lastHandledHurtAge = lastHurtAge;

        student.setEvading(true);
    }

    @Override
    public void stop() {

        evadeTicks = 0;

        stepCooldown = 0;

        target = null;

        student.setEvading(false);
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

            double currentDistance =
                    start.distanceTo(target.position());

            double nextDistance =
                    desired.distanceTo(target.position());

            double distanceGain =
                    nextDistance - currentDistance;

            /*
             * 敵に近づく回避先は除外する。
             */
            if (distanceGain < -0.25D) {
                continue;
            }

            Vec3 actualDirection =
                    desired.subtract(start);

            actualDirection = new Vec3(
                    actualDirection.x,
                    0.0D,
                    actualDirection.z
            );

            if (actualDirection.lengthSqr() < 0.25D) {
                continue;
            }

            actualDirection = actualDirection.normalize();

            /*
             * 回避経路の途中に壁や穴がないか確認。
             */
            if (!isSafeEvadeRoute(start, desired)) {
                continue;
            }

            double open = opennessScore(
                    start,
                    actualDirection,
                    3.0D
            );

            double backwardAlignment =
                    actualDirection.dot(
                            forward.scale(-1.0D)
                    );

            double score =
                    open * 1.5D
                            + distanceGain * 3.0D
                            + backwardAlignment * 1.5D;

            if (score > bestScore) {
                bestScore = score;
                bestDir = actualDirection;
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

    private boolean isSafeEvadeRoute(
            Vec3 start,
            Vec3 destination
    ) {

        Vec3 offset =
                destination.subtract(start);

        int steps = Math.max(
                1,
                (int) Math.ceil(
                        offset.length() / 0.35D
                )
        );

        var level = mob.level();

        for (int i = 1; i <= steps; i++) {

            double progress =
                    (double) i / steps;

            Vec3 movement =
                    offset.scale(progress);

            Vec3 position =
                    start.add(movement);

            BlockPos feet =
                    BlockPos.containing(position);

            if (!level.hasChunkAt(feet)) {
                return false;
            }

            if (!level.noCollision(
                    mob,
                    mob.getBoundingBox().move(
                            movement.x,
                            movement.y,
                            movement.z
                    )
            )) {

                return false;
            }

            BlockPos floor = feet.below();

            if (level.getBlockState(floor)
                    .getCollisionShape(level, floor)
                    .isEmpty()) {

                return false;
            }

            if (isDangerousFloor(floor)) {
                return false;
            }

            if (!level.getFluidState(feet).isEmpty()) {
                return false;
            }
        }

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

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }
}