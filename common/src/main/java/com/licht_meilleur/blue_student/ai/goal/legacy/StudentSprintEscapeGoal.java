package com.licht_meilleur.blue_student.ai.goal.legacy;

import com.licht_meilleur.blue_student.ai_archive.combat.StudentCombatArea;
import com.licht_meilleur.blue_student.ai.movement.StudentMovementMode;
import com.licht_meilleur.blue_student.ai_archive.debug.StudentAiDebug;
import com.licht_meilleur.blue_student.ai_archive.combat.hate.EnemyHateManager;
import com.licht_meilleur.blue_student.ai_archive.escape.controller.StudentEscapeController;
import com.licht_meilleur.blue_student.ai_archive.escape.controller.StudentReactiveEscapeController;
import com.licht_meilleur.blue_student.ai.movement.StudentSprintController;
import com.licht_meilleur.blue_student.ai_archive.movement.tactical.StudentFacingController;

import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;
import com.licht_meilleur.blue_student.entity.HinaEntity;
import com.licht_meilleur.blue_student.entity.HoshinoEntity;

import com.licht_meilleur.blue_student.student.IStudentEntity;
import com.licht_meilleur.blue_student.student.StudentForm;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Monster;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

public final class StudentSprintEscapeGoal extends Goal {

    private static final double START_DISTANCE = 6.0D;

    private static final double THREAT_SEARCH_RANGE = 32.0D;

    private static final long LOST_HATE_GRACE = 6L;

    private static final long THREAT_SCAN_INTERVAL = 2L;

    private static final long RETRY_INTERVAL = 5L;

    private static final int MAX_ROUTE_FAILURES = 4;

    /*
     * 補助経路を利用する最大時間。
     */
    private static final long FALLBACK_TIMEOUT = 40L;

    private static final boolean DEBUG_ESCAPE = true;

    private final PathfinderMob mob;

    private final IStudentEntity student;

    private final List<LivingEntity> threats =
            new ArrayList<>();

    /*
     * 生徒ごとの反応型逃走Controller。
     */
    private final StudentReactiveEscapeController reactive =
            new StudentReactiveEscapeController();

    private long nextThreatScanTime;

    private long lastTargetedTime;

    private long retryAllowedTime;

    private long nextFallbackTime;

    private long fallbackStartTime;

    private int routeFailures;

    private boolean abortEscape;

    private boolean usingFallback;

    private boolean lastSprinting;

    public StudentSprintEscapeGoal(

            PathfinderMob mob,

            IStudentEntity student
    ) {

        this.mob = mob;

        this.student = student;

        this.setFlags(

                EnumSet.of(

                        Flag.MOVE,

                        Flag.LOOK
                )
        );
    }

    private boolean canRunEscape() {

        if (!(mob.level() instanceof ServerLevel)) {

            return false;
        }

        if (!mob.isAlive()

                || mob.isPassenger()

                || mob.isInWater()) {

            return false;
        }

        if (!(mob instanceof AbstractStudentEntity se)) {

            return false;
        }

        if (se.isLifeLockedForGoal()

                || se.getForm() == StudentForm.BR) {

            return false;
        }

        if (mob instanceof HinaEntity hina

                && hina.isFlying()) {

            return false;
        }

        return StudentCombatArea.canCombat(

                mob,

                student
        );
    }

    @Override
    public boolean canUse() {

        if (!canRunEscape()) {

            return false;
        }

        long now =
                mob.level().getGameTime();

        if (now < retryAllowedTime) {

            return false;
        }

        /*
         * ホシノのガードを優先。
         */
        if (mob instanceof HoshinoEntity hoshino

                && hoshino.isGuarding()) {

            return false;
        }

        refreshThreats(now);

        for (LivingEntity threat : threats) {

            if (mob.distanceToSqr(threat)

                    <= START_DISTANCE * START_DISTANCE

                    && mob.getSensing()
                    .hasLineOfSight(threat)) {

                return true;
            }
        }

        return false;
    }

    @Override
    public boolean canContinueToUse() {

        if (!canRunEscape() || abortEscape) {

            return false;
        }

        long now =
                mob.level().getGameTime();

        refreshThreats(now);

        /*
         * 実際に敵視されている間は継続する。
         */
        if (!threats.isEmpty()) {

            lastTargetedTime = now;

            return true;
        }

        return now - lastTargetedTime
                < LOST_HATE_GRACE;
    }

    @Override
    public void start() {

        long now =
                mob.level().getGameTime();

        abortEscape = false;

        routeFailures = 0;

        usingFallback = false;

        nextFallbackTime = 0L;

        fallbackStartTime = 0L;

        lastTargetedTime = now;

        lastSprinting = false;

        mob.getNavigation().stop();

        reactive.reset(mob);

        if (mob instanceof AbstractStudentEntity se) {

            se.setSprintEscaping(true);

            se.clearCombatFireRequests();
        }

        if (mob instanceof HoshinoEntity hoshino) {

            hoshino.releaseGuardForMovement();
        }

        if (DEBUG_ESCAPE) {

            StudentAiDebug.log(StudentAiDebug.LEGACY_ESCAPE,

                    "[SPRINT-ESCAPE] START "

                            + student.getStudentId()

                            + " Threats="

                            + threats.size()
            );
        }
    }

    @Override
    public boolean requiresUpdateEveryTick() {

        return true;
    }

    @Override
    public void tick() {

        if (!(mob instanceof AbstractStudentEntity se)) {

            return;
        }

        if (!canRunEscape()) {

            return;
        }

        long now =
                mob.level().getGameTime();

        refreshThreats(now);

        se.clearCombatFireRequests();

        if (!threats.isEmpty()) {

            lastTargetedTime = now;
        }

        /*
         * スタミナによって速度だけを切り替える。
         *
         * 進行方向は変更しない。
         */
        boolean sprinting =
                se.canCombatSprint();

        double speed =

                sprinting

                        ? StudentSprintController.SPRINT_SPEED

                        : StudentSprintController.RUN_SPEED;

        if (lastSprinting != sprinting) {

            lastSprinting = sprinting;
/*
            if (DEBUG_ESCAPE) {

                StudentAiDebug.log(StudentAiDebug.LEGACY_ESCAPE,

                        "[SPRINT-ESCAPE] "

                                + student.getStudentId()

                                + " Mode="

                                + (sprinting ? "SPRINT" : "RUN")

                                + " Stamina="

                                + se.getCombatStamina()
                                .getStamina()
                );
            }

 */
        }



        /*
         * 補助経路を使用している場合。
         *
         * 通常の方向判断とNavigationを
         * 同時に動かさない。
         */
        if (usingFallback) {

            boolean finished =
                    mob.getNavigation().isDone();

            boolean timedOut =
                    now - fallbackStartTime
                            >= FALLBACK_TIMEOUT;

            if (!finished && !timedOut) {

                mob.getNavigation()
                        .setSpeedModifier(speed);

                setMovingMode(se, sprinting);

                StudentFacingController.faceMovement(mob);

                return;
            }

            mob.getNavigation().stop();

            usingFallback = false;

            reactive.reset(mob);

            if (DEBUG_ESCAPE) {

                StudentAiDebug.log(StudentAiDebug.LEGACY_ESCAPE,

                        "[REACTIVE-ESCAPE] FALLBACK_END "

                                + student.getStudentId()
                );
            }
        }

        /*
         * 通常の逃走。
         *
         * 遠距離経路を検索せず、
         * 通れる方向を維持する。
         */
        boolean moving =
                reactive.tick(

                        mob,

                        student,

                        threats,

                        speed
                );

        if (moving) {

            routeFailures = 0;

            setMovingMode(se, sprinting);

            StudentFacingController.faceMovement(mob);

            return;
        }

        /*
         * 反応型移動では通れる道がなかった。
         */
        se.setCombatMovementMode(

                StudentMovementMode.IDLE
        );

        /*
         * 敵視解除の猶予中には
         * 新しい補助経路を探索しない。
         */
        if (threats.isEmpty()) {

            return;
        }

        if (now >= nextFallbackTime) {

            startFallback(now, speed);
        }
    }

    private void setMovingMode(

            AbstractStudentEntity se,

            boolean sprinting
    ) {

        se.setCombatMovementMode(

                sprinting

                        ? StudentMovementMode.SPRINT

                        : StudentMovementMode.RUN
        );
    }

    /*
     * 行き止まりや段差など、
     * 反応型移動では進めない場合の補助。
     */
    private void startFallback(

            long now,

            double speed
    ) {

        nextFallbackTime =
                now + RETRY_INTERVAL;

        StudentEscapeController.EscapeRoute route =

                StudentEscapeController.findEscapeRoute(

                        mob,

                        student,

                        threats,

                        null,

                        reactive.getDirection()
                );

        if (route == null) {

            handleRouteFailure(now);

            return;
        }

        reactive.stopMovement(mob);

        boolean started =
                mob.getNavigation().moveTo(

                        route.path(),

                        speed
                );

        if (!started) {

            handleRouteFailure(now);

            return;
        }

        usingFallback = true;

        fallbackStartTime = now;

        routeFailures = 0;

        if (DEBUG_ESCAPE) {

            StudentAiDebug.log(StudentAiDebug.LEGACY_ESCAPE,

                    "[REACTIVE-ESCAPE] FALLBACK_START "

                            + student.getStudentId()

                            + " Destination="

                            + route.destination()
            );
        }
    }

    private void handleRouteFailure(long now) {

        routeFailures++;

        if (DEBUG_ESCAPE) {

            StudentAiDebug.log(StudentAiDebug.LEGACY_ESCAPE,

                    "[REACTIVE-ESCAPE] FAILED "

                            + student.getStudentId()

                            + " Count="

                            + routeFailures
            );
        }

        if (routeFailures >= MAX_ROUTE_FAILURES) {

            abortEscape = true;

            retryAllowedTime =
                    now + 30L;
        }
    }

    private void refreshThreats(long now) {

        /*
         * 敵視解除・死亡は随時反映。
         */
        threats.removeIf(

                enemy -> !isActiveThreat(enemy)
        );

        if (now < nextThreatScanTime) {

            return;
        }

        nextThreatScanTime =
                now + THREAT_SCAN_INTERVAL;

        if (!(mob.level() instanceof ServerLevel level)) {

            threats.clear();

            return;
        }

        var nearby =
                level.getEntitiesOfClass(

                        Monster.class,

                        mob.getBoundingBox().inflate(

                                THREAT_SEARCH_RANGE
                        ),

                        this::isActiveThreat
                );

        for (Monster enemy : nearby) {

            if (!threats.contains(enemy)) {

                threats.add(enemy);
            }
        }
    }

    private boolean isActiveThreat(

            LivingEntity enemy
    ) {

        if (!(enemy instanceof Mob hostile)

                || !enemy.isAlive()

                || enemy.isRemoved()

                || enemy.level() != mob.level()) {

            return false;
        }

        if (mob.isAlliedTo(hostile)) {

            return false;
        }

        if (mob.distanceToSqr(enemy)

                > THREAT_SEARCH_RANGE
                * THREAT_SEARCH_RANGE) {

            return false;
        }

        /*
         * 仮想ヘイト値ではなく、
         * 実際の攻撃対象を確認。
         */
        return EnemyHateManager.isActuallyTargeted(

                enemy,

                mob
        );
    }

    @Override
    public void stop() {

        long now =
                mob.level().getGameTime();

        String reason;

        if (abortEscape) {

            reason = "no_escape_route";

        } else if (!canRunEscape()) {

            reason = "combat_unavailable";

        } else if (threats.isEmpty()

                && now - lastTargetedTime
                >= LOST_HATE_GRACE) {

            reason = "hate_lost";

        } else {

            reason = "interrupted";
        }

        mob.getNavigation().stop();

        reactive.stopMovement(mob);

        if (mob instanceof AbstractStudentEntity se) {

            se.setSprintEscaping(false);

            se.clearCombatFireRequests();

            se.setCombatMovementMode(

                    StudentMovementMode.IDLE
            );
        }

        if (DEBUG_ESCAPE) {

            StudentAiDebug.log(StudentAiDebug.LEGACY_ESCAPE,

                    "[SPRINT-ESCAPE] END "

                            + student.getStudentId()

                            + " Reason="

                            + reason
            );
        }

        usingFallback = false;

        abortEscape = false;

        routeFailures = 0;

        nextFallbackTime = 0L;

        fallbackStartTime = 0L;

        nextThreatScanTime = 0L;

        threats.clear();

        reactive.reset(mob);
    }
}