package com.licht_meilleur.blue_student.ai_archive.combat.tactical;

import com.licht_meilleur.blue_student.ai_archive.combat.StudentCombatArea;
import com.licht_meilleur.blue_student.ai_archive.core.StudentMemory;
import com.licht_meilleur.blue_student.student.IStudentEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class StudentCombatMovement {

    /*
     * 1回の探索で行う経路検索の上限。
     */
    private static final int MAX_PATH_CHECKS = 10;

    private static final double[] SEARCH_RADII = {

            2.0D,

            4.0D,

            6.0D,

            8.0D,

            10.0D
    };

    private static final double[] RETREAT_SEARCH_RADII = {

            6.0D,

            8.0D,

            10.0D,

            12.0D,

            15.0D
    };

    private static final double RETREAT_EXTRA_DISTANCE =
            5.0D;

    private StudentCombatMovement() {
    }

    public record MoveCandidate(
            Vec3 position,
            Path path,
            double score
    ) {
    }

    private record PositionCandidate(
            BlockPos block,
            Vec3 position,
            double score
    ) {
    }

    /*
     * 既存コードとの互換性を維持。
     */
    @Nullable
    public static MoveCandidate findCombatPosition(
            PathfinderMob mob,
            IStudentEntity student,
            LivingEntity target,
            StudentCombatIntent intent,
            double weaponRange

    ) {

        return findCombatPosition(
                mob,
                student,
                target,
                intent,
                weaponRange,
                new StudentMemory()
        );
    }

    @Nullable
    public static MoveCandidate findCombatPosition(
            PathfinderMob mob,
            IStudentEntity student,
            LivingEntity target,
            StudentCombatIntent intent,
            double weaponRange,
            StudentMemory memory
    ) {

        return findCombatPosition(
                mob,
                student,
                target,
                intent,
                weaponRange,
                memory,
                null
        );
    }

    @Nullable
    public static MoveCandidate findCombatPosition(
            PathfinderMob mob,
            IStudentEntity student,
            LivingEntity target,
            StudentCombatIntent intent,
            double weaponRange,
            StudentMemory memory,
            @Nullable StudentCombatPointManager pointManager
    ) {

        long now =
                mob.level().getGameTime();

        Vec3 origin =
                mob.position();

        Vec3 away = origin.subtract(
                target.position()
        );

        away = new Vec3(
                away.x,
                0.0D,
                away.z
        );

        if (away.lengthSqr() < 1.0E-6D) {

            away = new Vec3(0, 0, 1);
        }

        away = away.normalize();

        Vec3 right = new Vec3(
                -away.z,
                0.0D,
                away.x
        );

        List<PositionCandidate> candidates =
                new ArrayList<>();

        Set<BlockPos> checked =
                new HashSet<>();

        double currentDistance =
                mob.distanceTo(target);

        boolean currentCanShoot =
                currentDistance <= weaponRange
                        && mob.hasLineOfSight(target);

        /*
         * 16方向の候補を調べる。
         */
        for (int directionIndex = 0;
             directionIndex < 16;
             directionIndex++) {

            double angle =
                    Math.PI * 2.0D
                            * directionIndex
                            / 16.0D;

            Vec3 direction =
                    away.scale(Math.cos(angle))
                            .add(
                                    right.scale(
                                            Math.sin(angle)
                                    )
                            );



            double[] searchRadii =
                    intent == StudentCombatIntent.RETREAT
                            ? RETREAT_SEARCH_RADII
                            : SEARCH_RADII;

            for (double radius : searchRadii) {


                if (intent == StudentCombatIntent.REPOSITION
                        && (radius < 4.0D || radius > 8.0D)) {

                    continue;
                }
                /*
                 * 通常の横移動や後退は
                 * 必要以上に遠くまで移動しない。
                 */
                if (intent == StudentCombatIntent.STRAFE
                        && radius > 4.0D) {

                    continue;
                }

                if (intent == StudentCombatIntent.RETREAT
                        && radius > 7.0D) {

                    continue;
                }

                Vec3 desired =
                        origin.add(
                                direction.scale(radius)
                        );

                desired =
                        StudentCombatArea.clampMovePosition(
                                student,
                                desired
                        );

                BlockPos base =
                        BlockPos.containing(desired);

                for (int dy : new int[]{0, 1, -1}) {

                    BlockPos feet =
                            base.offset(
                                    0,
                                    dy,
                                    0
                            );

                    if (!checked.add(feet)) {
                        continue;
                    }

                    /*
                     * 過去に失敗した地点を除外。
                     */
                    if (memory.isFailedPosition(
                            feet,
                            now
                    )) {

                        continue;
                    }

                    if (!isSafePosition(mob, feet)) {
                        continue;
                    }

                    Vec3 candidate =
                            Vec3.atBottomCenterOf(feet);

                    Vec3 clamped =
                            StudentCombatArea.clampMovePosition(
                                    student,
                                    candidate
                            );

                    if (candidate.distanceToSqr(
                            clamped
                    ) > 0.01D) {

                        continue;
                    }

                    double moveDistance =
                            candidate.distanceTo(origin);

                    if (moveDistance < 1.0D) {
                        continue;
                    }

                    double enemyDistance =
                            candidate.distanceTo(
                                    target.position()
                            );

                    boolean canShoot =
                            enemyDistance <= weaponRange
                                    && hasFiringLine(
                                    mob,
                                    candidate,
                                    target
                            );

                    double gain =
                            enemyDistance
                                    - currentDistance;

                    Vec3 actualDirection =
                            candidate.subtract(origin);

                    actualDirection = new Vec3(
                            actualDirection.x,
                            0.0D,
                            actualDirection.z
                    ).normalize();

                    double alignment =
                            actualDirection.dot(away);

                    double score;

                    switch (intent) {

                        case APPROACH -> {

                            /*
                             * 射線を確保できる地点なら、
                             * 敵に近づかなくても候補にする。
                             */
                            if (!canShoot
                                    && gain >= -0.4D) {

                                continue;
                            }

                            score = -gain * 1.4D;
                        }

                        case RETREAT -> {

                            /*
                             * 少なくとも敵との距離が広がること。
                             */
                            if (gain < 1.0D) {

                                continue;
                            }

                            /*
                             * 退避先で確保したい距離。
                             *
                             * 基準5ブロック + 余剰5ブロック。
                             */
                            double desiredDistance =
                                    5.0D + RETREAT_EXTRA_DISTANCE;

                            /*
                             * 現在の距離より離れる地点を評価。
                             */
                            score = gain * 2.5D;

                            /*
                             * 十分な距離を確保できる地点を優先。
                             */
                            if (enemyDistance >= desiredDistance) {

                                score += 15.0D;

                            } else {

                                double shortage =
                                        desiredDistance - enemyDistance;

                                score -= shortage * 2.0D;
                            }

                            /*
                             * 敵の正面方向から遠ざかる地点。
                             */
                            score += Math.max(
                                    0.0D,
                                    alignment
                            ) * 5.0D;
                        }

                        case STRAFE -> {

                            if (!canShoot) {
                                continue;
                            }

                            /*
                             * 横方向への移動を優先。
                             */
                            if (Math.abs(alignment) > 0.65D) {
                                continue;
                            }

                            score =
                                    (1.0D
                                            - Math.abs(alignment))
                                            * 5.0D;

                            score -= Math.abs(gain);
                        }

                        case REPOSITION -> {

                            /*
                             * 新しい地点でも射撃できること。
                             */
                            if (!canShoot) {
                                continue;
                            }

                            /*
                             * 同じ地点の微調整ではなく、
                             * 明確に位置を変更する。
                             */
                            if (moveDistance < 3.0D) {
                                continue;
                            }

                            /*
                             * 敵の至近距離へ自ら移動するのを防止。
                             *
                             * 現在すでに近距離の場合には、
                             * 横方向への移動も許可する。
                             */
                            double minimumSafeDistance =
                                    Math.min(
                                            3.0D,
                                            currentDistance
                                    );

                            if (enemyDistance < minimumSafeDistance) {
                                continue;
                            }

                            /*
                             * 基礎評価。
                             */
                            score = 15.0D;

                            /*
                             * 敵に対して横方向へ移動する
                             * 地点を少し高く評価。
                             *
                             * 後退だけを繰り返さないようにする。
                             */
                            score += (
                                    1.0D - Math.abs(alignment)
                            ) * 8.0D;

                            /*
                             * 敵に近づきすぎる場合のみ減点。
                             */
                            if (gain < 0.0D) {

                                score -= Math.abs(gain) * 1.2D;
                            }

                            /*
                             * 新しい地点で利用可能な
                             * 遮蔽物を評価する。
                             */
                            StudentCoverEvaluator.CoverResult cover =
                                    StudentCoverEvaluator.evaluate(
                                            mob,
                                            target,
                                            candidate
                                    );

                            if (cover.isUsefulFiringCover()) {

                                score += 12.0D;

                                score += cover.score() * 10.0D;
                            }
                        }

                        default -> {

                            continue;
                        }
                    }

                    /*
                     * 射撃可能な位置を優先。
                     */
                    if (canShoot) {

                        score += 12.0D;
                    }

                    /*
                     * 近くにある有効な位置を優先。
                     */
                    score -= moveDistance * 0.65D;

                    /*
                     * 同じ場所への往復を抑制する。
                     */
                    if (memory.isRecentPosition(
                            feet,
                            now
                    )) {

                        score -= 8.0D;
                    }

                    /*
                     * 以前の射撃地点や被弾地点を減点。
                     */
                    if (pointManager != null) {

                        score -= pointManager.getPositionPenalty(
                                candidate,
                                now
                        );
                    }

                    candidates.add(
                            new PositionCandidate(
                                    feet.immutable(),
                                    candidate,
                                    score
                            )
                    );
                }
            }
        }

        /*
         * 点数の高い候補から経路探索。
         */
        candidates.sort(
                Comparator.comparingDouble(
                        PositionCandidate::score
                ).reversed()
        );

        int attempts = 0;

        for (PositionCandidate candidate : candidates) {

            if (attempts++ >= MAX_PATH_CHECKS) {
                break;
            }

            Path path =
                    mob.getNavigation()
                            .createPath(
                                    candidate.block(),
                                    0
                            );

            /*
             * 部分的な経路しか見つからない場合も
             * 到達失敗として扱う。
             */
            if (path == null
                    || !path.canReach()) {

                memory.rememberFailedPosition(
                        candidate.block(),
                        now
                );

                continue;
            }

            return new MoveCandidate(
                    candidate.position(),
                    path,
                    candidate.score()
            );
        }

        return null;
    }

    public static boolean hasFiringLine(
            PathfinderMob mob,
            Vec3 feet,
            LivingEntity target
    ) {

        Vec3 from = feet.add(
                0.0D,
                mob.getEyeHeight(),
                0.0D
        );

        HitResult hit = mob.level().clip(
                new ClipContext(
                        from,
                        target.getEyePosition(),
                        ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE,
                        mob
                )
        );

        return hit.getType()
                == HitResult.Type.MISS;
    }

    public static boolean isSafePosition(
            PathfinderMob mob,
            BlockPos feet
    ) {

        var level = mob.level();

        BlockPos head = feet.above();

        BlockPos floor = feet.below();

        if (!level.hasChunkAt(feet)) {
            return false;
        }

        if (!level.getBlockState(feet)
                .getCollisionShape(level, feet)
                .isEmpty()) {

            return false;
        }

        if (!level.getBlockState(head)
                .getCollisionShape(level, head)
                .isEmpty()) {

            return false;
        }

        if (level.getBlockState(floor)
                .getCollisionShape(level, floor)
                .isEmpty()) {

            return false;
        }

        if (!level.getFluidState(feet).isEmpty()
                || !level.getFluidState(head).isEmpty()
                || !level.getFluidState(floor).isEmpty()) {

            return false;
        }

        var floorState =
                level.getBlockState(floor);

        if (floorState.is(Blocks.MAGMA_BLOCK)
                || floorState.is(Blocks.CAMPFIRE)
                || floorState.is(Blocks.SOUL_CAMPFIRE)
                || floorState.is(Blocks.CACTUS)) {

            return false;
        }

        /*
         * 生徒の体全体が収まるか確認。
         */
        Vec3 destination =
                Vec3.atBottomCenterOf(feet);

        Vec3 offset =
                destination.subtract(
                        mob.position()
                );

        return level.noCollision(
                mob,
                mob.getBoundingBox().move(
                        offset.x,
                        offset.y,
                        offset.z
                )
        );
    }
}