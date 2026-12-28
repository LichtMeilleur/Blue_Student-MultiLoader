package com.licht_meilleur.blue_student.ai_archive.noncombat;

import com.licht_meilleur.blue_student.ai_archive.combat.tactical.StudentTactic;
import com.licht_meilleur.blue_student.ai.movement.StudentMovementMode;
import com.licht_meilleur.blue_student.ai_archive.core.*;
import com.licht_meilleur.blue_student.student.StudentAiMode;

public final class StudentNonCombatBrain
        implements StudentThoughtModule {

    @Override
    public StudentThoughtDomain getDomain() {

        return StudentThoughtDomain.NON_COMBAT;
    }

    @Override
    public boolean canThink(

            StudentBrainContext context,

            StudentBrainPlan current
    ) {

        return true;
    }

    @Override
    public StudentBrainPlan think(

            StudentBrainContext context,

            StudentMemory memory,

            StudentBrainPlan current
    ) {

        StudentAiMode mode =
                context.perception().mode();

        StudentObjective objective;

        if (mode == StudentAiMode.FOLLOW) {

            objective =
                    StudentObjective.FOLLOW_OWNER;

        } else if (mode == StudentAiMode.SECURITY) {

            objective =
                    StudentObjective.GUARD_POSITION;

        } else {

            objective =
                    StudentObjective.REST;
        }

        StudentDecision decision =
                new StudentDecision(

                        objective,

                        StudentTactic.NONE,

                        StudentAction.WAIT,

                        50.0D,

                        10,

                        "non_combat_activity"
                );

        return new StudentBrainPlan(

                getDomain(),

                decision,

                StudentMovementMode.IDLE
        );
    }
}