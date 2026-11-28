package com.licht_meilleur.blue_student.item;

import com.licht_meilleur.blue_student.command.TransceiverCommandManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class TransceiverItem extends Item {

    public static final double COMMAND_RANGE = 64.0D;

    public TransceiverItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {

        if (context.getPlayer()
                instanceof ServerPlayer serverPlayer) {

            BlockPos targetPosition =
                    context.getClickedPos()
                            .relative(
                                    context.getClickedFace()
                            );

            TransceiverCommandManager.setCommandTarget(
                    serverPlayer,
                    context.getItemInHand(),
                    targetPosition
            );
        }

        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult use(
            Level level,
            Player player,
            InteractionHand hand
    ) {
        if (player instanceof ServerPlayer serverPlayer) {

            Vec3 start = player.getEyePosition();

            Vec3 end = start.add(
                    player.getLookAngle()
                            .scale(COMMAND_RANGE)
            );

            BlockHitResult hit = level.clip(
                    new ClipContext(
                            start,
                            end,
                            ClipContext.Block.OUTLINE,
                            ClipContext.Fluid.NONE,
                            player
                    )
            );

            if (hit.getType() == HitResult.Type.BLOCK) {

                BlockPos targetPosition =
                        hit.getBlockPos()
                                .relative(hit.getDirection());

                TransceiverCommandManager.setCommandTarget(
                        serverPlayer,
                        player.getItemInHand(hand),
                        targetPosition
                );
            }
        }

        return InteractionResult.SUCCESS;
    }
}