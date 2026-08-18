package com.licht_meilleur.blue_student.bed;

import com.licht_meilleur.blue_student.block.OnlyBedBlock;
import com.licht_meilleur.blue_student.state.StudentWorldState;
import com.licht_meilleur.blue_student.student.StudentId;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BedItem;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;

public final class BedLinkHandler {

    private BedLinkHandler() {
    }

    public static InteractionResult tryLink(
            Player player,
            ServerLevel level,
            InteractionHand hand,
            BlockPos clickedPos,
            Block onlyBedBlock
    ) {
        if (!player.isCrouching()) {
            return InteractionResult.PASS;
        }

        /*
         * ベッドを手に持っている場合は通常の設置操作を優先する。
         * WHITE_BED限定ではなく、全色のベッドを対象にする。
         */
        if (player.getItemInHand(hand).getItem()
                instanceof BedItem) {
            return InteractionResult.PASS;
        }

        BlockState clickedState =
                level.getBlockState(clickedPos);

        if (!(clickedState.getBlock()
                instanceof BedBlock)) {
            return InteractionResult.PASS;
        }

        /*
         * すでに変換済みのOnlyBedを
         * 再びリンク対象として扱わない。
         */
        if (clickedState.getBlock()
                == onlyBedBlock) {
            return InteractionResult.PASS;
        }

        StudentId linking =
                BedLinkManager.getLinking(
                        player.getUUID()
                );

        if (linking == null) {
            return InteractionResult.PASS;
        }

        Direction facing =
                clickedState.getValue(
                        BedBlock.FACING
                );

        BedPart clickedPart =
                clickedState.getValue(
                        BedBlock.PART
                );

        /*
         * 保存位置は常にFOOT側へ統一する。
         */
        BlockPos footPos =
                clickedPart == BedPart.FOOT
                        ? clickedPos
                        : clickedPos.relative(
                        facing.getOpposite()
                );

        BlockPos headPos =
                footPos.relative(facing);

        if (!isCompleteBed(
                level,
                footPos,
                headPos,
                facing,
                onlyBedBlock
        )) {
            player.sendSystemMessage(
                    Component.literal(
                            "The bed is incomplete and cannot be linked."
                    )
            );

            return InteractionResult.FAIL;
        }

        removePreviousBed(
                level,
                player,
                linking,
                onlyBedBlock,
                footPos
        );

        int removeFlags =
                Block.UPDATE_ALL
                        | Block.UPDATE_SUPPRESS_DROPS;

        /*
         * 元のベッドをドロップなしで削除。
         */
        level.setBlock(
                headPos,
                Blocks.AIR.defaultBlockState(),
                removeFlags
        );

        level.setBlock(
                footPos,
                Blocks.AIR.defaultBlockState(),
                removeFlags
        );

        BlockState footState =
                onlyBedBlock
                        .defaultBlockState()
                        .setValue(
                                OnlyBedBlock.FACING,
                                facing
                        )
                        .setValue(
                                OnlyBedBlock.PART,
                                BedPart.FOOT
                        )
                        .setValue(
                                OnlyBedBlock.STUDENT,
                                linking
                        );

        BlockState headState =
                footState.setValue(
                        OnlyBedBlock.PART,
                        BedPart.HEAD
                );

        level.setBlock(
                footPos,
                footState,
                Block.UPDATE_ALL
        );

        level.setBlock(
                headPos,
                headState,
                Block.UPDATE_ALL
        );

        BedLinkManager.setBedPosAndPersist(
                level,
                player.getUUID(),
                linking,
                footPos
        );

        BedLinkManager.clearLinking(
                player.getUUID()
        );

        player.sendSystemMessage(
                Component.literal(
                        "Linked bed -> "
                                + linking.asString()
                )
        );

        return InteractionResult.SUCCESS;
    }

    private static boolean isCompleteBed(
            ServerLevel level,
            BlockPos footPos,
            BlockPos headPos,
            Direction facing,
            Block onlyBedBlock
    ) {
        BlockState footState =
                level.getBlockState(footPos);

        BlockState headState =
                level.getBlockState(headPos);

        if (!(footState.getBlock()
                instanceof BedBlock)
                || !(headState.getBlock()
                instanceof BedBlock)) {
            return false;
        }

        if (footState.getBlock() == onlyBedBlock
                || headState.getBlock() == onlyBedBlock) {
            return false;
        }

        return footState.getValue(BedBlock.PART)
                == BedPart.FOOT
                && headState.getValue(BedBlock.PART)
                == BedPart.HEAD
                && footState.getValue(BedBlock.FACING)
                == facing
                && headState.getValue(BedBlock.FACING)
                == facing;
    }

    private static void removePreviousBed(
            ServerLevel level,
            Player player,
            StudentId studentId,
            Block onlyBedBlock,
            BlockPos newFootPos
    ) {
        BlockPos oldFootPos =
                StudentWorldState
                        .get(level.getServer())
                        .getBed(studentId);

        if (oldFootPos == null) {
            oldFootPos =
                    BedLinkManager.getBedPos(
                            player.getUUID(),
                            studentId
                    );
        }

        if (oldFootPos == null
                || oldFootPos.equals(newFootPos)) {
            return;
        }

        BlockState oldFootState =
                level.getBlockState(oldFootPos);

        if (oldFootState.getBlock()
                != onlyBedBlock
                || !oldFootState.hasProperty(
                OnlyBedBlock.FACING
        )) {
            return;
        }

        Direction oldFacing =
                oldFootState.getValue(
                        OnlyBedBlock.FACING
                );

        BlockPos oldHeadPos =
                oldFootPos.relative(oldFacing);

        int removeFlags =
                Block.UPDATE_ALL
                        | Block.UPDATE_SUPPRESS_DROPS;

        /*
         * HEADから削除する。
         */
        if (level.getBlockState(oldHeadPos)
                .getBlock() == onlyBedBlock) {
            level.setBlock(
                    oldHeadPos,
                    Blocks.AIR.defaultBlockState(),
                    removeFlags
            );
        }

        if (level.getBlockState(oldFootPos)
                .getBlock() == onlyBedBlock) {
            level.setBlock(
                    oldFootPos,
                    Blocks.AIR.defaultBlockState(),
                    removeFlags
            );
        }
    }
}