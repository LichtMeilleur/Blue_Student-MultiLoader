package com.licht_meilleur.blue_student.ai;

import com.licht_meilleur.blue_student.ai.brain.StudentBrainPlan;
import com.licht_meilleur.blue_student.ai.brain.StudentMovementMode;
import com.licht_meilleur.blue_student.ai.brain.StudentThoughtDomain;
import com.licht_meilleur.blue_student.ai.tactical.StudentFireLaneSensor;
import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;
import com.licht_meilleur.blue_student.entity.HikariEntity;
import com.licht_meilleur.blue_student.entity.HinaEntity;
import com.licht_meilleur.blue_student.entity.NozomiEntity;
import com.licht_meilleur.blue_student.student.IStudentEntity;
import com.licht_meilleur.blue_student.student.LookRequest;
import com.licht_meilleur.blue_student.student.StudentAiMode;
import com.licht_meilleur.blue_student.student.StudentBrAction;
import com.licht_meilleur.blue_student.student.StudentForm;
import com.licht_meilleur.blue_student.weapon.HitscanWeaponAction;
import com.licht_meilleur.blue_student.weapon.ProjectileWeaponAction;
import com.licht_meilleur.blue_student.weapon.ShotgunHitscanWeaponAction;
import com.licht_meilleur.blue_student.weapon.WeaponAction;
import com.licht_meilleur.blue_student.weapon.WeaponSpec;
import com.licht_meilleur.blue_student.weapon.WeaponSpecs;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

public class StudentAimGoal extends Goal {

    private final PathfinderMob mob;
    private final IStudentEntity student;

    private final WeaponAction projectileAction = new ProjectileWeaponAction();
    private final WeaponAction hitscanAction = new HitscanWeaponAction();
    private final WeaponAction shotgunHitscanAction = new ShotgunHitscanWeaponAction();

    private LivingEntity fireTarget;
    private IStudentEntity.FireChannel fireChannel = IStudentEntity.FireChannel.MAIN;
    private int aimTicks;

    private static final int AIM_TICKS = 1;

    private LookRequest activeLook;

    private final boolean domainControlled;

    public StudentAimGoal(

            PathfinderMob mob,

            IStudentEntity student
    ) {

        this(mob, student, false);
    }

    public StudentAimGoal(

            PathfinderMob mob,

            IStudentEntity student,

            boolean domainControlled
    ) {

        this.mob = mob;

        this.student = student;

        this.domainControlled = domainControlled;

        this.setFlags(

                EnumSet.of(Flag.LOOK)
        );
    }

    @Override
    public boolean canUse() {

        if (shouldSuspendAimForMovement()) {

            return false;
        }

        if (mob.level().isClientSide()) {
            return false;
        }

        if (mob instanceof AbstractStudentEntity se
                && se.isLifeLockedForGoal()) {
            return false;
        }

        StudentAiMode mode =
                StudentCombatArea.getEffectiveMode(
                        student
                );

        if (mode != StudentAiMode.FOLLOW
                && mode != StudentAiMode.SECURITY) {
            return false;
        }

        LivingEntity target = mob.getTarget();

        return target != null

                && target.isAlive()

                && target.level() == mob.level()

                && StudentCombatArea.isTargetInsideArea(
                student,
                target
        )

                && (

                !StudentFireLaneSensor.isNormalGroundCombat(mob)

                        || mob.getSensing()
                        .hasLineOfSight(target)

        );
    }

    @Override
    public boolean canContinueToUse() {

        if (shouldSuspendAimForMovement()) {

            return false;
        }
        return canUse();
    }

    @Override
    public void stop() {

        fireTarget = null;

        aimTicks = 0;

        activeLook = null;

        if (mob instanceof AbstractStudentEntity se) {

            if (shouldSuspendAimForMovement()

                    || StudentFireLaneSensor
                    .isNormalGroundCombat(mob)) {

                se.clearCombatFireRequests();
            }
        }
    }

    @Override
    public boolean requiresUpdateEveryTick() {

        return domainControlled;
    }

    @Override
    public void tick() {
        if (shouldSuspendAimForMovement()) {

            fireTarget = null;

            aimTicks = 0;

            activeLook = null;

            if (mob instanceof AbstractStudentEntity se) {

                se.clearCombatFireRequests();
            }

            return;
        }

        if (student.isEvading()) {
            fireTarget = null;
            aimTicks = 0;
            activeLook = null;
            return;
        }

        LookRequest incoming = student.consumeLookRequest();
        if (incoming != null) {
            if (activeLook == null || incoming.priority >= activeLook.priority) {
                activeLook = incoming;
            }
        }

        if (fireTarget == null) {
            if (mob instanceof AbstractStudentEntity ase && ase.getForm() == StudentForm.BR) {
                StudentBrAction a = ase.getBrActionServer();
                boolean dodge = (a == StudentBrAction.DODGE_SHOT);

                IStudentEntity.FireChannel desired = IStudentEntity.FireChannel.MAIN;

                if (!dodge && a != null && a.shotKind == IStudentEntity.ShotKind.SUB) {
                    desired = IStudentEntity.FireChannel.SUB_L;
                }

                LivingEntity t = null;

                if (dodge) {
                    if (student.hasQueuedFire(IStudentEntity.FireChannel.MAIN)) {
                        t = student.consumeQueuedFireTarget(IStudentEntity.FireChannel.MAIN);
                    }
                    if (t != null && t.isAlive()) {
                        fireTarget = t;
                        fireChannel = IStudentEntity.FireChannel.MAIN;
                        aimTicks = 0;
                        stopNavigationIfNeeded();
                    }
                } else {
                    if (student.hasQueuedFire(desired)) {
                        t = student.consumeQueuedFireTarget(desired);
                    }

                    if (t != null && t.isAlive()) {
                        fireTarget = t;
                        fireChannel = desired;
                        aimTicks = 0;
                        stopNavigationIfNeeded();
                    }
                }
            } else {
                LivingEntity t = null;

                if (student.hasQueuedFire(IStudentEntity.FireChannel.SUB_L)) {
                    t = student.consumeQueuedFireTarget(IStudentEntity.FireChannel.SUB_L);
                    if (t != null && t.isAlive()) {
                        fireTarget = t;
                        fireChannel = IStudentEntity.FireChannel.SUB_L;
                        aimTicks = AIM_TICKS;
                        stopNavigationIfNeeded();
                    }
                } else if (student.hasQueuedFire(IStudentEntity.FireChannel.SUB_R)) {
                    t = student.consumeQueuedFireTarget(IStudentEntity.FireChannel.SUB_R);
                    if (t != null && t.isAlive()) {
                        fireTarget = t;
                        fireChannel = IStudentEntity.FireChannel.SUB_R;
                        aimTicks = AIM_TICKS;
                        stopNavigationIfNeeded();
                    }
                } else if (student.hasQueuedFire(IStudentEntity.FireChannel.MAIN)) {
                    t = student.consumeQueuedFireTarget(IStudentEntity.FireChannel.MAIN);
                    if (t != null && t.isAlive()) {
                        fireTarget = t;
                        fireChannel = IStudentEntity.FireChannel.MAIN;
                        aimTicks = AIM_TICKS;
                        stopNavigationIfNeeded();
                    }
                }
            }
        }

        /*
         * 通常戦闘では見失った敵への
         * 照準要求を破棄する。
         */
        if (StudentFireLaneSensor.isNormalGroundCombat(mob)) {

            if (fireTarget != null

                    && (

                    !fireTarget.isAlive()

                            || fireTarget != mob.getTarget()

                            || !mob.getSensing()
                            .hasLineOfSight(fireTarget)

            )) {

                fireTarget = null;

                aimTicks = 0;
            }

            if (activeLook != null

                    && activeLook.target != null

                    && (

                    !activeLook.target.isAlive()

                            || !mob.getSensing()
                            .hasLineOfSight(activeLook.target)

            )) {

                activeLook = null;
            }
        }

        AimResult aim = null;

        if (activeLook != null) {
            aim = computeAimFromLook(activeLook);
        }

        if (aim == null && fireTarget != null && fireTarget.isAlive()) {
            aim = aimAt(fireTarget.getX(), fireTarget.getEyeY(), fireTarget.getZ());
        }

        if (aim == null) {
            aim = computeAimMoveDir();
        }

        if (aim != null) {
            mob.getLookControl().setLookAt(aim.x, aim.y, aim.z, 90f, 90f);

            if (mob instanceof AbstractStudentEntity se) {
                se.setAimAngles(aim.yaw, aim.pitch);

                boolean lockBody = se.shouldLockBodyYawToMoveDir();
                if (!lockBody) {
                    float newYaw = approachAngle(mob.getYRot(), aim.yaw, 35f);
                    mob.setYRot(newYaw);
                    mob.yBodyRot = newYaw;
                    mob.yHeadRot = newYaw;
                }
            }


        }

        if (activeLook != null) {
            if (activeLook.holdTicks > 0) activeLook.holdTicks--;
            if (activeLook.holdTicks <= 0) activeLook = null;
        }

        if (fireTarget == null) return;

        aimTicks--;
        if (aimTicks > 0) return;

        StudentForm form = StudentForm.NORMAL;
        if (mob instanceof AbstractStudentEntity ase) {
            form = ase.getForm();
        }

        final IStudentEntity.FireChannel ch = fireChannel;
        final boolean isSubShot = (ch != IStudentEntity.FireChannel.MAIN);

        final WeaponSpec spec = WeaponSpecs.forStudent(student.getStudentId(), form, fireChannel);

        double dist = mob.distanceTo(fireTarget);
        boolean canSee = mob.getSensing().hasLineOfSight(fireTarget);

        boolean skillAim =
                (mob instanceof NozomiEntity n && n.isTrainSkillActive()) ||
                        (mob instanceof HikariEntity h && h.isGunTrainSkillActive());

        double maxRange = spec.range + (skillAim ? 8.0 : 0.0);

        if ((!canSee && !skillAim) || dist > maxRange) {
            fireTarget = null;
            return;
        }

        if (mob instanceof AbstractStudentEntity se) {
            se.faceTargetForShot(fireTarget, 35f, 25f);
        }

        /*
         * 通常戦闘の最終射撃許可。
         */
        if (StudentFireLaneSensor.isNormalGroundCombat(mob)) {

            if (!canFireNormally(fireTarget, spec)) {

                fireTarget = null;

                aimTicks = 0;

                return;
            }
        }

        boolean fired;
        if (spec.fxType == WeaponSpec.FxType.SHOTGUN) {
            fired = shotgunHitscanAction.shoot(student, fireTarget, spec);
        } else {
            fired = switch (spec.type) {
                case PROJECTILE -> projectileAction.shoot(student, fireTarget, spec);
                case HITSCAN -> hitscanAction.shoot(student, fireTarget, spec);
            };
        }

        if (fired) {
            student.requestShot(
                    isSubShot ? IStudentEntity.ShotKind.SUB : IStudentEntity.ShotKind.MAIN,
                    fireTarget
            );
            if (!spec.infiniteAmmo) student.consumeAmmo(1);
        }

        fireTarget = null;
    }

    private void stopNavigationIfNeeded() {

        if (mob instanceof HinaEntity hina
                && hina.isFlying()) {
            return;
        }

        if (mob instanceof AbstractStudentEntity se) {

            /*
             * 通常形態の移動はCombatGoalが管理する。
             */
            if (se.getForm() != StudentForm.BR) {
                return;
            }

            /*
             * BR固有攻撃については従来の処理を維持。
             */
            boolean isSub =
                    fireChannel
                            != IStudentEntity.FireChannel.MAIN;

            if (se.shouldStopNavigationForShot(isSub)) {

                mob.getNavigation().stop();
            }
        }
    }

    private boolean canFireNormally(

            LivingEntity target,

            WeaponSpec spec
    ) {

        if (target == null

                || !target.isAlive()

                || target != mob.getTarget()

                || target.level() != mob.level()) {

            return false;
        }

        /*
         * 射撃要求が出された後に
         * リロードが開始された場合などへの対策。
         */
        if (domainControlled

                && !spec.infiniteAmmo

                && (

                student.isReloading()

                        || student.getAmmoInMag() <= 0

        )) {

            return false;
        }

        if (student.isEvading()

                || shouldSuspendAimForMovement()) {

            return false;
        }

        /*
         * Navigationによる移動が停止していること。
         */
        if (!mob.getNavigation().isDone()) {

            return false;
        }

        /*
         * 慣性による移動も確認。
         */
        Vec3 velocity =
                mob.getDeltaMovement();

        double horizontalSpeedSqr =

                velocity.x * velocity.x

                        + velocity.z * velocity.z;

        if (horizontalSpeedSqr
                > 0.02D * 0.02D) {

            return false;
        }

        /*
         * 敵の視認。
         */
        if (!mob.getSensing()
                .hasLineOfSight(target)) {

            return false;
        }

        /*
         * 身体と敵の方向の誤差を確認。
         */
        Vec3 direction =
                target.position()
                        .subtract(mob.position());

        double horizontalDistanceSqr =

                direction.x * direction.x

                        + direction.z * direction.z;

        if (horizontalDistanceSqr > 1.0E-6D) {

            float targetYaw =
                    (float) (

                            Math.toDegrees(

                                    Math.atan2(
                                            direction.z,
                                            direction.x
                                    )
                            ) - 90.0D
                    );

            float bodyDifference =
                    Math.abs(

                            Mth.wrapDegrees(

                                    targetYaw
                                            - mob.yBodyRot
                            )
                    );

            float headDifference =
                    Math.abs(

                            Mth.wrapDegrees(

                                    targetYaw
                                            - mob.yHeadRot
                            )
                    );

            if (bodyDifference > 5.0F

                    || headDifference > 5.0F) {

                return false;
            }
        }

        /*
         * 銃口からの射線確認。
         */
        if (!StudentFireLaneSensor.hasClearBlockLine(

                mob,

                target,

                spec
        )) {

            return false;
        }

        /*
         * 味方の移動予測範囲も含めて
         * 誤射の危険性を確認する。
         */
        return !StudentFireLaneSensor.isShotBlockedByAlly(

                mob,

                target,

                spec
        );
    }

    private AimResult computeAimMoveDir() {
        Vec3 v = mob.getDeltaMovement();
        Vec3 hv = new Vec3(v.x, 0, v.z);

        if (hv.lengthSqr() > 1.0e-5) {
            Vec3 p = mob.position().add(hv.normalize().scale(2.0));
            return aimAt(p.x, mob.getEyeY(), p.z);
        }

        if (!mob.getNavigation().isDone()) {
            Path path = mob.getNavigation().getPath();
            if (path != null && !path.isDone()) {
                int idx = path.getNextNodeIndex();
                if (idx < path.getNodeCount()) {
                    var nodePos = path.getNodePos(idx);
                    Vec3 p = new Vec3(
                            nodePos.getX() + 0.5,
                            nodePos.getY() + 0.5,
                            nodePos.getZ() + 0.5
                    );
                    return aimAt(p.x, mob.getEyeY(), p.z);
                }
            }
        }

        return null;
    }

    private AimResult computeAimFromLook(LookRequest r) {
        if (r == null) return null;

        return switch (r.type) {
            case NONE -> null;

            case TARGET -> {
                if (r.target == null || !r.target.isAlive()) yield null;
                yield aimAt(r.target.getX(), r.target.getEyeY(), r.target.getZ());
            }

            case MOVE_DIR -> computeAimMoveDir();

            case POS -> {
                if (r.pos == null) yield null;
                yield aimAt(r.pos.x, r.pos.y, r.pos.z);
            }

            default -> null;
        };
    }

    private AimResult aimAt(double x, double y, double z) {
        double dx = x - mob.getX();
        double dz = z - mob.getZ();
        double dy = y - mob.getEyeY();
        double horiz = Math.sqrt(dx * dx + dz * dz);

        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float pitch = (float) (-Math.toDegrees(Math.atan2(dy, horiz)));

        return new AimResult(x, y, z, yaw, pitch);
    }

    private float approachAngle(float cur, float target, float maxStep) {
        float delta = Mth.wrapDegrees(target - cur);
        if (delta > maxStep) delta = maxStep;
        if (delta < -maxStep) delta = -maxStep;
        return cur + delta;
    }

    private boolean shouldSuspendAimForMovement() {


        if (mob instanceof AbstractStudentEntity se
                && se.isSprintEscaping()) {

            return true;
        }

        if (!(mob instanceof AbstractStudentEntity se)) {

            return false;
        }

        /*
         * 固有の移動射撃は維持。
         */
        if (se.getForm() == StudentForm.BR) {

            return false;
        }

        if (mob instanceof HinaEntity hina
                && hina.isFlying()) {

            return false;
        }

        if (mob instanceof HikariEntity hikari
                && hikari.isGunTrainSkillActive()) {

            return false;
        }

        if (mob instanceof NozomiEntity nozomi
                && nozomi.isTrainSkillActive()) {

            return false;
        }



        StudentMovementMode mode =
                se.getCombatMovementMode();

        return mode == StudentMovementMode.RUN

                || mode == StudentMovementMode.SPRINT

                || !mob.getNavigation().isDone();
    }

    private record AimResult(double x, double y, double z, float yaw, float pitch) {}
}