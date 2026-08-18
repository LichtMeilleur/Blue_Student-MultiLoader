package com.licht_meilleur.blue_student.fabric.bed;

import com.licht_meilleur.blue_student.BlueStudentMod;
import com.licht_meilleur.blue_student.bed.BedLinkHandler;
import com.licht_meilleur.blue_student.registry.ModBlocks;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Block;

public final class BedLinkEvents {

    private BedLinkEvents() {
    }

    public static void register() {
        UseBlockCallback.EVENT.register(
                (
                        player,
                        level,
                        hand,
                        hitResult
                ) -> {
                    if (!(level
                            instanceof ServerLevel serverLevel)) {
                        return InteractionResult.PASS;
                    }

                    return BedLinkHandler.tryLink(
                            player,
                            serverLevel,
                            hand,
                            hitResult.getBlockPos(),
                            (Block) ModBlocks
                                    .ONLY_BED
                    );
                }
        );
    }
}