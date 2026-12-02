package com.licht_meilleur.blue_student.ai.action;

import com.licht_meilleur.blue_student.ai.brain.StudentBrain;
import com.licht_meilleur.blue_student.ai.brain.StudentBrainPlan;
import com.licht_meilleur.blue_student.ai.brain.StudentMemory;
import com.licht_meilleur.blue_student.ai.brain.StudentMovementMode;
import com.licht_meilleur.blue_student.ai.brain.StudentPerception;

import com.licht_meilleur.blue_student.ai.debug.StudentAiDebug;

import com.licht_meilleur.blue_student.ai.movement.StudentEscapeController;
import com.licht_meilleur.blue_student.ai.movement.StudentSprintController;

import com.licht_meilleur.blue_student.ai.perception.StudentThreatSensor;

import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;
import com.licht_meilleur.blue_student.student.IStudentEntity;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class StudentEscapeExecutor {

    /*
     * 通常の逃走経路探索間隔。
     */
    private static final int SEARCH_INTERVAL = 20;

    /*
     * 目的地到着後の再探索待機時間。
     */
    private static final int ARRIVAL_WAIT_TICKS = 5;

    /*
     * 移動失敗後の再探索待機時間。
     */
    private static final int FAILURE_WAIT_TICKS = 30;

    /*
     * 敵との距離が広がっているか
     * 確認する間隔。
     */
    private static final int PROGRESS_CHECK_INTERVAL = 40;

    /*
     * 進捗確認時に必要な距離の増加量。
     */
    private static final double MIN_DISTANCE_GAIN = 0.75D;

    /*
     * 一度の連続退避で許容する最大時間。
     */
    private static final int MAX_RETREAT_TICKS = 80;

    private final PathfinderMob mob;

    private final IStudentEntity student;

    private final StudentBrain brain;

    private final StudentMovementExecutor movementExecutor;

    /*
     * Brainへ通知する逃走失敗フラグ。
     */
    private boolean routeFailed;

    /*
     * 直前の逃走地点。
     */
    @Nullable
    private Vec3 lastDestination;

    /*
     * 現在の逃走方向。
     */
    private Vec3 escapeDirection = Vec3.ZERO;

    /*
     * 逃走専用の経路探索時刻。
     */
    private long nextSearchTime;

    /*
     * 逃走開始時刻。
     *
     * -1は未開始。
     */
    private long escapeStartTime = -1L;

    /*
     * 距離進捗の確認時刻。
     */
    private long progressCheckTime;

    private double progressDistance;

    public StudentEscapeExecutor(
            PathfinderMob mob,
            IStudentEntity student,
            StudentBrain brain,
            StudentMovementExecutor movementExecutor
    ) {

        this.mob = mob;
        this.student = student;
        this.brain = brain;
        this.movementExecutor = movementExecutor;
    }

    /*
     * 逃走行動を実行する。
     *
     * true:
     * 新しい逃走経路で移動を開始した。
     *
     * false:
     * 移動継続・待機・到着・失敗。
     */
    public boolean tick(
            StudentPerception perception,
            StudentThreatSensor.ThreatRead threatRead,
            StudentBrainPlan plan
    ) {

        StudentMemory memory =
                brain.getMemory();

        long now =
                perception.gameTime();

        List<LivingEntity> threats =
                collectThreats(
                        perception,
                        threatRead
                );

        /*
         * 逃走対象が存在しない場合。
         */
        if (threats.isEmpty()) {

            mob.getNavigation().stop();

            memory.clearMovement();

            routeFailed = true;

            return false;
        }

        double nearestDistance =
                getNearestThreatDistance(threats);

        /*
         * 既に逃走経路が存在する場合は
         * 現在の経路を維持する。
         */
        if (memory.getMovementDestination() != null) {

            tickActiveRoute(
                    memory,
                    now,
                    nearestDistance
            );

            return false;
        }

        /*
         * 経路探索の連続実行を防止。
         */
        if (now < nextSearchTime) {

            return false;
        }

        nextSearchTime =
                now + SEARCH_INTERVAL;

        /*
         * 初回の逃走方向を決定する。
         */
        initializeEscapeDirection(threats);

        /*
         * 有効な逃走経路を探索する。
         */
        StudentEscapeController.EscapeRoute route =
                findRoute(threats);

        if (route == null) {

            fail(
                    now,
                    "no_reachable_escape_route"
            );

            return false;
        }

        /*
         * 新しい逃走経路を開始する。
         */
        return startRoute(
                route,
                plan,
                now,
                nearestDistance
        );
    }

    /*
     * 自分にとって危険な敵を取得する。
     */
    private List<LivingEntity> collectThreats(
            StudentPerception perception,
            StudentThreatSensor.ThreatRead threatRead
    ) {

        List<LivingEntity> threats =
                threatRead.visibleThreats();

        /*
         * クリーパーについては敵視されていなくても
         * 爆発の危険性を考慮する。
         */
        if (perception.explosionDanger()

                && perception.target() != null

                && !threats.contains(
                perception.target()
        )) {

            List<LivingEntity> expanded =
                    new ArrayList<>(threats);

            expanded.add(
                    perception.target()
            );

            return expanded;
        }

        return threats;
    }

    /*
     * 最も近い脅威までの距離。
     */
    private double getNearestThreatDistance(
            List<LivingEntity> threats
    ) {

        return threats.stream()

                .mapToDouble(mob::distanceTo)

                .min()

                .orElse(
                        Double.POSITIVE_INFINITY
                );
    }

    /*
     * 現在の逃走経路を監視する。
     */
    private void tickActiveRoute(
            StudentMemory memory,
            long now,
            double nearestDistance
    ) {

        memory.updateMovementProgress(
                mob.position(),
                now
        );

        /*
         * 実際に敵との距離が広がっているか。
         */
        if (now >= progressCheckTime) {

            double gainedDistance =
                    nearestDistance
                            - progressDistance;

            if (gainedDistance < MIN_DISTANCE_GAIN) {

                fail(
                        now,
                        "no_distance_gain"
                );

                return;
            }

            progressDistance =
                    nearestDistance;

            progressCheckTime =
                    now + PROGRESS_CHECK_INTERVAL;
        }

        /*
         * 長時間逃走を繰り返すことを防止。
         */
        if (escapeStartTime >= 0L

                && now - escapeStartTime
                >= MAX_RETREAT_TICKS) {

            fail(
                    now,
                    "retreat_timeout"
            );

            return;
        }

        /*
         * 目的地への到着。
         */
        if (memory.hasReachedDestination(
                mob.position()
        )) {

            mob.getNavigation().stop();

            brain.onMovementCompleted(now);

            nextSearchTime =
                    now + ARRIVAL_WAIT_TICKS;

            return;
        }

        /*
         * 経路を失った場合。
         */
        if (mob.getNavigation().isDone()) {

            fail(
                    now,
                    "navigation_ended"
            );

            return;
        }

        /*
         * 移動が進んでいない場合。
         */
        if (memory.isMovementStalled(now)) {

            fail(
                    now,
                    "movement_stalled"
            );

            return;
        }

        /*
         * 経路のタイムアウト。
         */
        if (memory.isMovementTimedOut(now)) {

            fail(
                    now,
                    "movement_timeout"
            );
        }
    }

    /*
     * 最初の逃走方向を決定する。
     *
     * 既に方向が存在する場合は維持する。
     */
    private void initializeEscapeDirection(
            List<LivingEntity> threats
    ) {

        if (escapeDirection.lengthSqr()
                >= 1.0E-6D) {

            return;
        }

        LivingEntity nearest =
                threats.stream()

                        .min(
                                Comparator.comparingDouble(
                                        mob::distanceToSqr
                                )
                        )

                        .orElse(null);

        if (nearest == null) {

            return;
        }

        Vec3 away =
                mob.position().subtract(
                        nearest.position()
                );

        escapeDirection =
                horizontalDirection(away);
    }

    /*
     * 逃走経路の探索。
     *
     * 今後ここへ地形パターンや
     * 経路記憶を接続する。
     */
    @Nullable
    private StudentEscapeController.EscapeRoute findRoute(
            List<LivingEntity> threats
    ) {

        return StudentEscapeController.findEscapeRoute(
                mob,
                student,
                threats,
                lastDestination,
                escapeDirection
        );
    }

    /*
     * 逃走経路の実行を開始する。
     */
    private boolean startRoute(
            StudentEscapeController.EscapeRoute route,
            StudentBrainPlan plan,
            long now,
            double nearestDistance
    ) {

        StudentMemory memory =
                brain.getMemory();

        /*
         * Brainからスプリントの要求があっても
         * スタミナがなければRUNを使用する。
         */
        boolean sprint =
                plan.wantsSprint();

        if (mob instanceof AbstractStudentEntity se) {

            sprint =
                    sprint && se.canCombatSprint();
        }

        double speed =
                sprint
                        ? StudentSprintController.SPRINT_SPEED
                        : StudentSprintController.RUN_SPEED;

        movementExecutor.releaseGuardForMovement();

        /*
         * 目的地を記憶する。
         */
        memory.beginMovement(
                route.destination(),
                mob.position(),
                now
        );

        boolean started =
                mob.getNavigation().moveTo(
                        route.path(),
                        speed
                );

        if (!started) {

            fail(
                    now,
                    "navigation_start_failed"
            );

            return false;
        }

        /*
         * 目的地と移動方向を保持する。
         */
        lastDestination =
                route.destination();

        escapeDirection =
                horizontalDirection(
                        route.destination().subtract(
                                mob.position()
                        )
                );

        /*
         * 同じ逃走行動の途中で経路が変化しても
         * 開始時刻は更新しない。
         */
        if (escapeStartTime < 0L) {

            escapeStartTime = now;

            progressDistance =
                    nearestDistance;

            progressCheckTime =
                    now + PROGRESS_CHECK_INTERVAL;
        }

        StudentAiDebug.log(
                StudentAiDebug.ESCAPE,

                "[BRAIN-ESCAPE] "

                        + student.getStudentId()

                        + " Origin="
                        + mob.position()

                        + " Destination="
                        + route.destination()

                        + " Direction="
                        + escapeDirection

                        + " Distance="
                        + nearestDistance

                        + " Mode="
                        + (
                        sprint
                                ? StudentMovementMode.SPRINT
                                : StudentMovementMode.RUN
                )
        );

        return true;
    }

    /*
     * 水平方向の単位ベクトルを取得。
     */
    private Vec3 horizontalDirection(
            Vec3 direction
    ) {

        return new Vec3(
                direction.x,
                0.0D,
                direction.z
        ).normalize();
    }

    /*
     * 逃走経路の失敗処理。
     */
    private void fail(
            long now,
            String reason
    ) {

        mob.getNavigation().stop();

        brain.getMemory()
                .markMovementFailure(now);

        routeFailed = true;

        brain.requestReplan();

        nextSearchTime =
                now + FAILURE_WAIT_TICKS;

        movementExecutor.setMovementMode(
                StudentMovementMode.IDLE
        );

        StudentAiDebug.log(
                StudentAiDebug.ESCAPE,

                "[BRAIN-ESCAPE] FAILED "

                        + student.getStudentId()

                        + " Reason="
                        + reason

                        + " Position="
                        + mob.position()

                        + " LastDestination="
                        + lastDestination
        );
    }

    /*
     * 逃走失敗をBrainへ一度だけ通知する。
     */
    public boolean consumeRouteFailure() {

        boolean failed =
                routeFailed;

        routeFailed = false;

        return failed;
    }

    /*
     * 逃走状態を初期化する。
     *
     * NavigationやStudentMemoryの初期化は
     * 呼び出し元で管理する。
     */
    public void resetExecutionState() {

        routeFailed = false;

        lastDestination = null;

        escapeDirection = Vec3.ZERO;

        escapeStartTime = -1L;

        progressCheckTime = 0L;

        progressDistance = 0.0D;

        nextSearchTime = 0L;
    }

    @Nullable
    public Vec3 getLastDestination() {

        return lastDestination;
    }

    public Vec3 getEscapeDirection() {

        return escapeDirection;
    }
}