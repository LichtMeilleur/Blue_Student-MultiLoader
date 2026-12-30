package com.licht_meilleur.blue_student.ai_archive.movement.terrain;

import com.licht_meilleur.blue_student.ai.vision.spatial.StudentBlockClassifier;
import com.licht_meilleur.blue_student.ai.vision.spatial.StudentBlockFlags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class StudentTerrainUtil {

    private StudentTerrainUtil() {
    }

    public static BlockPos feetPos(
            Vec3 position
    ) {
        return BlockPos.containing(
                position.x,
                position.y + 0.05D,
                position.z
        );
    }

    public static Vec3 centerOf(
            BlockPos feet
    ) {
        return new Vec3(
                feet.getX() + 0.5D,
                feet.getY(),
                feet.getZ() + 0.5D
        );
    }

    public static boolean isClimbable(
            Level level,
            BlockPos pos
    ) {
        return level.getBlockState(pos)
                .is(BlockTags.CLIMBABLE);
    }

    public static boolean isEnterable(
            Level level,
            BlockPos pos
    ) {
        BlockState state = level.getBlockState(pos);

        if (isClimbable(level, pos)) {
            return true;
        }

        return state.getCollisionShape(level, pos).isEmpty()
                && level.getFluidState(pos).isEmpty();
    }

    public static boolean hasHeadRoom(
            Level level,
            BlockPos feet
    ) {
        return isEnterable(level, feet)
                && isEnterable(level, feet.above());
    }

    public static boolean hasSolidFloor(
            Level level,
            BlockPos feet
    ) {

        BlockPos floor = feet.below();

        if (!level.hasChunkAt(floor)
                || level.isOutsideBuildHeight(floor)) {

            return false;
        }

        BlockState state =
                level.getBlockState(floor);

        /*
         * 梯子・ツタ・MOD産の登攀設備は
         * 通常の足場として扱わない。
         */
        if (state.is(BlockTags.CLIMBABLE)) {
            return false;
        }

        /*
         * 液体は通常の足場ではない。
         */
        if (!level.getFluidState(floor).isEmpty()) {
            return false;
        }

        var collisionShape =
                state.getCollisionShape(
                        level,
                        floor
                );

        /*
         * 松明・草・花など。
         */
        if (collisionShape.isEmpty()) {
            return false;
        }

        /*
         * ブロックの中心付近に、
         * 実際に身体を支えられる上面があるか。
         *
         * 側面だけの衝突形状を除外する。
         */
        for (AABB shape : collisionShape.toAabbs()) {

            boolean supportsCenter =
                    shape.minX < 0.5D
                            && shape.maxX > 0.5D
                            && shape.minZ < 0.5D
                            && shape.maxZ > 0.5D;

            boolean correctHeight =
                    Math.abs(shape.maxY - 1.0D)
                            <= 0.001D;

            if (supportsCenter && correctHeight) {
                return true;
            }
        }

        return false;
    }

    public static boolean isStandable(
            Level level,
            BlockPos feet
    ) {
        return hasHeadRoom(level, feet)
                && hasSolidFloor(level, feet);
    }

    public static BlockPos forward(
            BlockPos origin,
            Direction direction,
            int distance
    ) {
        return origin.relative(direction, distance);
    }

    /**
     * 指定した足元位置から見て、
     * 正面に登攀可能ブロックがあるか。
     *
     * ladder / vine など BlockTags.CLIMBABLE を使用。
     */
    public static boolean hasClimbableAhead(
            Level level,
            BlockPos feet,
            Direction direction
    ) {
        BlockPos front = feet.relative(direction);

        /*
         * 正面1列に climbable があるか確認。
         * 低い位置から少し上まで見ておく。
         */
        for (int dy = 0; dy <= 3; dy++) {
            if (isClimbable(level, front.above(dy))) {
                return true;
            }
        }

        return false;
    }

    /*
     * 指定座標に生徒の身体を置いた場合の
     * 衝突範囲を取得する。
     */
    public static AABB bodyBoxAt(
            PathfinderMob mob,
            Vec3 position
    ) {

        return mob.getBoundingBox().move(
                position.subtract(mob.position())
        );
    }

    /*
     * 読み込み済みの安全なブロックか。
     */
    public static boolean isSafeBlock(
            Level level,
            BlockPos pos
    ) {

        if (!level.hasChunkAt(pos)
                || level.isOutsideBuildHeight(pos)) {

            return false;
        }

        short flags =
                StudentBlockClassifier.classify(
                        level, pos
                );

        return StudentBlockFlags.isKnown(flags)

                && !StudentBlockFlags.isDangerous(flags)

                && !StudentBlockFlags.has(
                flags,
                StudentBlockFlags.FLUID
        )

                && !StudentBlockFlags.has(
                flags,
                StudentBlockFlags.SLOWING
        );
    }

    /*
     * ========================================
     * 身体が収まる安全な空間か。
     * ========================================
     *
     * AIRであることではなく、
     * 実際の身体サイズと衝突形状から判断する。
     */
    public static boolean hasBodySpace(
            PathfinderMob mob,
            Vec3 position
    ) {

        Level level = mob.level();

        AABB box = bodyBoxAt(mob, position);

        AABB inner = box.deflate(0.0001D);

        BlockPos min = BlockPos.containing(
                inner.minX,
                inner.minY,
                inner.minZ
        );

        BlockPos max = BlockPos.containing(
                inner.maxX,
                inner.maxY,
                inner.maxZ
        );

        for (BlockPos pos :
                BlockPos.betweenClosed(min, max)) {

            if (!isSafeBlock(level, pos)) {

                return false;
            }
        }

        return level.noCollision(mob, box);
    }

    /*
     * 身体の移動範囲を連続的に確認する。
     *
     * 足場の有無はここでは確認しない。
     * 登攀や空中での退出にも利用可能。
     */
    public static boolean hasClearBodyPath(
            PathfinderMob mob,
            Vec3 from,
            Vec3 to
    ) {

        Vec3 difference = to.subtract(from);

        int samples = Math.max(
                1,
                (int) Math.ceil(
                        difference.length() / 0.1D
                )
        );

        for (int i = 0; i <= samples; i++) {

            double ratio = (double) i / samples;

            Vec3 sample =
                    from.add(difference.scale(ratio));

            if (!hasBodySpace(mob, sample)) {

                return false;
            }
        }

        return true;
    }

    /*
     * 指定位置を足元の支持面が支えているか。
     *
     * 側面にある梯子などを支持面と誤認しない。
     */
    public static boolean hasStableSupport(
            PathfinderMob mob,
            Vec3 position
    ) {

        Level level = mob.level();

        AABB box = bodyBoxAt(mob, position);

        double margin = 0.025D;

        double[] xs = {
                box.minX + margin,
                position.x,
                box.maxX - margin
        };

        double[] zs = {
                box.minZ + margin,
                position.z,
                box.maxZ - margin
        };

        /*
         * 足元の中心と周囲8地点を確認する。
         */
        double supportY = box.minY - 0.025D;

        for (double x : xs) {

            for (double z : zs) {

                BlockPos floor = BlockPos.containing(
                        x,
                        supportY,
                        z
                );

                if (!isSafeBlock(level, floor)) {

                    return false;
                }

                BlockState state =
                        level.getBlockState(floor);

                /*
                 * 梯子・ツタを通常の足場として
                 * 扱わない。
                 */
                if (state.is(BlockTags.CLIMBABLE)) {

                    return false;
                }

                /*
                 * 安定化用の足場は、
                 * 上面が支持可能なものに限定。
                 */
                if (!state.isFaceSturdy(
                        level,
                        floor,
                        Direction.UP
                )) {

                    return false;
                }

                /*
                 * 今回はフルブロックの足場を対象にする。
                 */
                if (!state.isCollisionShapeFullBlock(
                        level,
                        floor
                )) {

                    return false;
                }

                double floorTop =
                        floor.getY() + 1.0D;

                if (Math.abs(
                        box.minY - floorTop
                ) > 0.05D) {

                    return false;
                }
            }
        }

        return true;
    }

    /*
     * 安全に立ち続けられる地点か。
     */
    public static boolean isStableStandingPosition(
            PathfinderMob mob,
            Vec3 position
    ) {

        if (!hasBodySpace(mob, position)) {

            return false;
        }

        if (isClimbable(
                mob.level(),
                feetPos(position)
        )) {

            return false;
        }

        return hasStableSupport(mob, position);
    }

    /*
     * 周囲に安全な足場が何方向あるか。
     *
     * 出口の余裕を評価するために利用する。
     */
    public static int countStableNeighbors(
            PathfinderMob mob,
            Vec3 position
    ) {

        int count = 0;

        for (Direction direction :
                Direction.Plane.HORIZONTAL) {

            Vec3 neighbor = position.add(
                    direction.getStepX(),
                    0.0D,
                    direction.getStepZ()
            );

            if (isStableStandingPosition(
                    mob, neighbor
            ) && hasClearBodyPath(
                    mob,
                    position,
                    neighbor
            )) {

                count++;
            }
        }

        return count;
    }

    /*
     * 身体の一部分でも安全な足場に
     * 支えられているか。
     *
     * 安定化途中専用の判定。
     */
    public static boolean hasPartialSafeSupport(

            PathfinderMob mob,

            Vec3 position

    ) {

        Level level = mob.level();

        AABB box =
                bodyBoxAt(mob, position);

        double[] xs = {

                box.minX + 0.01D,

                position.x,

                box.maxX - 0.01D
        };

        double[] zs = {

                box.minZ + 0.01D,

                position.z,

                box.maxZ - 0.01D
        };

        boolean supported = false;

        for (double x : xs) {

            for (double z : zs) {

                BlockPos floor = BlockPos.containing(

                        x,

                        box.minY - 0.025D,

                        z
                );

                if (!isSafeBlock(level, floor)) {

                    return false;
                }

                BlockState state =
                        level.getBlockState(floor);

                if (state.is(BlockTags.CLIMBABLE)) {

                    continue;
                }

                if (!state.isCollisionShapeFullBlock(
                        level, floor
                )) {

                    continue;
                }

                if (Math.abs(

                        box.minY

                                - (floor.getY() + 1.0D)

                ) <= 0.05D) {

                    supported = true;
                }
            }
        }

        return supported;
    }
}