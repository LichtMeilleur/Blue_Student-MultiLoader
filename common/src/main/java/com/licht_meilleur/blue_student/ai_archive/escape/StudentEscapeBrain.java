package com.licht_meilleur.blue_student.ai_archive.escape;

import com.licht_meilleur.blue_student.ai_archive.combat.tactical.StudentTactic;
import com.licht_meilleur.blue_student.ai.movement.StudentMovementMode;
import com.licht_meilleur.blue_student.ai_archive.core.*;

public final class StudentEscapeBrain
        implements StudentThoughtModule {

    /*
     * スプリントを開始する距離。
     */
    private static final double SPRINT_START = 5.0D;

    /*
     * スプリントを解除する距離。
     */
    private static final double SPRINT_END = 8.0D;

    /*
     * 反撃中に退避を再開する距離。
     */
    private static final double RETREAT_RESTART = 6.0D;

    /*
     * 反撃するための理想的な距離。
     */
    private static final double SAFE_DISTANCE = 10.0D;

    private static final long ROUTE_RETRY_TICKS = 30L;

    /*
     * 実際の走行速度とは別の、
     * 逃走思考内部の段階。
     */
    private enum EscapePhase {

        FAST_RETREAT,

        NORMAL_RETREAT,

        COUNTER_ATTACK
    }

    private EscapePhase phase =
            EscapePhase.COUNTER_ATTACK;

    private long retryAfter;

    @Override
    public StudentThoughtDomain getDomain() {

        return StudentThoughtDomain.ESCAPE;
    }

    @Override
    public boolean canThink(

            StudentBrainContext context,

            StudentBrainPlan current
    ) {

        if (!context.combatAllowed()) {

            return false;
        }

        /*
         * 爆発などの緊急事態。
         */
        if (context.perception().explosionDanger()) {

            return true;
        }

        /*
         * 防御中のホシノなどは
         * 通常戦闘思考へ任せる。
         */
        if (context.guarding()) {

            return false;
        }

        if (!context.targetedByEnemy()

                || !context.hasVisibleThreat()

                || !context.meleeThreat()) {

            return false;
        }

        /*
         * 一度逃走思考へ移行した場合は、
         * 敵視されている間は防御的な
         * 戦闘判断を継続する。
         */
        if (current.domain() == getDomain()) {

            return true;
        }

        return context.nearestThreatDistance()

                <= RETREAT_RESTART;
    }

    @Override
    public void onEnter(

            StudentBrainContext context,

            StudentMemory memory
    ) {

        double distance =
                getDangerDistance(context);

        phase = distance <= SPRINT_START

                ? EscapePhase.FAST_RETREAT

                : EscapePhase.NORMAL_RETREAT;

        retryAfter = 0L;
    }

    @Override
    public void onExit(StudentMemory memory) {

        phase = EscapePhase.COUNTER_ATTACK;

        retryAfter = 0L;
    }

    @Override
    public StudentBrainPlan think(

            StudentBrainContext context,

            StudentMemory memory,

            StudentBrainPlan current
    ) {

        StudentPerception p =
                context.perception();

        long now =
                context.gameTime();

        double distance =
                getDangerDistance(context);

        /*
         * 武器射程が短い生徒は
         * 必要以上に離れない。
         */
        double safeDistance =

                Math.max(

                        3.0D,

                        Math.min(

                                SAFE_DISTANCE,

                                p.weaponRange() * 0.8D
                        )
                );

        double sprintEnd =

                Math.min(

                        SPRINT_END,

                        safeDistance
                );

        double sprintStart =

                Math.min(

                        SPRINT_START,

                        sprintEnd - 1.0D
                );

        double retreatRestart =

                Math.min(

                        RETREAT_RESTART,

                        safeDistance - 1.0D
                );

        /*
         * 移動できなかった場合は、
         * その場で迎撃・リロードする。
         *
         * 毎tick経路検索を繰り返さない。
         */
        if (context.escapeRouteFailed()

                && now >= retryAfter) {

            retryAfter =
                    now + ROUTE_RETRY_TICKS;
        }

        if (now < retryAfter) {

            return stationaryDecision(

                    context,

                    "escape_route_unavailable"
            );
        }

        /*
         * 爆発の危険は通常の距離判断より優先。
         */
        if (p.explosionDanger()) {

            phase =
                    EscapePhase.FAST_RETREAT;

            return retreatDecision(

                    context,

                    true,

                    "explosion_danger"
            );
        }

        /*
         * 現在の逃走段階を評価する。
         */
        switch (phase) {

            case FAST_RETREAT -> {

                if (distance >= safeDistance) {

                    phase =
                            EscapePhase.COUNTER_ATTACK;

                } else if (distance >= sprintEnd) {

                    phase =
                            EscapePhase.NORMAL_RETREAT;
                }
            }

            case NORMAL_RETREAT -> {

                if (distance <= sprintStart) {

                    phase =
                            EscapePhase.FAST_RETREAT;

                } else if (distance >= safeDistance) {

                    phase =
                            EscapePhase.COUNTER_ATTACK;
                }
            }

            case COUNTER_ATTACK -> {

                if (distance <= sprintStart) {

                    phase =
                            EscapePhase.FAST_RETREAT;

                } else if (distance <= retreatRestart) {

                    phase =
                            EscapePhase.NORMAL_RETREAT;
                }
            }
        }

        /*
         * 思考段階に対応する行動を返す。
         */
        return switch (phase) {

            case FAST_RETREAT -> retreatDecision(

                    context,

                    true,

                    "secure_emergency_distance"
            );

            case NORMAL_RETREAT -> retreatDecision(

                    context,

                    false,

                    "secure_counterattack_distance"
            );

            case COUNTER_ATTACK -> stationaryDecision(

                    context,

                    "counterattack_at_safe_distance"
            );
        };
    }

    private double getDangerDistance(
            StudentBrainContext context
    ) {

        if (context.perception().explosionDanger()) {

            return Math.min(

                    context.nearestThreatDistance(),

                    context.perception().distance()
            );
        }

        return context.nearestThreatDistance();
    }

    private StudentBrainPlan retreatDecision(

            StudentBrainContext context,

            boolean requestSprint,

            String reason
    ) {

        /*
         * スタミナ不足でも逃走思考は維持。
         * 走行速度だけを変更する。
         */
        StudentMovementMode movementMode =

                requestSprint && context.canSprint()

                        ? StudentMovementMode.SPRINT

                        : StudentMovementMode.RUN;

        StudentDecision decision =
                new StudentDecision(

                        StudentObjective.SURVIVE,

                        StudentTactic.DEFENSIVE_COMBAT,

                        StudentAction.RETREAT_AND_FIRE,

                        120.0D,

                        10,

                        reason
                );

        return new StudentBrainPlan(

                getDomain(),

                decision,

                movementMode
        );
    }

    private StudentBrainPlan stationaryDecision(

            StudentBrainContext context,

            String reason
    ) {

        StudentDecision decision;

        if (context.needsReload()) {

            decision = new StudentDecision(

                    StudentObjective.SURVIVE,

                    StudentTactic.DEFENSIVE_COMBAT,

                    StudentAction.RELOAD,

                    100.0D,

                    20,

                    reason + "_reload"
            );

        } else if (context.canAttack()) {

            decision = new StudentDecision(

                    StudentObjective.SURVIVE,

                    StudentTactic.DEFENSIVE_COMBAT,

                    StudentAction.HOLD_AND_FIRE,

                    110.0D,

                    10,

                    reason + "_fire"
            );

        } else {

            decision = new StudentDecision(

                    StudentObjective.SURVIVE,

                    StudentTactic.DEFENSIVE_COMBAT,

                    StudentAction.WAIT,

                    50.0D,

                    5,

                    reason + "_wait"
            );
        }

        return new StudentBrainPlan(

                getDomain(),

                decision,

                StudentMovementMode.IDLE
        );
    }
}