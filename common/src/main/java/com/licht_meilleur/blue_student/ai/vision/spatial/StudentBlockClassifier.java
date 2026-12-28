package com.licht_meilleur.blue_student.ai.vision.spatial;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;

public final class StudentBlockClassifier {

    private StudentBlockClassifier() {
    }

    public static short classify(
            Level level,
            BlockPos pos
    ) {

        /*
         * 未ロードのチャンクは認識しない。
         */
        if (!level.hasChunkAt(pos)
                || level.isOutsideBuildHeight(pos)) {

            return StudentBlockFlags.UNKNOWN;
        }

        BlockState state =
                level.getBlockState(pos);

        short flags =
                StudentBlockFlags.KNOWN;

        /*
         * AIRはここで処理を終了する。
         */
        if (state.isAir()) {

            return (short) (
                    flags | StudentBlockFlags.AIR
            );
        }

        /*
         * 身体との衝突判定。
         */
        var collisionShape =
                state.getCollisionShape(
                        level,
                        pos
                );

        boolean collidable =
                !collisionShape.isEmpty();

        if (collidable) {

            flags |= StudentBlockFlags.COLLIDABLE;

            if (!state.isCollisionShapeFullBlock(
                    level,
                    pos
            )) {

                flags |= StudentBlockFlags.PARTIAL_SHAPE;
            }
        }

        /*
         * 足場候補。
         *
         * 実際に立てるかは後の足場分析で確認する。
         */
        if (state.isFaceSturdy(
                level,
                pos,
                Direction.UP
        )) {

            flags |= StudentBlockFlags.SUPPORT;
        }

        /*
         * 視界を完全に遮るブロック。
         *
         * ガラスなどは衝突するが、
         * 原則として視覚を遮らない。
         */
        if (state.isSolidRender()) {

            flags |= StudentBlockFlags.OCCLUDER;
        }

        /*
         * はしご・ツタ。
         */
        if (state.is(BlockTags.CLIMBABLE)) {

            flags |= StudentBlockFlags.CLIMBABLE;
        }

        /*
         * 階段。
         *
         * 通常の登攀ブロックとは区別する。
         */
        if (state.getBlock() instanceof StairBlock) {

            flags |= StudentBlockFlags.STAIR;
        }

        /*
         * レール。
         *
         * 将来的な交通設備の認識に利用。
         */
        if (state.getBlock() instanceof BaseRailBlock) {

            flags |= StudentBlockFlags.RAIL;
        }

        /*
         * 液体。
         */
        /*
         * 液体の機能別分類。
         */
        var fluidState = state.getFluidState();

        if (!fluidState.isEmpty()) {

            flags |= StudentBlockFlags.FLUID;

            if (fluidState.is(FluidTags.LAVA)) {

                flags |= StudentBlockFlags.DANGEROUS_FLUID;

                flags |= StudentBlockFlags.DANGEROUS;

            } else if (fluidState.is(FluidTags.WATER)) {

                flags |= StudentBlockFlags.SWIMMABLE_FLUID;
            }
        }

        /*
         * ダメージの危険があるブロック。
         */
        if (isDangerous(state)) {

            flags |= StudentBlockFlags.DANGEROUS;
        }

        /*
         * 移動速度を低下させるブロック。
         */
        if (isSlowing(state)) {

            flags |= StudentBlockFlags.SLOWING;
        }

        /*
         * 操作できるブロック。
         */
        if (state.getBlock() instanceof DoorBlock

                || state.getBlock()
                instanceof TrapDoorBlock

                || state.getBlock()
                instanceof FenceGateBlock) {

            flags |= StudentBlockFlags.INTERACTIVE;
        }

        return flags;
    }

    private static boolean isDangerous(
            BlockState state
    ) {

        return state.getFluidState()
                .is(FluidTags.LAVA)

                || state.is(Blocks.FIRE)

                || state.is(Blocks.SOUL_FIRE)

                || state.is(Blocks.CACTUS)

                || state.is(Blocks.MAGMA_BLOCK)

                || state.is(Blocks.CAMPFIRE)

                || state.is(Blocks.SOUL_CAMPFIRE)

                || state.is(Blocks.SWEET_BERRY_BUSH)

                || state.is(Blocks.POWDER_SNOW)

                || state.is(Blocks.WITHER_ROSE)

                || state.is(Blocks.POINTED_DRIPSTONE);
    }

    private static boolean isSlowing(
            BlockState state
    ) {

        return state.is(Blocks.COBWEB)

                || state.is(Blocks.SOUL_SAND)

                || state.is(Blocks.HONEY_BLOCK)

                || state.is(Blocks.POWDER_SNOW)

                || state.is(Blocks.SWEET_BERRY_BUSH);
    }
}