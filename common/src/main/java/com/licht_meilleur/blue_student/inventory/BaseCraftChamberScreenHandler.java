package com.licht_meilleur.blue_student.inventory;

import com.licht_meilleur.blue_student.block.entity.CraftChamberBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

public abstract class BaseCraftChamberScreenHandler
        extends AbstractContainerMenu {

    private final BlockPos pos;
    private final CraftChamberBlockEntity blockEntity;

    protected BaseCraftChamberScreenHandler(
            MenuType<?> menuType,
            int syncId,
            Inventory playerInventory,
            CraftChamberBlockEntity blockEntity,
            BlockPos pos
    ) {
        super(
                menuType,
                syncId
        );

        this.blockEntity =
                blockEntity;

        this.pos =
                pos;
    }

    public BlockPos getPos() {
        return this.pos;
    }

    public CraftChamberBlockEntity
    getBlockEntity() {
        return this.blockEntity;
    }

    @Override
    public ItemStack quickMoveStack(
            Player player,
            int slot
    ) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(
            Player player
    ) {
        return true;
    }
}