package com.licht_meilleur.blue_student.ai.terrain.jump;

import com.licht_meilleur.blue_student.ai_archive.movement.terrain.StudentTerrainUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import java.util.ArrayList;
import java.util.List;

public final class StudentJumpSimulator {
    private static final int MAX_SIMULATION_TICKS = 40;
    private static final double COLLISION_EPSILON = 0.00001D;
    private static final double LANDING_TOLERANCE = 0.40D;

    private StudentJumpSimulator() {}

    @Nullable
    public static StudentJumpTrajectory simulate(
            PathfinderMob mob, Vec3 start, Vec3 target,
            Vec3 initialVelocity, StudentJumpProfile profile
    ) {
        Level level = mob.level();
        Vec3 position = start;
        Vec3 velocity = initialVelocity;
        double highestY = start.y;
        AABB box = mob.getBoundingBox().move(start.subtract(mob.position()));
        List<Vec3> points = new ArrayList<>();
        points.add(start);

        for (int tick = 1; tick <= MAX_SIMULATION_TICKS; tick++) {
            // 足元のブロックに実際に入った場合のみ、登攀物理への切替を警戒する。
            // 周辺に梯子があるという理由だけでは軌道を拒否しない。
            if (!usesNormalJumpPhysics(level, position)) return null;

            if (tick > 1) {
                velocity = new Vec3(
                        Math.abs(velocity.x) < 0.003D ? 0.0D : velocity.x,
                        Math.abs(velocity.y) < 0.003D ? 0.0D : velocity.y,
                        Math.abs(velocity.z) < 0.003D ? 0.0D : velocity.z
                );
            }

            AABB sweptBox = box.expandTowards(velocity);
            if (!isSafeSimulationArea(level, sweptBox)) return null;

            // 物理計算は変更しない。実際のVoxelShapeとの衝突を使用する。
            Vec3 resolvedMovement = Entity.collideBoundingBox(
                    mob, velocity, box, level,
                    level.getEntityCollisions(mob, sweptBox)
            );

            boolean horizontalCollision =
                    Math.abs(velocity.x - resolvedMovement.x) > COLLISION_EPSILON
                            || Math.abs(velocity.z - resolvedMovement.z) > COLLISION_EPSILON;
            boolean verticalCollision =
                    Math.abs(velocity.y - resolvedMovement.y) > COLLISION_EPSILON;
            if (horizontalCollision) return null;
            if (verticalCollision && velocity.y > 0.0D) return null;

            position = position.add(resolvedMovement);
            box = box.move(resolvedMovement);
            if (!usesNormalJumpPhysics(level, position)) return null;
            points.add(position);
            highestY = Math.max(highestY, position.y);

            if (verticalCollision && velocity.y < 0.0D) {
                if (!isValidLanding(mob, position, target, box, highestY, profile)) return null;
                return new StudentJumpTrajectory(
                        start, target, initialVelocity, position, points, tick, highestY
                );
            }
            if (position.y < target.y - 1.0D && velocity.y < 0.0D) return null;

            // DiscardFriction中の物理。従来の予測と同じ処理。
            velocity = velocity.add(0.0D, -profile.gravity(), 0.0D);
        }
        return null;
    }

    private static boolean usesNormalJumpPhysics(Level level, Vec3 position) {
        BlockPos feet = BlockPos.containing(position);
        return level.hasChunkAt(feet)
                && !level.isOutsideBuildHeight(feet)
                && !StudentTerrainUtil.isClimbable(level, feet);
    }

    private static boolean isValidLanding(
            PathfinderMob mob, Vec3 position, Vec3 target, AABB box,
            double highestY, StudentJumpProfile profile
    ) {
        double horizontalDistance = Math.hypot(position.x - target.x, position.z - target.z);
        if (horizontalDistance > LANDING_TOLERANCE) return false;
        if (Math.abs(position.y - target.y) > 0.15D) return false;
        if (highestY - position.y > profile.safeFallDistance()) return false;

        Level level = mob.level();
        BlockPos feet = StudentTerrainUtil.feetPos(position);
        BlockPos floor = feet.below();

        // ブロックの占有セルではなく、身体AABBと支持面の衝突形状を確認。
        if (!StudentTerrainUtil.isSafeBlock(level, floor)
                || StudentTerrainUtil.isClimbable(level, floor)
                || !StudentTerrainUtil.hasBodySpace(mob, position)
                || !level.noCollision(mob, box)) return false;
        if (StudentTerrainUtil.isClimbable(level, feet)) return false;

        Vec3 support = Entity.collideBoundingBox(
                mob, new Vec3(0.0D, -0.10D, 0.0D), box, level, List.of()
        );
        return support.y > -0.099D;
    }

    /** 液体、危険、減速、未確認（未ロード）だけを排除。
     * 通常ブロックや部分衝突形状は標準の衝突計算に任せる。 */
    private static boolean isSafeSimulationArea(Level level, AABB box) {
        BlockPos min = BlockPos.containing(box.minX, box.minY - 0.05D, box.minZ);
        BlockPos max = BlockPos.containing(box.maxX, box.maxY, box.maxZ);
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            if (!StudentTerrainUtil.isSafeBlock(level, pos)) return false;
        }
        return true;
    }
}
