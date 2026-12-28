package com.licht_meilleur.blue_student.ai_archive.combat.tactical;

import com.licht_meilleur.blue_student.ai_archive.core.StudentPerception;
import com.licht_meilleur.blue_student.weapon.WeaponSpec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class StudentCombatPointManager {

    /*
     * 最短・最長の射撃地点滞在時間。
     *
     * 遮蔽物のない場所で使用。
     */
    private static final long MIN_STAY_TICKS = 25L;

    private static final long MAX_STAY_TICKS = 100L;

    /*
     * 被弾後に位置変更を許可する時間。
     */
    private static final long DAMAGE_MIN_STAY = 8L;

    /*
     * 移動先が見つからなかった場合の
     * 再探索間隔。
     */
    private static final long RETRY_INTERVAL = 40L;

    /*
     * 過去に使用した地点の記憶時間。
     */
    private static final long VISITED_TTL = 120L;

    private static final long DANGEROUS_TTL = 240L;

    /*
     * 遮蔽物評価の更新間隔。
     */
    private static final long COVER_CHECK_INTERVAL = 10L;

    private static final int MAX_HISTORY_SIZE = 64;

    @Nullable
    private StudentCombatPoint currentPoint;

    @Nullable
    private UUID targetId;

    private float previousHealth;

    private boolean healthInitialized;

    private long nextCoverCheck;

    private long nextRetryTime;

    private boolean relocationRequested;

    /*
     * 以前の射撃地点。
     */
    private final Map<BlockPos, Long> visitedPositions =
            new HashMap<>();

    /*
     * 被弾した射撃地点。
     */
    private final Map<BlockPos, Long> dangerousPositions =
            new HashMap<>();

    private boolean stableFiringPoints;

    public void setStableFiringPoints(boolean enabled) {

        this.stableFiringPoints = enabled;
    }

    public void update(
            PathfinderMob mob,
            StudentPerception perception,
            boolean moving
    ) {

        long now =
                perception.gameTime();

        visitedPositions.entrySet().removeIf(
                entry -> entry.getValue() <= now
        );

        dangerousPositions.entrySet().removeIf(
                entry -> entry.getValue() <= now
        );

        if (!perception.hasTarget()) {

            resetCurrentPoint();

            return;
        }

        UUID nextTargetId =
                perception.target().getUUID();

        /*
         * 戦闘対象が変わった場合。
         */
        if (!nextTargetId.equals(targetId)) {

            targetId = nextTargetId;

            currentPoint = null;

            relocationRequested = false;

            healthInitialized = false;

            nextRetryTime = 0L;

            nextCoverCheck = 0L;
        }

        /*
         * 被ダメージを検出。
         */
        float health = mob.getHealth();

        float damage = healthInitialized
                ? Math.max(
                0.0F,
                previousHealth - health
        )
                : 0.0F;

        previousHealth = health;

        healthInitialized = true;

        /*
         * 移動中は新しい射撃地点を生成しない。
         */
        if (moving) {
            return;
        }

        /*
         * 初回、または回避Goalなどによって
         * 射撃地点から大きく移動した場合。
         */
        if (currentPoint == null) {

            arrive(
                    mob,
                    perception
            );

        } else if (
                mob.position().distanceToSqr(
                        currentPoint.getPosition()
                ) > 1.5D * 1.5D
        ) {

            arrive(
                    mob,
                    perception
            );
        }

        if (currentPoint == null) {
            return;
        }

        if (damage > 0.0F) {

            currentPoint.recordDamage(damage);

            remember(
                    dangerousPositions,
                    BlockPos.containing(
                            currentPoint.getPosition()
                    ),
                    now + DANGEROUS_TTL
            );
        }

        /*
         * 敵が移動することで、
         * 遮蔽物が有効でなくなることもある。
         */
        if (now >= nextCoverCheck) {

            currentPoint.setHasCover(
                    StudentCoverEvaluator.hasUsefulCover(
                            mob,
                            perception.target()
                    )
            );

            nextCoverCheck =
                    now + COVER_CHECK_INTERVAL;
        }
    }

    public boolean shouldRelocate(
            StudentPerception perception,
            WeaponSpec spec
    ) {

        long now =
                perception.gameTime();

        if (now < nextRetryTime) {
            return false;
        }

        if (!perception.hasTarget()) {
            return false;
        }

        if (relocationRequested) {
            return true;
        }

        if (currentPoint == null) {
            return false;
        }

        long stay =
                currentPoint.getStayTicks(now);


        /*
         * 新Brain方式では、
         * 安全な射撃地点を積極的に維持する。
         */
        if (stableFiringPoints) {

            if (perception.explosionDanger()) {

                return true;
            }

            if (perception.immediateDanger()

                    && stay >= DAMAGE_MIN_STAY) {

                return true;
            }

            /*
             * 遠距離攻撃を受けている場合は、
             * 遮蔽物や別の射撃地点を検討する。
             */
            if (perception.recentlyHurt()

                    && perception.enemyIntent().targetingSelf

                    && perception.enemyIntent().rangedThreat >= 0.60D

                    && stay >= MIN_STAY_TICKS) {

                return true;
            }

            /*
             * 射撃回数・滞在時間だけでは
             * 移動しない。
             */
            return false;
        }

        /*
         * 1. 緊急事態。
         */
        if (perception.explosionDanger()) {
            return true;
        }

        /*
         * 2. 被弾した位置から移動。
         *
         * 遮蔽物の有無にかかわらず適用。
         */
        if (currentPoint.hasReceivedDamage()
                && stay >= DAMAGE_MIN_STAY) {

            return true;
        }

        /*
         * 3. 敵が危険な距離まで接近。
         */
        if (perception.immediateDanger()
                && stay >= DAMAGE_MIN_STAY) {

            return true;
        }

        /*
         * 4. 有効な遮蔽物があり、
         * 被弾していないなら地点を維持する。
         */
        if (currentPoint.hasCover()
                && perception.canAttack()) {

            return false;
        }

        /*
         * 短時間での移動の繰り返しを防止。
         */
        if (stay < MIN_STAY_TICKS) {
            return false;
        }

        int requiredAttacks =
                getRequiredAttacks(
                        perception,
                        spec
                );

        /*
         * 5. 一定回数の射撃を終えた。
         */
        if (currentPoint.getAttackCount()
                >= requiredAttacks) {

            return true;
        }

        /*
         * 6. リロード時間を利用して移動。
         *
         * 到着直後のリロードでは移動しない。
         */
        if ((perception.reloading()
                || perception.needsReload())
                && currentPoint.getAttackCount() > 0) {

            return true;
        }

        /*
         * 7. 遮蔽物のない場所に
         * 長時間留まっている。
         */
        return stay >= Math.max(
                MAX_STAY_TICKS,
                (long) spec.cooldownTicks
                        * requiredAttacks
        );
    }

    private int getRequiredAttacks(
            StudentPerception perception,
            WeaponSpec spec
    ) {

        /*
         * 武器の射撃速度が遅い場合は
         * 少ない回数で地点を更新する。
         */
        int attacks = switch (perception.role()) {

            case FRONTLINE -> 6;

            case MIDLINE -> 8;

            case BACKLINE -> 3;

            case SUPPORT -> 4;
        };

        if (spec.cooldownTicks >= 30) {

            attacks = Math.min(attacks, 2);

        } else if (spec.cooldownTicks >= 15) {

            attacks = Math.min(attacks, 4);

        } else if (spec.cooldownTicks <= 4
                && perception.role()
                == com.licht_meilleur.blue_student
                .student.StudentTacticalRole.MIDLINE) {

            attacks = 12;
        }

        return attacks;
    }

    public void requestRelocation() {

        relocationRequested = true;
    }

    public void recordAttackRequest() {

        if (currentPoint == null
                || relocationRequested) {

            return;
        }

        currentPoint.recordAttack();
    }

    /*
     * 新しい射撃地点へ到着。
     */
    public void arrive(
            PathfinderMob mob,
            StudentPerception perception
    ) {

        long now =
                perception.gameTime();

        rememberCurrentPoint(now);

        boolean cover =
                perception.hasTarget()
                        && StudentCoverEvaluator.hasUsefulCover(
                        mob,
                        perception.target()
                );

        currentPoint =
                new StudentCombatPoint(
                        mob.position(),
                        now,
                        cover
                );

        relocationRequested = false;

        nextCoverCheck =
                now + COVER_CHECK_INTERVAL;

        nextRetryTime = 0L;
    }

    /*
     * 経路探索に失敗した場合。
     *
     * 現在地を維持したまま再探索まで待つ。
     */
    public void onMovementFailed(long now) {

        relocationRequested = false;

        nextRetryTime =
                now + RETRY_INTERVAL;
    }

    public boolean isWaitingForRetry(long now) {

        return now < nextRetryTime;
    }

    private void rememberCurrentPoint(long now) {

        if (currentPoint == null) {
            return;
        }

        BlockPos position =
                BlockPos.containing(
                        currentPoint.getPosition()
                );

        remember(
                visitedPositions,
                position,
                now + VISITED_TTL
        );

        if (currentPoint.hasReceivedDamage()) {

            remember(
                    dangerousPositions,
                    position,
                    now + DANGEROUS_TTL
            );
        }
    }

    private void remember(
            Map<BlockPos, Long> map,
            BlockPos position,
            long expires
    ) {

        if (map.size() >= MAX_HISTORY_SIZE) {

            map.entrySet()
                    .stream()
                    .min(Map.Entry.comparingByValue())
                    .ifPresent(
                            entry -> map.remove(
                                    entry.getKey()
                            )
                    );
        }

        map.put(
                position.immutable(),
                expires
        );
    }

    /*
     * 完全に同じブロックだけでなく、
     * 周辺の地点も減点対象にする。
     */
    public double getPositionPenalty(
            Vec3 candidate,
            long now
    ) {

        double penalty = 0.0D;

        for (var entry : visitedPositions.entrySet()) {

            if (entry.getValue() <= now) {
                continue;
            }

            Vec3 previous =
                    Vec3.atBottomCenterOf(
                            entry.getKey()
                    );

            if (candidate.distanceToSqr(previous)
                    <= 2.5D * 2.5D) {

                penalty = Math.max(
                        penalty,
                        15.0D
                );
            }
        }

        for (var entry : dangerousPositions.entrySet()) {

            if (entry.getValue() <= now) {
                continue;
            }

            Vec3 previous =
                    Vec3.atBottomCenterOf(
                            entry.getKey()
                    );

            if (candidate.distanceToSqr(previous)
                    <= 3.0D * 3.0D) {

                penalty = Math.max(
                        penalty,
                        30.0D
                );
            }
        }

        return penalty;
    }

    public void resetCurrentPoint() {

        currentPoint = null;

        targetId = null;

        healthInitialized = false;

        relocationRequested = false;

        nextRetryTime = 0L;
    }

    @Nullable
    public StudentCombatPoint getCurrentPoint() {
        return currentPoint;
    }

    public void interruptMovement() {

        relocationRequested = false;
    }
}