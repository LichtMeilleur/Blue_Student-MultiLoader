package com.licht_meilleur.blue_student.neoforge.inventory;

import com.licht_meilleur.blue_student.block.entity.CraftChamberBlockEntity;
import com.licht_meilleur.blue_student.inventory.BaseCraftChamberScreenHandler;
import com.licht_meilleur.blue_student.inventory.CraftChamberMenuData;
import com.licht_meilleur.blue_student.registry.ModScreenHandlers;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.block.entity.BlockEntity;

public class CraftChamberScreenHandler
        extends BaseCraftChamberScreenHandler {

    public CraftChamberScreenHandler(
            int syncId,
            Inventory playerInventory,
            CraftChamberMenuData data
    ) {
        this(
                syncId,
                playerInventory,
                findBlockEntity(
                        playerInventory,
                        data.pos()
                ),
                data.pos()
        );
    }

    public CraftChamberScreenHandler(
            int syncId,
            Inventory playerInventory,
            CraftChamberBlockEntity blockEntity,
            BlockPos pos
    ) {
        super(
                ModScreenHandlers.CRAFT_CHAMBER_MENU,
                syncId,
                playerInventory,
                blockEntity,
                pos
        );
    }

    private static CraftChamberBlockEntity findBlockEntity(
            Inventory playerInventory,
            BlockPos pos
    ) {
        BlockEntity blockEntity =
                playerInventory.player
                        .level()
                        .getBlockEntity(pos);

        if (blockEntity instanceof CraftChamberBlockEntity chamber) {
            return chamber;
        }

        throw new IllegalStateException(
                "Craft Chamber block entity was not found at "
                        + pos
        );
    }
}