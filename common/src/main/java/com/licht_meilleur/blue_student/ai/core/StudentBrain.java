package com.licht_meilleur.blue_student.ai.core;

import com.licht_meilleur.blue_student.ai.movement.StudentMovementBrain;
import com.licht_meilleur.blue_student.ai.noncombat.StudentNonCombatBrain;
import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;

import org.jetbrains.annotations.Nullable;

public final class StudentBrain {

    private final AbstractStudentEntity student;

    /*
     * 専門思考。
     */
    private final StudentNonCombatBrain nonCombatBrain;

    /*
     * 共通移動機能。
     */
    private final StudentMovementBrain movementBrain;

    /*
     * 現在実行している行動計画。
     */
    @Nullable
    private StudentBrainPlan currentPlan;

    public StudentBrain(AbstractStudentEntity student) {

        this.student = student;

        this.nonCombatBrain = new StudentNonCombatBrain();

        this.movementBrain = new StudentMovementBrain(student);
    }

    /*
     * ========================================
     * 基本的な行動許可。
     * ========================================
     */
    public boolean canThink() {

        return !student.level().isClientSide()

                && student.isAlive()

                && !student.isRemoved()

                && !student.isLifeLockedForGoal()

                && !student.isPassenger();
    }

    /*
     * 行動する必要があるか。
     */
    public boolean wantsMovement() {

        if (!canThink()) {

            return false;
        }

        /*
         * 特殊移動中は行動目的に到達しても、
         * 着地・退出の完了を優先する。
         */
        if (movementBrain.isSpecialMoving()) {

            return true;
        }

        return selectPlan() != null;
    }

    /*
     * ========================================
     * 思考分野の選択。
     * ========================================
     */
    @Nullable
    private StudentBrainPlan selectPlan() {

        /*
         * 将来ここで、
         *
         * ・生命維持
         * ・逃走
         * ・戦闘
         * ・非戦闘
         * ・休息
         * ・施設利用
         *
         * などを選択する。
         */

        return nonCombatBrain.think(

                student,

                currentPlan
        );
    }

    /*
     * ========================================
     * 総括脳の更新。
     * ========================================
     */
    public void tick() {

        if (!canThink()) {

            stop();

            return;
        }

        /*
         * 特殊移動中は思考による
         * 行動の上書きを行わない。
         */
        if (movementBrain.isSpecialMoving()) {

            movementBrain.tickSpecialMovement();

            return;
        }

        StudentBrainPlan nextPlan = selectPlan();

        if (nextPlan == null) {

            stop();

            return;
        }

        boolean objectiveChanged =

                currentPlan == null

                        || currentPlan.domain() != nextPlan.domain()

                        || currentPlan.objective() != nextPlan.objective();

        /*
         * 固定目的地の変更は即座に反映する。
         *
         * オーナーの移動については、
         * 通常の経路再計算間隔で反映する。
         */
        boolean fixedDestinationChanged =

                currentPlan != null

                        && nextPlan.objective()

                        != StudentBrainPlan.Objective.FOLLOW_OWNER

                        && !currentPlan.destination()

                        .equals(nextPlan.destination());

        boolean changed =

                objectiveChanged || fixedDestinationChanged;

        if (changed) {

            System.out.println(

                    "[STUDENT-BRAIN] "

                            + student.getName().getString()

                            + " Domain=" + nextPlan.domain()

                            + " Objective=" + nextPlan.objective()

                            + " Destination=" + nextPlan.destination()

                            + " Reason=" + nextPlan.reason()
            );
        }

        currentPlan = nextPlan;

        /*
         * 思考結果に従って行動する。
         */
        movementBrain.tick(

                currentPlan.destination(),

                currentPlan.speed(),

                changed
        );
    }

    public void stop() {

        movementBrain.stop();

        currentPlan = null;
    }

    @Nullable
    public StudentBrainPlan getCurrentPlan() {

        return currentPlan;
    }

    public boolean isMoving() {

        return movementBrain.isMoving();
    }
}