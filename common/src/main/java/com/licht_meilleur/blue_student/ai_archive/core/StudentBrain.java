package com.licht_meilleur.blue_student.ai_archive.core;

import com.licht_meilleur.blue_student.ai_archive.combat.StudentCombatBrain;
import com.licht_meilleur.blue_student.ai_archive.combat.tactical.StudentTactic;
import com.licht_meilleur.blue_student.ai_archive.escape.StudentEscapeBrain;
import com.licht_meilleur.blue_student.ai_archive.noncombat.StudentNonCombatBrain;
import com.licht_meilleur.blue_student.ai_archive.debug.StudentAiDebug;
import com.licht_meilleur.blue_student.ai.movement.StudentMovementMode;
import com.licht_meilleur.blue_student.ai_archive.combat.strategy.NormalCombatStrategy;
import com.licht_meilleur.blue_student.ai_archive.combat.strategy.StudentCombatStrategy;
import com.licht_meilleur.blue_student.ai_archive.combat.tactical.StudentCombatPointManager;
import com.licht_meilleur.blue_student.weapon.WeaponSpec;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public final class StudentBrain {

    /*
     * 現在の行動を維持するための補正。
     */
    private static final double CONTINUITY_BONUS = 12.0D;

    /*
     * 思考をやり直す最短間隔。
     */
    private static final long THINK_INTERVAL = 5L;

    private final StudentMemory memory =
            new StudentMemory();

    private StudentCombatStrategy strategy =
            new NormalCombatStrategy();

    private StudentDecision decision =
            StudentDecision.idle();

    private long decisionEndTime = 0L;

    private long nextThinkTime = 0L;

    private boolean forceReplan = true;

    /*
     * 思考分野の管理。
     */
    private final StudentCombatBrain combatBrain =
            new StudentCombatBrain();

    private final StudentEscapeBrain escapeBrain =
            new StudentEscapeBrain();

    private final StudentNonCombatBrain nonCombatBrain =
            new StudentNonCombatBrain();

    /*
     * 上から優先順位順に評価する。
     */
    private final List<StudentThoughtModule> thoughtModules =
            new ArrayList<>(

                    List.of(

                            escapeBrain,

                            combatBrain,

                            nonCombatBrain
                    )
            );

    private StudentThoughtModule activeModule;

    private StudentBrainPlan currentPlan =
            StudentBrainPlan.idle();

    private long nextDomainThinkTime;

    private boolean debugBrain = true;

    public StudentDecision think(
            StudentPerception perception
    ) {

        long now = perception.gameTime();

        memory.tick(now);

        boolean targetChanged =
                memory.observe(perception);

        if (targetChanged) {

            forceReplan = true;
        }

        if (!perception.hasTarget()) {

            decision = StudentDecision.idle();

            return decision;
        }

        /*
         * 現在の行動が有効か確認。
         */
        boolean invalid =
                !isDecisionValid(
                        perception,
                        decision
                );

        boolean expired =
                now >= decisionEndTime;

        /*
         * 爆発の危険などは行動継続時間を無視する。
         */
        boolean emergency =
                now >= nextThinkTime
                        && perception.immediateDanger()
                        && decision.action()
                        != StudentAction.RETREAT_AND_FIRE
                        && (
                        decision.action()
                                != StudentAction.LAST_STAND
                                || perception.explosionDanger()
                );

        if (!forceReplan
                && !invalid
                && !expired
                && !emergency) {

            return decision;
        }

        /*
         * 緊急時以外は毎tick再計算しない。
         */
        if (!forceReplan
                && !emergency
                && now < nextThinkTime) {

            return decision;
        }

        nextThinkTime =
                now + THINK_INTERVAL;

        forceReplan = false;

        List<StudentDecision> candidates =
                strategy.evaluate(
                        perception,
                        memory
                );

        StudentDecision best =
                candidates.stream()
                        .filter(
                                candidate ->
                                        isDecisionValid(
                                                perception,
                                                candidate
                                        )
                        )
                        .max(
                                Comparator.comparingDouble(
                                        candidate ->
                                                evaluateScore(
                                                        candidate,
                                                        decision
                                                )
                                )
                        )
                        .orElse(
                                StudentDecision.idle()
                        );

        decision = best;

        decisionEndTime =
                now + best.durationTicks();

        return decision;
    }

    public StudentDecision thinkPointCombat(
            StudentPerception perception,
            StudentCombatPointManager points,
            WeaponSpec weapon
    ) {

        long now =
                perception.gameTime();

        memory.tick(now);

        boolean targetChanged =
                memory.observe(perception);

        if (targetChanged) {

            decision =
                    StudentDecision.idle();
        }

        /*
         * 通常戦闘はポイント更新方式。
         *
         * 将来的に他のStrategyを使用する場合は
         * 専用の思考処理へ分岐できる。
         */
        if (strategy instanceof NormalCombatStrategy normal) {

            StudentDecision next =
                    normal.evaluatePointCombat(
                            perception,
                            memory,
                            points,
                            decision,
                            weapon
                    );

            decision = next;

            decisionEndTime =
                    now + next.durationTicks();

            forceReplan = false;

            return decision;
        }

        return think(perception);
    }

    public StudentBrainPlan thinkDomain(

            StudentBrainContext context
    ) {

        long now =
                context.gameTime();

        /*
         * 共通記憶の更新。
         */
        memory.tick(now);

        boolean targetChanged =
                memory.observe(
                        context.perception()
                );

        if (targetChanged) {

            currentPlan = StudentBrainPlan.idle();

            decision = StudentDecision.idle();

            forceReplan = true;

            nextDomainThinkTime = 0L;
        }

        /*
         * 今回の状況に対応する思考分野を選択。
         */
        StudentThoughtModule selected =
                selectThoughtModule(context);

        boolean domainChanged =
                selected != activeModule;

        if (domainChanged) {

            changeThoughtModule(

                    selected,

                    context
            );
        }

        boolean emergency =
                context.immediateDanger();

        /*
         * 逃走中は距離による切り替えを
         * 素早く判断するため毎tick評価。
         *
         * 通常戦闘などは5tick間隔。
         */
        boolean urgentThought =

                selected.getDomain()

                        == StudentThoughtDomain.ESCAPE;

        /*
        if (!forceReplan

                && !emergency

                && !urgentThought

                && now < nextDomainThinkTime) {

            return currentPlan;
        }

         */

        forceReplan = false;

        nextDomainThinkTime =
                now + THINK_INTERVAL;

        StudentBrainPlan previous =
                currentPlan;

        /*
         * 選択された思考分野に判断を任せる。
         */
        StudentBrainPlan next =
                selected.think(

                        context,

                        memory,

                        previous
                );

        boolean actionChanged =

                previous.action()
                        != next.action();

        boolean movementModeChanged =

                previous.movementMode()

                        != next.movementMode();

        /*
         * 移動速度が変化しただけなら
         * 経路を破棄しない。
         *
         * スプリント→RUNでも、
         * 同じ方向へ進み続けられる。
         */
        if (actionChanged) {

            memory.clearMovement();
        }

        currentPlan = next;

        /*
         * 既存コードとの互換性を維持。
         */
        decision = next.decision();

        decisionEndTime =
                now + decision.durationTicks();

        if (debugBrain

                && (

                domainChanged

                        || actionChanged

                        || movementModeChanged

        )) {

            StudentAiDebug.log(StudentAiDebug.BRAIN,

                    "[BRAIN] "

                            + next.toDebugString()

                            + ", ThreatDistance="

                            + context.nearestThreatDistance()

                            + ", Targeted="

                            + context.targetedByEnemy()
            );
        }

        return currentPlan;
    }

    private StudentThoughtModule selectThoughtModule(

            StudentBrainContext context
    ) {

        for (StudentThoughtModule module :
                thoughtModules) {

            if (module.canThink(

                    context,

                    currentPlan
            )) {

                return module;
            }
        }

        return nonCombatBrain;
    }

    private void changeThoughtModule(

            StudentThoughtModule next,

            StudentBrainContext context
    ) {

        if (activeModule == next) {

            return;
        }

        if (activeModule != null) {

            activeModule.onExit(memory);
        }

        /*
         * 思考分野を変更した際は
         * 以前の移動計画を解除する。
         *
         * 実際のNavigation停止は
         * ActionExecutor側の担当。
         */
        memory.clearMovement();

        activeModule = next;

        currentPlan = new StudentBrainPlan(

                next.getDomain(),

                StudentDecision.idle(),

                StudentMovementMode.IDLE
        );

        next.onEnter(

                context,

                memory
        );

        forceReplan = true;
    }

    public void registerThoughtModule(

            StudentThoughtModule module
    ) {

        Objects.requireNonNull(module);

        /*
         * 同じ思考分野が二重登録されないようにする。
         */
        thoughtModules.removeIf(

                existing -> existing.getDomain()

                        == module.getDomain()
        );

        /*
         * 非戦闘思考は最後の受け皿なので、
         * 新しい思考分野はその手前へ追加する。
         */
        int index = thoughtModules.size();

        for (int i = 0; i < thoughtModules.size(); i++) {

            if (thoughtModules.get(i).getDomain()

                    == StudentThoughtDomain.NON_COMBAT) {

                index = i;

                break;
            }
        }

        thoughtModules.add(index, module);

        forceReplan = true;
    }

    public StudentBrainPlan getCurrentPlan() {

        return currentPlan;
    }

    public StudentThoughtDomain getThoughtDomain() {

        return currentPlan.domain();
    }

    public void setDebugBrain(boolean enabled) {

        this.debugBrain = enabled;
    }

    private double evaluateScore(
            StudentDecision candidate,
            StudentDecision current
    ) {

        double score = candidate.score();

        /*
         * 行動の頻繁な切り替えを防止。
         */
        if (candidate.action()
                == current.action()) {

            score += CONTINUITY_BONUS;
        }

        return score;
    }

    private boolean isDecisionValid(
            StudentPerception perception,
            StudentDecision candidate
    ) {

        return switch (candidate.action()) {

            case HOLD_AND_FIRE,
                 LAST_STAND,
                 STRAFE_AND_FIRE ->
                    perception.canAttack()
                            && !perception.needsReload()
                            && !perception.reloading();

            case APPROACH ->
                    perception.hasTarget()
                            && !perception.canAttack();

            case RELOAD ->
                    perception.needsReload()
                            || perception.reloading()
                            || perception.lowAmmo();

            case RETREAT_AND_FIRE,
                 REPOSITION_AND_FIRE,
                 EVADE ->
                    perception.hasTarget();

            default -> true;
        };
    }

    /*
     * 移動中に失敗した場合に使用。
     */
    public StudentDecision onMovementFailed(
            StudentPerception perception
    ) {

        long now = perception.gameTime();

        memory.markMovementFailure(now);

        /*
         * 移動できない場合も射撃を継続。
         */
        if (perception.canAttack()
                && !perception.needsReload()
                && !perception.reloading()) {

            decision = new StudentDecision(
                    StudentObjective.SURVIVE,
                    StudentTactic.LAST_STAND,
                    StudentAction.LAST_STAND,
                    100.0D,
                    60,
                    "no_reachable_combat_position"
            );

        } else if (perception.needsReload()
                || perception.reloading()) {

            decision = new StudentDecision(
                    StudentObjective.SURVIVE,
                    StudentTactic.DEFENSIVE_COMBAT,
                    StudentAction.RELOAD,
                    100.0D,
                    20,
                    "movement_failed_reload"
            );

        } else {

            decision = new StudentDecision(
                    StudentObjective.SURVIVE,
                    StudentTactic.DEFENSIVE_COMBAT,
                    StudentAction.WAIT,
                    10.0D,
                    12,
                    "movement_failed_wait"
            );
        }

        decisionEndTime =
                now + decision.durationTicks();

        nextThinkTime = now + 20L;

        forceReplan = false;

        return decision;
    }

    public void onMovementCompleted(
            long now
    ) {

        memory.markMovementSuccess(now);

        forceReplan = true;
    }

    public void requestReplan() {

        forceReplan = true;
    }

    /*
     * 他のGoalによる中断は
     * 経路探索失敗として扱わない。
     */
    public void suspend() {

        memory.clearMovement();

        if (activeModule != null) {

            activeModule.onExit(memory);
        }

        activeModule = null;

        currentPlan =
                StudentBrainPlan.idle();

        decision =
                StudentDecision.idle();

        nextDomainThinkTime = 0L;

        forceReplan = true;
    }

    public void setStrategy(

            StudentCombatStrategy strategy
    ) {

        this.strategy =
                Objects.requireNonNull(strategy);

        this.combatBrain.setStrategy(strategy);

        forceReplan = true;
    }

    public StudentDecision getDecision() {

        return decision;
    }

    public StudentMemory getMemory() {

        return memory;
    }
}