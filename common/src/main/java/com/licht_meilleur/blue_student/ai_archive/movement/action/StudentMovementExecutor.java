package com.licht_meilleur.blue_student.ai_archive.movement.action;

import com.licht_meilleur.blue_student.ai_archive.core.StudentAction;
import com.licht_meilleur.blue_student.ai_archive.core.StudentBrain;
import com.licht_meilleur.blue_student.ai_archive.core.StudentDecision;
import com.licht_meilleur.blue_student.ai_archive.core.StudentMemory;
import com.licht_meilleur.blue_student.ai.movement.StudentMovementMode;
import com.licht_meilleur.blue_student.ai_archive.core.StudentPerception;
import com.licht_meilleur.blue_student.ai.movement.StudentSprintController;
import com.licht_meilleur.blue_student.ai_archive.combat.tactical.StudentCombatIntent;
import com.licht_meilleur.blue_student.ai_archive.combat.tactical.StudentCombatMovement;
import com.licht_meilleur.blue_student.ai_archive.combat.tactical.StudentCombatPointManager;

import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;
import com.licht_meilleur.blue_student.entity.HoshinoEntity;
import com.licht_meilleur.blue_student.student.IStudentEntity;
import com.licht_meilleur.blue_student.weapon.WeaponSpec;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;

import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

public final class StudentMovementExecutor {

    /*
     * 経路探索間隔。
     */
    private static final int SEARCH_INTERVAL = 12;

    /*
     * 到着後の再探索待機時間。
     */
    private static final int ARRIVAL_WAIT_TICKS = 5;

    /*
     * 移動失敗後の再探索待機時間。
     */
    private static final int FAILURE_WAIT_TICKS = 40;

    private final PathfinderMob mob;

    private final IStudentEntity student;

    private final StudentBrain brain;

    private final StudentCombatPointManager combatPoints;

    /*
     * デバッグログの通知先。
     */
    private final Consumer<StudentDecision> decisionLogger;

    private final Consumer<String> pointLogger;

    /*
     * 現在実行している移動行動。
     */
    @Nullable
    private StudentAction appliedAction;

    /*
     * 次回経路探索可能時刻。
     */
    private long nextMovementSearchTime;




    public StudentMovementExecutor(
            PathfinderMob mob,
            IStudentEntity student,
            StudentBrain brain,
            StudentCombatPointManager combatPoints,
            Consumer<StudentDecision> decisionLogger,
            Consumer<String> pointLogger
    ) {

        this.mob = mob;
        this.student = student;
        this.brain = brain;
        this.combatPoints = combatPoints;

        this.decisionLogger = decisionLogger;
        this.pointLogger = pointLogger;
    }

    /*
     * 通常戦闘の移動処理。
     *
     * true:
     * 新しい移動経路で移動を開始した。
     *
     * false:
     * 移動継続・停止・到着・失敗。
     */
    public boolean tick(
            StudentPerception perception,
            StudentDecision decision,
            WeaponSpec spec,
            @Nullable LivingEntity target
    ) {

        StudentMemory memory = brain.getMemory();

        long now = perception.gameTime();

        StudentAction nextAction = decision.action();

        /*
         * 行動変更時のみ既存経路を破棄する。
         *
         * 毎tick経路を初期化しない。
         */
        if (appliedAction != nextAction) {

            mob.getNavigation().stop();

            memory.clearMovement();

            appliedAction = nextAction;

            decisionLogger.accept(decision);
        }

        /*
         * 移動を必要としない行動。
         */
        if (!decision.isMovementAction()) {

            return false;
        }

        /*
         * 既存経路で移動中。
         */
        if (memory.getMovementDestination() != null) {

            tickActiveMovement(
                    perception,
                    memory,
                    now
            );

            return false;
        }

        /*
         * 経路探索の連続実行を防止。
         */
        if (now < nextMovementSearchTime) {

            return false;
        }

        nextMovementSearchTime =
                now + SEARCH_INTERVAL;

        StudentCombatIntent moveIntent =
                toMovementIntent(nextAction);

        if (moveIntent == null) {

            return false;
        }

        /*
         * 有効な戦闘地点を探索する。
         */
        StudentCombatMovement.MoveCandidate move =
                StudentCombatMovement.findCombatPosition(
                        mob,
                        student,
                        target,
                        moveIntent,
                        spec.range,
                        memory,
                        combatPoints
                );

        if (move == null) {

            handleMovementFailure(perception);

            return false;
        }

        /*
         * 通常戦闘中の移動はRUN。
         *
         * 継続スプリントについては
         * 逃走思考側で管理する。
         */
        double speed =
                StudentSprintController.RUN_SPEED;

        /*
         * 移動前に盾を解除する。
         */
        releaseGuardForMovement();

        setMovementMode(StudentMovementMode.RUN);

        /*
         * 移動開始を記憶する。
         */
        memory.beginMovement(
                move.position(),
                mob.position(),
                now
        );

        /*
         * 経路に沿って移動を開始する。
         */
        boolean started =
                mob.getNavigation().moveTo(
                        move.path(),
                        speed
                );

        if (!started) {

            handleMovementFailure(perception);

            return false;
        }

        combatPoints.requestRelocation();

        pointLogger.accept("moving");

        return true;
    }

    /*
     * 現在実行中の移動を監視する。
     */
    private void tickActiveMovement(
            StudentPerception perception,
            StudentMemory memory,
            long now
    ) {

        memory.updateMovementProgress(
                mob.position(),
                now
        );

        /*
         * 目的地への到着。
         */
        if (memory.hasReachedDestination(
                mob.position()
        )) {

            mob.getNavigation().stop();

            brain.onMovementCompleted(now);

            /*
             * 新しい射撃地点として記録。
             */
            combatPoints.arrive(
                    mob,
                    perception
            );

            nextMovementSearchTime =
                    now + ARRIVAL_WAIT_TICKS;

            pointLogger.accept("arrived");

            return;
        }

        /*
         * 経路終了・スタック・タイムアウト。
         */
        if (mob.getNavigation().isDone()

                || memory.isMovementStalled(now)

                || memory.isMovementTimedOut(now)) {

            handleMovementFailure(perception);
        }
    }

    /*
     * 移動に失敗した場合の処理。
     */
    private void handleMovementFailure(
            StudentPerception perception
    ) {

        mob.getNavigation().stop();

        /*
         * Brainへ移動失敗を通知する。
         */
        StudentDecision fallback =
                brain.onMovementFailed(perception);

        /*
         * 射撃地点の管理にも通知する。
         */
        combatPoints.onMovementFailed(
                perception.gameTime()
        );

        appliedAction = fallback.action();

        nextMovementSearchTime =
                perception.gameTime()
                        + FAILURE_WAIT_TICKS;

        decisionLogger.accept(fallback);

        pointLogger.accept("movement_failed");
    }

    /*
     * Brainの行動を移動目的に変換する。
     */
    @Nullable
    private StudentCombatIntent toMovementIntent(
            StudentAction action
    ) {

        return switch (action) {

            case APPROACH ->
                    StudentCombatIntent.APPROACH;

            case STRAFE_AND_FIRE ->
                    StudentCombatIntent.STRAFE;

            case RETREAT_AND_FIRE ->
                    StudentCombatIntent.RETREAT;

            case REPOSITION_AND_FIRE ->
                    StudentCombatIntent.REPOSITION;

            default -> null;
        };
    }

    /*
     * 現在移動中であるか確認する。
     */
    public boolean isMoving() {

        return brain.getMemory()
                .getMovementDestination() != null

                || !mob.getNavigation().isDone();
    }

    /*
     * 移動モードの設定。
     */
    public void setMovementMode(
            StudentMovementMode mode
    ) {

        if (mob instanceof AbstractStudentEntity se) {

            se.setCombatMovementMode(mode);
        }
    }

    /*
     * ホシノの盾を解除する。
     */
    public void releaseGuardForMovement() {

        if (mob instanceof HoshinoEntity hoshino) {

            hoshino.releaseGuardForMovement();
        }
    }

    /*
     * 行動の記録のみ初期化。
     *
     * 経路やBrainの記憶には干渉しない。
     */
    public void clearAppliedAction() {

        appliedAction = null;
    }

    /*
     * 行動記録と探索待機時間の初期化。
     */
    public void resetExecutionState() {

        appliedAction = null;

        nextMovementSearchTime = 0L;
    }

    /*
     * 次回経路探索可能時刻。
     *
     * EscapeExecutorが独立するまでは
     * CombatGoalの逃走処理とも共有する。
     */
    public long getNextMovementSearchTime() {

        return nextMovementSearchTime;
    }

    public void setNextMovementSearchTime(long time) {

        nextMovementSearchTime = time;
    }

    @Nullable
    public StudentAction getAppliedAction() {

        return appliedAction;
    }
}