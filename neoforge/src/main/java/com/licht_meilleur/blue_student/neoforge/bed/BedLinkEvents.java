package com.licht_meilleur.blue_student.neoforge.bed;

import com.licht_meilleur.blue_student.bed.BedLinkHandler;
import com.licht_meilleur.blue_student.neoforge.NeoForgeBlueStudentMod;
import com.licht_meilleur.blue_student.neoforge.registry.NeoForgeModBlocks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

public final class BedLinkEvents {

    private BedLinkEvents() {
    }

    @SubscribeEvent
    public static void onRightClickBlock(
            PlayerInteractEvent.RightClickBlock event
    ) {
        if (!(event.getLevel()
                instanceof ServerLevel serverLevel)) {
            return;
        }

        InteractionResult result =
                BedLinkHandler.tryLink(
                        event.getEntity(),
                        serverLevel,
                        event.getHand(),
                        event.getPos(),
                        NeoForgeModBlocks
                                .ONLY_BED
                                .get()
                );

        if (result == InteractionResult.PASS) {
            return;
        }

        event.setCancellationResult(result);
        event.setCanceled(true);
    }
}