package com.licht_meilleur.blue_student.ai.brain.thought;

import com.licht_meilleur.blue_student.ai.brain.*;
import com.licht_meilleur.blue_student.ai.strategy.NormalCombatStrategy;
import com.licht_meilleur.blue_student.ai.strategy.StudentCombatStrategy;

import java.util.Comparator;
import java.util.Objects;

public final class StudentCombatBrain
        implements StudentThoughtModule {

    private StudentCombatStrategy strategy =
            new NormalCombatStrategy();

    @Override
    public StudentThoughtDomain getDomain() {

        return StudentThoughtDomain.COMBAT;
    }

    @Override
    public boolean canThink(

            StudentBrainContext context,

            StudentBrainPlan current
    ) {

        return context.combatAllowed()

                && context.hasTarget();
    }

    @Override
    public StudentBrainPlan think(

            StudentBrainContext context,

            StudentMemory memory,

            StudentBrainPlan current
    ) {

        StudentPerception p =
                context.perception();

        StudentDecision previous =

                current.domain() == getDomain()

                        ? current.decision()

                        : StudentDecision.idle();

        StudentDecision decision;

        /*
         * 既存のポイント更新式戦闘を利用。
         */
        if (strategy instanceof NormalCombatStrategy normal) {

            decision = normal.evaluatePointCombat(

                    p,

                    memory,

                    context.combatPoints(),

                    previous,

                    context.weapon()
            );

        } else {

            /*
             * 将来的な専用Strategyにも対応。
             */
            decision = strategy.evaluate(

                            p,

                            memory
                    )
                    .stream()
                    .max(

                            Comparator.comparingDouble(
                                    StudentDecision::score
                            )
                    )
                    .orElse(
                            StudentDecision.idle()
                    );
        }

        StudentMovementMode movementMode =

                decision.isMovementAction()

                        ? StudentMovementMode.RUN

                        : StudentMovementMode.IDLE;

        return new StudentBrainPlan(

                getDomain(),

                decision,

                movementMode
        );
    }

    public void setStrategy(
            StudentCombatStrategy strategy
    ) {

        this.strategy =
                Objects.requireNonNull(strategy);
    }
}