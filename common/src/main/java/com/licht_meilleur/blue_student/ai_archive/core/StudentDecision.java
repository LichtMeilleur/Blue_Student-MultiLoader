package com.licht_meilleur.blue_student.ai_archive.core;

import com.licht_meilleur.blue_student.ai_archive.combat.tactical.StudentTactic;

public record StudentDecision(

        StudentObjective objective,

        StudentTactic tactic,

        StudentAction action,

        double score,

        int durationTicks,

        String reason

) {

    public static StudentDecision idle() {

        return new StudentDecision(
                StudentObjective.REST,
                StudentTactic.NONE,
                StudentAction.WAIT,
                0.0D,
                10,
                "idle"
        );
    }

    public boolean isMovementAction() {

        return switch (action) {

            case MOVE_TO_POSITION,
                 APPROACH,
                 STRAFE_AND_FIRE,
                 RETREAT_AND_FIRE,
                 REPOSITION_AND_FIRE,
                 MOVE_TO_COVER,
                 PEEK_AND_FIRE,
                 EVADE -> true;

            default -> false;
        };
    }

    public boolean allowsFire() {

        return switch (action) {

            case APPROACH,
                 HOLD_AND_FIRE,
                 STRAFE_AND_FIRE,
                 RETREAT_AND_FIRE,
                 REPOSITION_AND_FIRE,
                 PEEK_AND_FIRE,
                 LAST_STAND -> true;

            default -> false;
        };
    }

    public String toDebugString() {

        return "Objective=" + objective
                + ", Tactic=" + tactic
                + ", Action=" + action
                + ", Score=" + score
                + ", Duration=" + durationTicks
                + ", Reason=" + reason;
    }
}