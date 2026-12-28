package com.licht_meilleur.blue_student.ai_archive.core;

import com.licht_meilleur.blue_student.ai_archive.combat.tactical.StudentCombatPointManager;
import com.licht_meilleur.blue_student.weapon.WeaponSpec;

public record StudentBrainContext(

        StudentPerception perception,

        StudentCombatPointManager combatPoints,

        WeaponSpec weapon,

        /*
         * 現在、認識している敵から
         * 実際に狙われているか。
         */
        boolean targetedByEnemy,

        /*
         * 自分を狙っている敵のうち、
         * 視認できる最も近い敵との距離。
         *
         * 対象が存在しなければ
         * Double.POSITIVE_INFINITY。
         */
        double nearestThreatDistance,

        /*
         * 近接戦闘による危険性。
         */
        boolean meleeThreat,

        /*
         * スプリント可能か。
         */
        boolean canSprint,

        /*
         * 逃走経路が見つからない状態か。
         */
        boolean escapeRouteFailed,

        /*
         * ホシノなどが防御行動中か。
         */
        boolean guarding,

        /*
         * 戦闘自体が許可されているか。
         */
        boolean combatAllowed

) {

    public long gameTime() {

        return perception.gameTime();
    }

    public boolean hasTarget() {

        return perception.hasTarget();
    }

    public boolean hasVisibleThreat() {

        return Double.isFinite(
                nearestThreatDistance
        );
    }

    public boolean canAttack() {

        return combatAllowed

                && perception.canAttack()

                && !perception.needsReload()

                && !perception.reloading();
    }

    public boolean needsReload() {

        return perception.needsReload()

                || perception.reloading();
    }

    public boolean immediateDanger() {

        return perception.immediateDanger();
    }
}