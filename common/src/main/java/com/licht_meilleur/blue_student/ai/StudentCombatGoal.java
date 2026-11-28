package com.licht_meilleur.blue_student.ai;

import com.licht_meilleur.blue_student.ai.prediction.EnemyIntentAnalyzer;
import com.licht_meilleur.blue_student.ai.prediction.EnemyIntentRead;
import com.licht_meilleur.blue_student.ai.tactical.StudentCombatIntent;
import com.licht_meilleur.blue_student.ai.tactical.StudentCombatMovement;
import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;
import com.licht_meilleur.blue_student.entity.HinaEntity;
import com.licht_meilleur.blue_student.student.IStudentEntity;
import com.licht_meilleur.blue_student.student.StudentAiMode;
import com.licht_meilleur.blue_student.student.StudentForm;
import com.licht_meilleur.blue_student.student.StudentTacticalRole;
import com.licht_meilleur.blue_student.weapon.WeaponSpec;
import com.licht_meilleur.blue_student.weapon.WeaponSpecs;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.EnumSet;

public class StudentCombatGoal extends Goal {

    private final PathfinderMob mob;
    private final IStudentEntity student;

    private int cooldown = 0;
    private LivingEntity target;

    private static final double COMBAT_CHASE_SPEED = 1.35;
    private static final double COMBAT_AIM_SPEED = 1.10;

    private static final int REPATH_INTERVAL = 16;
    private int repathCooldown = 0;

    /*
     * 適正距離へ移動できないとき、その場で迎撃するための状態。
     * 12tickほとんど位置が変わらなければ、60tickだけ位置調整を諦める。
     */
    private static final int REPOSITION_STALL_THRESHOLD = 12;
    private static final int INTERCEPT_DURATION = 60;
    private static final double REPOSITION_PROGRESS_SQUARED = 0.35D * 0.35D;

    private int repositionStallTicks = 0;
    private int interceptTicks = 0;
    private Vec3 lastRepositionCheckPos;

    private static final double GUARD_RADIUS = 16.0;

    private int combatLockTicks = 0;


    private StudentCombatIntent combatIntent =
            StudentCombatIntent.HOLD_AND_FIRE;

    private int intentTicks = 0;

    private static final int HOLD_DURATION = 30;

    private static final int STRAFE_DURATION = 20;

    private static final int RETREAT_DURATION = 20;

    private static final int APPROACH_DURATION = 20;

    private static final int LAST_STAND_DURATION = 60;

    public StudentCombatGoal(PathfinderMob mob, IStudentEntity student) {
        this.mob = mob;
        this.student = student;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    private boolean isBr() {
        return (student instanceof AbstractStudentEntity ase)
                && ase.getForm() == StudentForm.BR;
    }

    @Override
    public boolean canUse() {

        if (isBr()) {
            return false;
        }

        if (!(mob.level() instanceof ServerLevel)) {
            return false;
        }

        if (mob instanceof AbstractStudentEntity se
                && se.isLifeLockedForGoal()) {
            return false;
        }

        StudentAiMode mode = getEffectiveMode();

        if (mode != StudentAiMode.FOLLOW
                && mode != StudentAiMode.SECURITY) {
            return false;
        }

        if (isOutsideOwnerCombatRange()) {
            target = null;
            mob.setTarget(null);
            return false;
        }

        LivingEntity found = findTarget();

        if (found == null || !found.isAlive()) {
            target = null;
            mob.setTarget(null);
            return false;
        }

        target = found;
        mob.setTarget(target);

        return true;
    }

    @Nullable
    private Player resolveOwner() {
        if (student instanceof AbstractStudentEntity se) {
            Player p = se.getOwnerPlayer();
            if (p != null) return p;
        }
        return null;
    }

    @Override
    public boolean canContinueToUse() {

        if (isBr()) {
            return false;
        }

        if (!(mob.level() instanceof ServerLevel)) {
            return false;
        }

        if (mob instanceof AbstractStudentEntity se
                && se.isLifeLockedForGoal()) {
            return false;
        }

        StudentAiMode mode = getEffectiveMode();

        if (mode != StudentAiMode.FOLLOW
                && mode != StudentAiMode.SECURITY) {
            return false;
        }

        if (target == null || !target.isAlive()) {
            return false;
        }

        if (isOutsideOwnerCombatRange()) {
            return false;
        }

        if (!isWithinGuardRange(target)) {
            return false;
        }

        WeaponSpec spec =
                WeaponSpecs.forStudent(
                        student.getStudentId()
                );

        double keep = spec.range + 8.0D;

        return mob.distanceToSqr(target)
                <= keep * keep;
    }

    @Override
    public void start() {

        repathCooldown = 0;

        resetRepositionTracking();

        interceptTicks = 0;

        combatIntent =
                StudentCombatIntent.HOLD_AND_FIRE;

        intentTicks = 0;
    }

    @Override
    public void stop() {

        if (mob.getTarget() == target) {
            mob.setTarget(null);
        }

        target = null;

        mob.getNavigation().stop();

        resetRepositionTracking();

        interceptTicks = 0;

        intentTicks = 0;

        combatIntent =
                StudentCombatIntent.HOLD_AND_FIRE;
    }

    @Override
    public void tick() {

        if (!(mob.level() instanceof ServerLevel)) {
            return;
        }

        if (cooldown > 0) {
            cooldown--;
        }

        if (intentTicks > 0) {
            intentTicks--;
        }

        if (target == null
                || !target.isAlive()
                || !isWithinGuardRange(target)) {

            target = findTarget();

            mob.setTarget(target);

            mob.getNavigation().stop();

            intentTicks = 0;

            resetRepositionTracking();

            return;
        }

        WeaponSpec spec = WeaponSpecs.forStudent(
                student.getStudentId()
        );

        double dist = mob.distanceTo(target);

        boolean canSee =
                mob.getSensing()
                        .hasLineOfSight(target);

        boolean canAttack =
                canSee && dist <= spec.range;

        EnemyIntentRead read =
                EnemyIntentAnalyzer.analyze(
                        mob,
                        target
                );

        /*
         * 射撃と移動を独立して処理する。
         *
         * 移動中であることを理由に
         * 射撃処理を終了しない。
         */
        tickCombatMovement(
                spec,
                read,
                canAttack
        );

        /*
         * 弾切れの場合は敵との距離に
         * 関係なくリロードする。
         */
        if (!spec.infiniteAmmo) {

            if (student.isReloading()) {

                student.tickReload(spec);

                return;
            }

            if (student.getAmmoInMag() <= 0) {

                student.startReload(spec);

                return;
            }

            /*
             * 予備リロードは
             * 安全な状況でのみ行う。
             */
            if (student.getAmmoInMag()
                    <= spec.reloadStartAmmo
                    && !isImmediateDanger(read)) {

                student.startReload(spec);

                return;
            }
        }

        if (!canAttack) {
            return;
        }

        student.requestLookTarget(
                target,
                50,
                2
        );

        if (cooldown > 0) {
            return;
        }

        if (!student.hasQueuedFire()) {

            student.queueFire(target);

            cooldown =
                    Math.max(
                            1,
                            spec.cooldownTicks
                    );
        }
    }

    private void tickCombatMovement(
            WeaponSpec spec,
            EnemyIntentRead read,
            boolean canAttack
    ) {

        /*
         * ヒナの飛行移動は専用Goalに任せる。
         */
        if (mob instanceof HinaEntity hina
                && hina.isFlying()) {
            return;
        }

        boolean immediateDanger =
                isImmediateDanger(read);

        /*
         * 迎撃中は必要以上に移動を再試行しない。
         *
         * ただし爆発の危険や射線消失時は再評価する。
         */
        if (combatIntent
                == StudentCombatIntent.LAST_STAND
                && intentTicks > 0
                && canAttack
                && !isExplosionDanger()) {

            mob.getNavigation().stop();

            return;
        }

        /*
         * 射線を失った場合や敵が射程外へ
         * 移動した場合は接近を再評価。
         */
        if (!canAttack
                && combatIntent
                != StudentCombatIntent.APPROACH) {

            intentTicks = 0;
        }

        if (immediateDanger
                && combatIntent
                != StudentCombatIntent.RETREAT) {

            intentTicks = 0;
        }

        /*
         * 現在の移動が進んでいない場合は
         * 行き止まりとして迎撃へ移行。
         */
        if (isMovingIntent()) {

            if (mob.getNavigation().isDone()) {

                intentTicks = 0;

            } else if (updateRepositionStall()) {

                if (canAttack) {

                    beginLastStand();

                    return;
                }

                intentTicks = 0;
            }
        }

        /*
         * 一度決めた行動は一定時間維持。
         */
        if (intentTicks > 0) {
            return;
        }

        resetRepositionTracking();

        StudentCombatIntent next =
                decideCombatIntent(
                        spec,
                        read,
                        canAttack
                );

        applyCombatIntent(
                next,
                spec,
                canAttack
        );
    }

    private StudentCombatIntent decideCombatIntent(
            WeaponSpec spec,
            EnemyIntentRead read,
            boolean canAttack
    ) {

        StudentTacticalRole role =
                student.getStudentId()
                        .getTacticalRole();

        /*
         * 爆発の危険からは優先的に離れる。
         */
        if (isExplosionDanger()) {

            return StudentCombatIntent.RETREAT;
        }

        /*
         * 近接攻撃が差し迫っている。
         */
        if (isImmediateDanger(read)) {

            if (role == StudentTacticalRole.FRONTLINE
                    && canAttack
                    && mob.getHealth()
                    > mob.getMaxHealth() * 0.5F) {

                /*
                 * 前衛は多少接近されても迎撃する。
                 */
                return StudentCombatIntent.HOLD_AND_FIRE;
            }

            return StudentCombatIntent.RETREAT;
        }

        /*
         * 射撃できない場合に限り接近を検討。
         */
        if (!canAttack) {

            return StudentCombatIntent.APPROACH;
        }

        /*
         * 射撃圧が高い場合は横移動。
         */
        if (read.targetingSelf
                && read.rangedThreat >= 0.60D) {

            return StudentCombatIntent.STRAFE;
        }

        /*
         * リロード中は位置調整を行いやすくする。
         */
        if (student.isReloading()
                && read.closingIn) {

            return StudentCombatIntent.RETREAT;
        }

        /*
         * 適正距離から多少外れていても、
         * 射撃可能なら基本的にはその場で戦う。
         */
        if (role == StudentTacticalRole.BACKLINE
                || role == StudentTacticalRole.SUPPORT) {

            if (read.distance < spec.preferredMinRange
                    && read.closingIn
                    && read.targetingSelf) {

                return StudentCombatIntent.RETREAT;
            }
        }

        /*
         * 適度に横移動を混ぜる。
         */
        if (read.targetingSelf
                && mob.getRandom().nextFloat() < 0.25F) {

            return StudentCombatIntent.STRAFE;
        }

        return StudentCombatIntent.HOLD_AND_FIRE;
    }

    private void applyCombatIntent(
            StudentCombatIntent next,
            WeaponSpec spec,
            boolean canAttack
    ) {

        combatIntent = next;

        switch (next) {

            case HOLD_AND_FIRE -> {

                mob.getNavigation().stop();

                intentTicks = HOLD_DURATION;
            }

            case STRAFE, RETREAT, APPROACH -> {

                StudentCombatMovement.MoveCandidate move =
                        StudentCombatMovement.findCombatPosition(
                                mob,
                                student,
                                target,
                                next,
                                spec.range
                        );

                if (move == null) {

                    if (canAttack) {

                        beginLastStand();

                    } else {

                        /*
                         * 射撃できない場合は
                         * 少し待って再探索。
                         */
                        mob.getNavigation().stop();

                        intentTicks = 10;
                    }

                    return;
                }

                double speed = next
                        == StudentCombatIntent.STRAFE
                        ? COMBAT_AIM_SPEED
                        : COMBAT_CHASE_SPEED;

                boolean moving =
                        mob.getNavigation().moveTo(
                                move.path(),
                                speed
                        );

                if (!moving) {

                    if (canAttack) {

                        beginLastStand();

                    } else {

                        intentTicks = 10;
                    }

                    return;
                }

                intentTicks = switch (next) {

                    case STRAFE -> STRAFE_DURATION;

                    case RETREAT -> RETREAT_DURATION;

                    default -> APPROACH_DURATION;
                };
            }

            default -> {

                mob.getNavigation().stop();

                intentTicks = HOLD_DURATION;
            }
        }
    }

    private boolean isMovingIntent() {

        return combatIntent == StudentCombatIntent.APPROACH
                || combatIntent == StudentCombatIntent.RETREAT
                || combatIntent == StudentCombatIntent.STRAFE;
    }

    private boolean isImmediateDanger(
            EnemyIntentRead read
    ) {

        if (isExplosionDanger()) {
            return true;
        }

        /*
         * 単なる適正距離ではなく、
         * 実際の近接攻撃の危険性で判断する。
         */
        return read.distance <= 2.8D
                && read.meleeThreat >= 0.65D
                && (
                read.targetingSelf
                        || read.targetFacingSelf
        );
    }

    private boolean isExplosionDanger() {

        return target instanceof Creeper
                && mob.distanceToSqr(target)
                <= 6.0D * 6.0D;
    }

    private void beginLastStand() {

        combatIntent =
                StudentCombatIntent.LAST_STAND;

        intentTicks = LAST_STAND_DURATION;

        mob.getNavigation().stop();

        resetRepositionTracking();
    }

    private boolean tryMoveTowardTarget(double speed, WeaponSpec spec) {
        if (repathCooldown > 0) return true;
        repathCooldown = REPATH_INTERVAL;

        Vec3 to = target.position().subtract(mob.position());
        to = new Vec3(to.x, 0, to.z);
        if (to.lengthSqr() < 1.0e-6) return false;

        Vec3 dir = to.normalize();
        double want = Math.max(spec.preferredMinRange + 0.5, Math.min(spec.preferredMaxRange, spec.range - 0.5));
        Vec3 desired = target.position().subtract(dir.scale(want));

        desired = clampToGuardAreaIfNeeded(desired);

        return mob.getNavigation().moveTo(
                desired.x,
                desired.y,
                desired.z,
                speed
        );
    }


    private LivingEntity findTarget() {

        WeaponSpec spec =
                WeaponSpecs.forStudent(
                        student.getStudentId()
                );

        AABB box = mob.getBoundingBox()
                .inflate(spec.range + 8.0D);

        return mob.level()
                .getEntitiesOfClass(
                        LivingEntity.class,
                        box,
                        entity ->
                                entity.isAlive()
                                        && entity instanceof Monster
                                        && isWithinGuardRange(entity)
                )
                .stream()
                .min(
                        Comparator.comparingDouble(
                                mob::distanceToSqr
                        )
                )
                .orElse(null);
    }

    private boolean tryMoveAwayFromTarget(double speed, WeaponSpec spec) {
        if (repathCooldown > 0) return true;
        repathCooldown = REPATH_INTERVAL;

        Vec3 away = mob.position().subtract(target.position());
        away = new Vec3(away.x, 0, away.z);
        if (away.lengthSqr() < 1.0e-6) return false;

        Vec3 dir = away.normalize();
        Vec3 desired = mob.position().add(dir.scale(6.0));
        desired = clampToGuardAreaIfNeeded(desired);

        Vec3 pos = DefaultRandomPos.getPosTowards(mob, 12, 7, desired, Math.PI / 2);
        if (pos == null) pos = desired;
        pos = clampToGuardAreaIfNeeded(pos);

        return mob.getNavigation().moveTo(
                pos.x,
                pos.y,
                pos.z,
                speed
        );
    }

    private boolean updateRepositionStall() {
        Vec3 current = mob.position();

        if (lastRepositionCheckPos == null) {
            lastRepositionCheckPos = current;
            repositionStallTicks = 0;
            return false;
        }

        double dx = current.x - lastRepositionCheckPos.x;
        double dz = current.z - lastRepositionCheckPos.z;
        double horizontalProgressSquared = dx * dx + dz * dz;

        if (horizontalProgressSquared
                >= REPOSITION_PROGRESS_SQUARED) {
            lastRepositionCheckPos = current;
            repositionStallTicks = 0;
            return false;
        }

        repositionStallTicks++;
        return repositionStallTicks
                >= REPOSITION_STALL_THRESHOLD;
    }

    private void beginIntercept() {
        interceptTicks = INTERCEPT_DURATION;
        mob.getNavigation().stop();
        resetRepositionTracking();
    }

    private void resetRepositionTracking() {
        repositionStallTicks = 0;
        lastRepositionCheckPos = null;
    }

    private void tryTriggerSkill(WeaponSpec spec, double dist) {
        if (!(mob instanceof AbstractStudentEntity se)) return;
        if (!se.canStartSkill()) return;
        if (mob.tickCount % 200 != 0) return;
        se.startSkillNow();
    }

    private StudentAiMode getEffectiveMode() {

        return StudentCombatArea.getEffectiveMode(
                student
        );
    }

    @Nullable
    private BlockPos getEffectiveGuardPosition() {

        return StudentCombatArea.getGuardPosition(
                student
        );
    }

    private boolean isOutsideOwnerCombatRange() {

        return !StudentCombatArea.canCombat(
                mob,
                student
        );
    }

    private boolean isWithinGuardRange(
            LivingEntity entity
    ) {
        return StudentCombatArea.isTargetInsideArea(
                student,
                entity
        );
    }

    private Vec3 clampToGuardAreaIfNeeded(
            Vec3 desired
    ) {
        return StudentCombatArea.clampMovePosition(
                student,
                desired
        );
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }
}