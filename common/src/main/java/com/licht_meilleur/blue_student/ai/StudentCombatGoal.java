package com.licht_meilleur.blue_student.ai;

import com.licht_meilleur.blue_student.ai.action.StudentEscapeExecutor;
import com.licht_meilleur.blue_student.ai.action.StudentMovementExecutor;
import com.licht_meilleur.blue_student.ai.action.StudentWeaponExecutor;
import com.licht_meilleur.blue_student.ai.brain.*;
import com.licht_meilleur.blue_student.ai.debug.StudentAiDebug;
import com.licht_meilleur.blue_student.ai.movement.StudentEscapeController;
import com.licht_meilleur.blue_student.ai.movement.StudentSprintController;
import com.licht_meilleur.blue_student.ai.perception.StudentThreatSensor;
import com.licht_meilleur.blue_student.ai.tactical.*;
import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;
import com.licht_meilleur.blue_student.entity.HinaEntity;
import com.licht_meilleur.blue_student.entity.HoshinoEntity;
import com.licht_meilleur.blue_student.student.IStudentEntity;
import com.licht_meilleur.blue_student.student.StudentForm;
import com.licht_meilleur.blue_student.weapon.WeaponSpec;
import com.licht_meilleur.blue_student.weapon.WeaponSpecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

public class StudentCombatGoal extends Goal {



    private final PathfinderMob mob;

    private final IStudentEntity student;

    /*
     * 生徒ごとに独立した思考機構。
     */
    private final StudentBrain brain;

    /*
     * 共通の武器実行処理。
     */
    private final StudentWeaponExecutor weaponExecutor;

    private final StudentMovementExecutor movementExecutor;

    private final StudentEscapeExecutor escapeExecutor;


    private final boolean useDomainBrain;

    private final StudentThreatSensor threatSensor =
            new StudentThreatSensor();

    private StudentBrainPlan activePlan =
            StudentBrainPlan.idle();





    @Nullable
    private LivingEntity target;


    private long nextFireTime = 0L;




    /*
     * 前回のtickで戦闘移動中だったか。
     */
    private boolean wasMovingForCombat = false;

    /*
     * 射撃を許可する向きの誤差。
     */
    private static final double FIRE_YAW_TOLERANCE = 15.0D;
    /*
     * 生徒ごとの射撃ポイント管理。
     */
    private final StudentCombatPointManager combatPoints =
            new StudentCombatPointManager();

    public StudentCombatGoal(

            PathfinderMob mob,

            IStudentEntity student
    ) {

        this(mob, student, false);
    }

    protected StudentCombatGoal(
            PathfinderMob mob,
            IStudentEntity student,
            boolean useDomainBrain
    ) {

        this.mob = mob;

        this.student = student;

        this.useDomainBrain = useDomainBrain;

        this.brain =

                useDomainBrain

                        && mob instanceof AbstractStudentEntity se

                        ? se.getStudentBrain()

                        : new StudentBrain();

        /*
         * 武器処理。
         */
        this.weaponExecutor =
                new StudentWeaponExecutor(
                        mob,
                        student
                );

        /*
         * 通常戦闘の移動処理。
         */
        this.movementExecutor =
                new StudentMovementExecutor(
                        mob,
                        student,
                        brain,
                        combatPoints,
                        this::debugDecision,
                        this::debugCombatPoint
                );

        /*
         * 逃走移動処理。
         */
        this.escapeExecutor =
                new StudentEscapeExecutor(
                        mob,
                        student,
                        brain,
                        movementExecutor
                );

        this.combatPoints.setStableFiringPoints(
                useDomainBrain
        );

        this.setFlags(
                EnumSet.of(Flag.MOVE)
        );
    }

    private boolean canRunCombat() {

        if (!(mob.level() instanceof ServerLevel)) {
            return false;
        }

        if (!mob.isAlive()) {
            return false;
        }

        if (student instanceof AbstractStudentEntity se) {

            if (se.isLifeLockedForGoal()

                    || se.getForm() == StudentForm.BR

                    || (!useDomainBrain && se.isSprintEscaping())) {

                return false;
            }
        }

        if (useDomainBrain && mob.isInWater()) {

            return false;
        }

        /*
         * ヒナの飛行中は専用戦闘AIに任せる。
         */
        if (mob instanceof HinaEntity hina
                && hina.isFlying()) {

            return false;
        }

        if (mob.isPassenger()) {
            return false;
        }

        return StudentCombatArea.canCombat(
                mob,
                student
        );
    }

    @Override
    public boolean canUse() {

        if (!canRunCombat()) {

            if (useDomainBrain && mob.tickCount % 20 == 0) {

                StudentAiDebug.log(
                        StudentAiDebug.BRAIN_START,

                        "[BRAIN-START] "

                                + student.getStudentId()

                                + " CombatUnavailable"

                                + " AreaAllowed="

                                + StudentCombatArea.canCombat(
                                mob,
                                student
                        )
                );
            }

            return false;
        }

        if (mob instanceof AbstractStudentEntity se) {

            target = se.getCombatTargetLock().resolveVisible(
                    mob,
                    this::isValidTarget,
                    this::findTarget
            );

        } else {

            target = mob.getTarget();

            if (!isValidTarget(target)) {

                target = findTarget();
            }
        }

        if (!isValidTarget(target)) {

            target = null;

            mob.setTarget(null);

            if (mob instanceof AbstractStudentEntity se) {

                se.clearCombatFireRequests();
            }

            return false;
        }

        return true;
    }

    @Override
    public boolean canContinueToUse() {

        return canRunCombat()

                && isValidTarget(target);
    }

    private boolean isValidTarget(
            @Nullable LivingEntity entity
    ) {

        if (entity == null

                || !entity.isAlive()

                || entity.isRemoved()

                || entity.level() != mob.level()

                || !(entity instanceof Monster)

                || mob.isAlliedTo(entity)) {

            return false;
        }

        if (!StudentCombatArea.isTargetInsideArea(
                student,
                entity
        )) {

            return false;
        }

        WeaponSpec spec =
                WeaponSpecs.forStudent(
                        student.getStudentId()
                );

        double keep =
                spec.range + 8.0D;

        if (mob.distanceToSqr(entity)
                > keep * keep) {

            return false;
        }

        /*
         * 視認できない敵は
         * 通常戦闘の対象にしない。
         */
        return mob.getSensing()
                .hasLineOfSight(entity);
    }

    @Override
    public void start() {

        mob.setTarget(target);

        movementExecutor.clearAppliedAction();

        brain.suspend();

        combatPoints.interruptMovement();

        movementExecutor.setNextMovementSearchTime(0L);

        if (useDomainBrain) {

            resetEscapeExecution();

            activePlan = StudentBrainPlan.idle();

            threatSensor.reset();
        }
    }

    @Override
    public void stop() {

        mob.getNavigation().stop();

        /*
         * 敵が無効になった場合のみ
         * ターゲットを解除する。
         *
         * 緊急回避などで一時中断した場合は
         * 戦闘対象を維持する。
         */
        if (mob.getTarget() == target
                && (
                !canRunCombat()
                        || !isValidTarget(target)
        )) {

            mob.setTarget(null);

            if (mob instanceof AbstractStudentEntity se) {

                se.clearCombatFireRequests();
            }
        }

        target = null;

        movementExecutor.clearAppliedAction();

        /*
         * 中断を経路探索失敗として扱わない。
         */
        brain.suspend();

        combatPoints.interruptMovement();

        setMovementMode(
                StudentMovementMode.IDLE
        );

        wasMovingForCombat = false;

        if (useDomainBrain) {

            resetEscapeExecution();

            activePlan = StudentBrainPlan.idle();

            threatSensor.reset();

            if (mob instanceof AbstractStudentEntity se) {

                se.setSprintEscaping(false);

                se.clearCombatFireRequests();
            }
        }
    }

    @Override
    public boolean requiresUpdateEveryTick() {

        return true;
    }

    @Override
    public void tick() {

        if (!canRunCombat()) {

            return;
        }

        /*
         * 1. ロックオン対象の確認。
         */
        LivingEntity previousTarget = target;

        if (mob instanceof AbstractStudentEntity se) {

            target = se.getCombatTargetLock().resolveVisible(
                    mob,
                    this::isValidTarget,
                    this::findTarget
            );
        }

        if (!isValidTarget(target)) {

            target = null;

            mob.setTarget(null);

            mob.getNavigation().stop();

            brain.suspend();

            brain.getMemory().clearMovement();

            combatPoints.interruptMovement();

            movementExecutor.clearAppliedAction();

            if (mob instanceof AbstractStudentEntity se) {

                se.clearCombatFireRequests();
            }

            setMovementMode(
                    StudentMovementMode.IDLE
            );

            return;
        }

        /*
         * 他のAIが攻撃対象を変更しても、
         * ロックオン対象を優先する。
         */
        if (mob.getTarget() != target) {

            mob.setTarget(target);
        }

        /*
         * ロックオン対象が変更された場合、
         * 以前の敵に対する移動経路を破棄。
         */
        if (previousTarget != target) {

            mob.getNavigation().stop();

            brain.suspend();

            combatPoints.resetCurrentPoint();

            movementExecutor.clearAppliedAction();

            movementExecutor.setNextMovementSearchTime(0L);

            /*
             * 新Brain方式の初期化。
             *
             * ターゲット変更時のみ実行する。
             */
            if (useDomainBrain) {

                resetEscapeExecution();

                activePlan = StudentBrainPlan.idle();

                if (mob instanceof AbstractStudentEntity se) {

                    se.setSprintEscaping(false);

                    se.clearCombatFireRequests();
                }

                weaponExecutor.beginAimSettle(

                        mob.level().getGameTime()
                );
            }
        }

        /*
         * 2. 武器・状況認識。
         */
        WeaponSpec spec =
                WeaponSpecs.forStudent(
                        student.getStudentId()
                );

        StudentPerception perception =
                StudentPerception.capture(

                        mob,

                        student,

                        target,

                        spec
                );

        if (useDomainBrain) {

            tickDomainCombat(perception, spec);

            return;
        }

        boolean moving =
                brain.getMemory()
                        .getMovementDestination() != null;

        /*
         * 3. 現在の射撃地点を評価。
         */
        combatPoints.update(

                mob,

                perception,

                moving
        );

        /*
         * 4. 思考。
         */
        StudentDecision decision =
                brain.thinkPointCombat(

                        perception,

                        combatPoints,

                        spec
                );

        /*
         * 5. 移動処理。
         */
        updateMovement(

                perception,

                decision,

                spec
        );

        boolean movingNow =
                isMovingToCombatPoint();

        long now = perception.gameTime();

        /*
         * 6. 方向・移動モード。
         */
        if (movingNow) {

            /*
             * 移動中は盾を解除する。
             */
            if (mob instanceof HoshinoEntity hoshino) {

                hoshino.releaseGuardForMovement();
            }

            /*
             * 逃走時のみスプリントを要求する。
             */
            boolean sprintRequested =
                    decision.action()
                            == StudentAction.RETREAT_AND_FIRE;

            /*
             * スタミナが残っている場合のみ
             * スプリントを許可する。
             */
            boolean sprint =
                    canSprintForMovement(sprintRequested);

            setMovementMode(
                    sprint
                            ? StudentMovementMode.SPRINT
                            : StudentMovementMode.RUN
            );

            /*
             * 移動途中でも速度を更新する。
             *
             * スタミナが切れた場合はRUNへ移行。
             */
            mob.getNavigation().setSpeedModifier(
                    sprint
                            ? StudentSprintController.SPRINT_SPEED
                            : StudentSprintController.RUN_SPEED
            );

            StudentFacingController.faceMovement(mob);

        } else {

            if (mob instanceof HoshinoEntity hoshino
                    && hoshino.isGuarding()) {

                setMovementMode(
                        StudentMovementMode.GUARD
                );

            } else {

                setMovementMode(
                        StudentMovementMode.IDLE
                );
            }

            StudentFacingController.faceTarget(
                    mob,
                    target
            );
        }

        /*
         * 7. 移動から停止への切り替え。
         */
        if (wasMovingForCombat && !movingNow) {

            weaponExecutor.beginAimSettle(now);
        }

        wasMovingForCombat = movingNow;

        /*
         * 8. 射撃・リロード。
         */
        tickWeapon(
                perception,
                spec
        );
    }


    private void tickDomainCombat(

            StudentPerception perception,

            WeaponSpec spec
    ) {

        if (!(mob instanceof AbstractStudentEntity se)) {

            return;
        }

        long now = perception.gameTime();

        /*
         * 攻撃対象とは別に、
         * 自分を狙っている敵を認識する。
         */
        StudentThreatSensor.ThreatRead threats =

                threatSensor.read(

                        mob,

                        student
                );

        boolean guarding =

                mob instanceof HoshinoEntity hoshino

                        && hoshino.isGuarding();

        /*
         * 現在の射撃地点を更新する。
         */
        combatPoints.update(

                mob,

                perception,

                isMovingToCombatPoint()
        );

        /*
         * Brainへ現在の状況を渡す。
         */
        StudentBrainContext context =
                new StudentBrainContext(
                        perception,
                        combatPoints,
                        spec,
                        threats.targetedByEnemy(),
                        threats.nearestThreatDistance(),
                        threats.meleeThreat(),
                        se.canCombatSprint(),

                        escapeExecutor.consumeRouteFailure(),

                        guarding,
                        true
                );


        StudentBrainPlan previous = activePlan;

        StudentBrainPlan next =
                brain.thinkDomain(context);

        boolean domainChanged =

                previous.domain() != next.domain();

        boolean actionChanged =

                previous.action() != next.action();

        /*
         * 思考分野または行動が変わった場合。
         *
         * 速度がSPRINTからRUNへ変化しただけなら
         * 経路は維持する。
         */
        if (domainChanged || actionChanged) {

            mob.getNavigation().stop();

            brain.getMemory().clearMovement();

            combatPoints.interruptMovement();

            se.clearCombatFireRequests();

            movementExecutor.clearAppliedAction();

            movementExecutor.setNextMovementSearchTime(0L);

            resetEscapeExecution();

            weaponExecutor.beginAimSettle(now);

            StudentAiDebug.log(
                    StudentAiDebug.BRAIN,
                    "[BRAIN-ACTION] "
                            + student.getStudentId()
                            + " "
                            + next.toDebugString()
            );
        }

        activePlan = next;


        if (mob.tickCount % 20 == 0) {

            StudentAiDebug.log(
                    StudentAiDebug.BRAIN_STATUS,

                    "[BRAIN-STATUS] "

                            + student.getStudentId()

                            + " Domain=" + next.domain()

                            + " Action=" + next.action()

                            + " Target=" + target

                            + " Visible=" + perception.targetVisible()

                            + " Distance=" + perception.distance()

                            + " CanAttack=" + perception.canAttack()

                            + " AllowsFire=" + next.allowsFire()

                            + " NavigationDone="
                            + mob.getNavigation().isDone()

                            + " Ammo=" + student.getAmmoInMag()

                            + " Reloading=" + student.isReloading()

                            + " Escaping=" + se.isSprintEscaping()
            );
        }

        boolean retreating =

                next.domain() == StudentThoughtDomain.ESCAPE

                        && next.isMovementAction();

        /*
         * sprintEscapingは思考分野ではなく、
         * 実際に逃走移動している間だけtrue。
         *
         * 停止して反撃する時にはfalseに戻す。
         */
        se.setSprintEscaping(retreating);

        if (retreating) {

            tickDomainEscape(

                    perception,

                    spec,

                    threats,

                    next
            );

        } else {

            /*
             * 従来の戦闘移動を利用する。
             */
            updateMovement(

                    perception,

                    next.decision(),

                    spec
            );
        }

        boolean movingNow =

                isMovingToCombatPoint();

        /*
         * 実際の移動状態を反映する。
         */
        if (movingNow) {

            boolean sprint =

                    retreating

                            && next.wantsSprint()

                            && se.canCombatSprint();

            setMovementMode(

                    sprint

                            ? StudentMovementMode.SPRINT

                            : StudentMovementMode.RUN
            );

            mob.getNavigation().setSpeedModifier(

                    sprint

                            ? StudentSprintController.SPRINT_SPEED

                            : StudentSprintController.RUN_SPEED
            );

            se.clearCombatFireRequests();

            StudentFacingController.faceMovement(mob);

        } else {

            setMovementMode(

                    guarding

                            ? StudentMovementMode.GUARD

                            : StudentMovementMode.IDLE
            );

            if (!next.isMovementAction()) {

                StudentFacingController.faceTarget(

                        mob,

                        target
                );
            }
        }

        /*
         * 停止直後は照準を安定させる。
         */
        if (wasMovingForCombat && !movingNow) {

            weaponExecutor.beginAimSettle(now);
        }

        wasMovingForCombat = movingNow;

        /*
         * 射撃・装填処理は毎tick実行する。
         *
         * Brainの思考間隔とは独立。
         */
        tickWeapon(perception, spec);
    }

    private void setMovementMode(
            StudentMovementMode mode
    ) {

        movementExecutor.setMovementMode(mode);
    }

    /*
     * スプリントの実行可否。
     */
    private boolean canSprintForMovement(
            boolean sprintRequested
    ) {

        /*
         * 継続スプリントは
         * StudentSprintEscapeGoalへ移管。
         *
         * 通常戦闘中の退避はRUNで行う。
         */
        return false;
    }

    private boolean isMovingToCombatPoint() {

        return movementExecutor.isMoving();
    }

    private void updateMovement(
            StudentPerception perception,
            StudentDecision decision,
            WeaponSpec spec
    ) {

        boolean started =
                movementExecutor.tick(
                        perception,
                        decision,
                        spec,
                        target
                );

        if (started) {

            wasMovingForCombat = true;
        }
    }





    private void tickWeapon(

            StudentPerception perception,

            WeaponSpec spec
    ) {

        /*
         * 新Brain方式の場合は
         * 現在の行動計画に従う。
         *
         * 旧方式では従来通りの判定を使用。
         */
        boolean allowsFire =

                !useDomainBrain

                        || activePlan.allowsFire();

        /*
         * 武器関連の処理をExecutorへ委譲。
         */
        boolean requested =

                weaponExecutor.tick(

                        perception,

                        spec,

                        target,

                        allowsFire,

                        isMovingToCombatPoint()
                );

        /*
         * 射撃要求が生成された場合のみ、
         * 戦闘記憶と射撃地点を更新する。
         */
        if (requested) {

            brain.getMemory()

                    .recordFireRequest(

                            perception.gameTime()
                    );

            combatPoints.recordAttackRequest();
        }
    }

    private void tickDomainEscape(
            StudentPerception perception,
            WeaponSpec spec,
            StudentThreatSensor.ThreatRead threatRead,
            StudentBrainPlan plan
    ) {

        boolean started =
                escapeExecutor.tick(
                        perception,
                        threatRead,
                        plan
                );

        if (started) {

            wasMovingForCombat = true;
        }
    }


    private void resetEscapeExecution() {

        escapeExecutor.resetExecutionState();
    }

    @Nullable
    private LivingEntity findTarget() {

        WeaponSpec spec =
                WeaponSpecs.forStudent(
                        student.getStudentId()
                );

        AABB box =
                mob.getBoundingBox()
                        .inflate(
                                spec.range + 8.0D
                        );

        return mob.level()
                .getEntitiesOfClass(
                        LivingEntity.class,
                        box,
                        this::isValidTarget
                )
                .stream()
                .min(
                        Comparator.comparingDouble(
                                mob::distanceToSqr
                        )
                )
                .orElse(null);
    }

    public StudentBrain getBrain() {

        return brain;
    }

    private void debugDecision(StudentDecision decision) {

        StudentAiDebug.log(
                StudentAiDebug.COMBAT,

                "[StudentBrain] "
                        + student.getStudentId()
                        + " "
                        + decision.toDebugString()
                        + ", MoveFailures="
                        + brain.getMemory()
                        .getConsecutiveMoveFailures()
        );
    }

    private void debugCombatPoint(String event) {

        if (!StudentAiDebug.ENABLED
                || !StudentAiDebug.COMBAT) {

            return;
        }

        StudentCombatPoint point =
                combatPoints.getCurrentPoint();

        if (point == null) {

            return;
        }

        long now =
                mob.level().getGameTime();

        StudentAiDebug.log(
                StudentAiDebug.COMBAT,

                "[StudentCombatPoint] "

                        + student.getStudentId()

                        + " Event=" + event

                        + " Position="
                        + point.getPosition()

                        + " Destination="
                        + brain.getMemory()
                        .getMovementDestination()

                        + " StayTicks="
                        + point.getStayTicks(now)

                        + " Attacks="
                        + point.getAttackCount()

                        + " Damage="
                        + point.getDamageReceived()

                        + " Cover="
                        + point.hasCover()
        );
    }
}