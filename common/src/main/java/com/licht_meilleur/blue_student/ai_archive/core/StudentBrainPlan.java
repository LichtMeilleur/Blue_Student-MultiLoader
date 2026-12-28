package com.licht_meilleur.blue_student.ai_archive.core;

import com.licht_meilleur.blue_student.ai.movement.StudentMovementMode;

public record StudentBrainPlan(

        StudentThoughtDomain domain,

        StudentDecision decision,

        StudentMovementMode movementMode

) {

    public static StudentBrainPlan idle() {

        return new StudentBrainPlan(

                StudentThoughtDomain.NON_COMBAT,

                StudentDecision.idle(),

                StudentMovementMode.IDLE
        );
    }

    public StudentAction action() {

        return decision.action();
    }

    public boolean isMovementAction() {

        return decision.isMovementAction();
    }

    public boolean allowsFire() {

        /*
         * 今回は移動中の射撃は禁止。
         *
         * 停止して反撃する場合は許可。
         */
        return !isMovementAction()

                && decision.allowsFire();
    }

    public boolean wantsSprint() {

        return movementMode
                == StudentMovementMode.SPRINT;
    }

    public String toDebugString() {

        return "Domain=" + domain

                + ", MovementMode=" + movementMode

                + ", " + decision.toDebugString();
    }
}