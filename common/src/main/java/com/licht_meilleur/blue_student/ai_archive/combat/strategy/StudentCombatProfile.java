package com.licht_meilleur.blue_student.ai_archive.combat.strategy;

import com.licht_meilleur.blue_student.student.StudentTacticalRole;

public record StudentCombatProfile(

        double aggression,

        double caution,

        double mobility,

        double coverPreference,

        double retreatPreference,

        double lastStandPreference

) {

    public static StudentCombatProfile forRole(
            StudentTacticalRole role
    ) {

        return switch (role) {

            case FRONTLINE ->
                    new StudentCombatProfile(
                            0.90D,
                            0.30D,
                            0.65D,
                            0.40D,
                            0.25D,
                            0.90D
                    );

            case MIDLINE ->
                    new StudentCombatProfile(
                            0.65D,
                            0.60D,
                            0.75D,
                            0.70D,
                            0.45D,
                            0.65D
                    );

            case BACKLINE ->
                    new StudentCombatProfile(
                            0.45D,
                            0.80D,
                            0.45D,
                            0.95D,
                            0.65D,
                            0.50D
                    );

            case SUPPORT ->
                    new StudentCombatProfile(
                            0.30D,
                            0.90D,
                            0.45D,
                            0.90D,
                            0.75D,
                            0.45D
                    );
        };
    }
}