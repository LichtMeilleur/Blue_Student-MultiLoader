package com.licht_meilleur.blue_student.ai_archive.movement.strategy;

import com.licht_meilleur.blue_student.ai_archive.movement.StudentMovementPurpose;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public final class StudentMovementStrategyRegistry {

    private final List<StudentMovementStrategy> strategies =
            new ArrayList<>();

    public StudentMovementStrategyRegistry() {

        register(new SecurityMovementStrategy());

        register(new FollowMovementStrategy());

        register(new CombatMovementStrategy());

        register(new EscapeMovementStrategy());
    }

    public void register(StudentMovementStrategy strategy) {

        strategies.add(strategy);
    }

    @Nullable
    public StudentMovementStrategy findStrategy(
            StudentMovementPurpose purpose
    ) {

        for (StudentMovementStrategy strategy : strategies) {

            if (strategy.supports(purpose)) {

                return strategy;
            }
        }

        return null;
    }

    public List<StudentMovementCandidate> findCandidates(
            StudentMovementContext context
    ) {

        /*
         * 上位思考から明確な座標指定がある場合は、
         * その指定を優先する。
         *
         * 既存の戦闘地点評価との互換性も維持する。
         */
        if (context.request().destination() != null) {

            if (!context.isPositionAllowed(
                    context.request().destination()
            )) {

                return List.of();
            }

            return List.of(

                    new StudentMovementCandidate(

                            context.request().destination(),

                            100.0D,

                            "explicit_destination"
                    )
            );
        }

        StudentMovementStrategy strategy =
                findStrategy(

                        context.request().purpose()
                );

        if (strategy == null) {

            return List.of();
        }

        return strategy.findCandidates(context);
    }
}