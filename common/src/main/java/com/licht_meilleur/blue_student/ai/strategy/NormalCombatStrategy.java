package com.licht_meilleur.blue_student.ai.strategy;

import com.licht_meilleur.blue_student.ai.brain.*;
import com.licht_meilleur.blue_student.ai.tactical.StudentCombatPointManager;
import com.licht_meilleur.blue_student.weapon.WeaponSpec;

import java.util.List;

public class NormalCombatStrategy
        implements StudentCombatStrategy {

    @Override
    public StudentCombatProfile getProfile(
            StudentPerception perception
    ) {

        return StudentCombatProfile.forRole(
                perception.role()
        );
    }

    /*
     * 従来のBrainとの互換性を維持。
     */
    @Override
    public List<StudentDecision> evaluate(
            StudentPerception perception,
            StudentMemory memory
    ) {

        return List.of(
                stationaryDecision(perception)
        );
    }

    /*
     * 新しいポイント更新式の戦闘判断。
     */
    public StudentDecision evaluatePointCombat(
            StudentPerception p,
            StudentMemory memory,
            StudentCombatPointManager points,
            StudentDecision current,
            WeaponSpec weapon
    ) {

        if (!p.hasTarget()) {

            return StudentDecision.idle();
        }

        long now =
                p.gameTime();

        /*
         * 1. 移動中の場合。
         *
         * 射程や敵との距離が少し変化しても、
         * 基本的には現在の経路を維持する。
         */
        if (memory.getMovementDestination() != null
                && current.isMovementAction()) {

            /*
             * 爆発の危険がある場合のみ
             * 移動途中の緊急変更を許可。
             */
            if (p.explosionDanger()
                    && current.action()
                    != StudentAction.RETREAT_AND_FIRE) {

                return retreatDecision(
                        "explosion_danger"
                );
            }

            return current;
        }

        /*
         * 2. 経路探索に失敗している。
         *
         * 一定時間は移動を繰り返さず、
         * 現在地から迎撃する。
         */
        if (points.isWaitingForRetry(now)) {

            if (p.needsReload() || p.reloading()) {

                return reloadDecision(
                        "reload_while_waiting"
                );
            }

            if (p.canAttack()) {

                return new StudentDecision(
                        StudentObjective.SURVIVE,
                        StudentTactic.LAST_STAND,
                        StudentAction.LAST_STAND,
                        100.0D,
                        40,
                        "waiting_for_relocation_retry"
                );
            }

            return new StudentDecision(
                    StudentObjective.SURVIVE,
                    StudentTactic.DEFENSIVE_COMBAT,
                    StudentAction.WAIT,
                    10.0D,
                    10,
                    "no_reachable_firing_point"
            );
        }

        /*
         * 3. 爆発の危険。
         */
        if (p.explosionDanger()) {

            return retreatDecision(
                    "explosion_danger"
            );
        }

        /*
         * 一度退避を開始したら、
         * 十分な距離を確保するまで継続する。
         */
        if (current.action()
                == StudentAction.RETREAT_AND_FIRE

                && p.distance() < 10.0D) {

            return retreatDecision(
                    "maintain_safe_distance"
            );
        }

        /*
         * 急接近されている場合は、
         * 通常のポイント更新ではなく全力走行。
         */
        if (p.distance() <= 4.5D

                && p.enemyIntent().closingIn

                && (
                p.enemyIntent().targetingSelf

                        || p.enemyIntent().targetFacingSelf
        )) {

            return retreatDecision(
                    "enemy_closing_in"
            );
        }

        /*
         * 被弾直後で危険な距離にいる場合。
         */
        if (p.recentlyHurt()
                && p.distance() <= 6.0D) {

            return retreatDecision(
                    "damaged_at_close_range"
            );
        }

        /*
         * 4. 射撃不能。
         *
         * 適正距離ではなく、実際の射撃可能性
         * に応じて接近する。
         */
        if (!p.canAttack()) {

            return new StudentDecision(
                    StudentObjective.ENGAGE_ENEMY,
                    StudentTactic.DIRECT_ENGAGEMENT,
                    StudentAction.APPROACH,
                    90.0D,
                    100,
                    "find_new_firing_line"
            );
        }

        /*
         * 5. 射撃ポイントの更新。
         */
        if (points.shouldRelocate(
                p,
                weapon
        )) {

            /*
             * 近接攻撃の危険が差し迫っている場合は
             * 通常の地点更新より後退を優先。
             */
            if (p.immediateDanger()) {

                return retreatDecision(
                        "immediate_melee_threat"
                );
            }

            return new StudentDecision(
                    StudentObjective.ENGAGE_ENEMY,
                    StudentTactic.MOBILE_COMBAT,
                    StudentAction.REPOSITION_AND_FIRE,
                    95.0D,
                    100,
                    "update_combat_point"
            );
        }

        /*
         * 6. 現在地を維持して戦闘。
         */
        return stationaryDecision(p);
    }

    private StudentDecision stationaryDecision(
            StudentPerception p
    ) {

        if (!p.hasTarget()) {

            return StudentDecision.idle();
        }

        if (p.needsReload() || p.reloading()) {

            return reloadDecision(
                    "reload_at_current_point"
            );
        }

        if (p.canAttack()) {

            return new StudentDecision(
                    StudentObjective.ENGAGE_ENEMY,
                    StudentTactic.DIRECT_ENGAGEMENT,
                    StudentAction.HOLD_AND_FIRE,
                    80.0D,
                    30,
                    "maintain_firing_point"
            );
        }

        return new StudentDecision(
                StudentObjective.ENGAGE_ENEMY,
                StudentTactic.DIRECT_ENGAGEMENT,
                StudentAction.APPROACH,
                90.0D,
                100,
                "acquire_firing_position"
        );
    }

    private StudentDecision retreatDecision(
            String reason
    ) {

        return new StudentDecision(
                StudentObjective.SURVIVE,
                StudentTactic.DEFENSIVE_COMBAT,
                StudentAction.RETREAT_AND_FIRE,
                120.0D,
                100,
                reason
        );
    }

    private StudentDecision reloadDecision(
            String reason
    ) {

        return new StudentDecision(
                StudentObjective.SURVIVE,
                StudentTactic.DEFENSIVE_COMBAT,
                StudentAction.RELOAD,
                95.0D,
                20,
                reason
        );
    }
}