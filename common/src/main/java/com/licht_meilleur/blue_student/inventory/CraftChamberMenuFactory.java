package com.licht_meilleur.blue_student.inventory;

import com.licht_meilleur.blue_student.block.entity.CraftChamberBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;

public final class CraftChamberMenuFactory {

    @FunctionalInterface
    public interface Factory {

        AbstractContainerMenu create(
                int syncId,
                Inventory playerInventory,
                CraftChamberBlockEntity blockEntity,
                BlockPos pos
        );
    }

    private static Factory factory;

    private CraftChamberMenuFactory() {
    }

    public static void bind(
            Factory newFactory
    ) {
        factory = newFactory;
    }

    public static AbstractContainerMenu create(
            int syncId,
            Inventory playerInventory,
            CraftChamberBlockEntity blockEntity,
            BlockPos pos
    ) {
        if (factory == null) {
            throw new IllegalStateException(
                    "Craft Chamber menu factory has not been bound"
            );
        }

        return factory.create(
                syncId,
                playerInventory,
                blockEntity,
                pos
        );
    }
}