package com.licht_meilleur.blue_student.inventory;

import com.licht_meilleur.blue_student.student.IStudentEntity;
import com.licht_meilleur.blue_student.student.StudentEquipments;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public abstract class BaseStudentScreenHandler
        extends AbstractContainerMenu {

    private static final int STUDENT_SLOT_COUNT =
            9;

    private static final int SLOT_START_X =
            48;

    private static final int SLOT_START_Y =
            90;

    private static final int SLOT_SIZE =
            18;

    private static final int EQUIP_SLOT_X =
            160;

    private static final int EQUIP_SLOT_Y =
            100;

    private static final int HOTBAR_X =
            48;

    private static final int HOTBAR_Y =
            256 - 24;

    private final Container studentInventory;
    private final Container equipmentInventory;

    public final IStudentEntity entity;
    public final int entityId;

    private int equipmentSlotScreenIndex =
            -1;

    protected BaseStudentScreenHandler(
            MenuType<?> menuType,
            int syncId,
            Inventory playerInventory,
            IStudentEntity entity
    ) {
        this(
                menuType,
                syncId,
                playerInventory,
                entity,
                getStudentContainer(
                        entity
                ),
                getEquipmentContainer(
                        entity
                )
        );
    }

    protected BaseStudentScreenHandler(
            MenuType<?> menuType,
            int syncId,
            Inventory playerInventory,
            IStudentEntity entity,
            Container studentInventory,
            Container equipmentInventory
    ) {
        super(
                menuType,
                syncId
        );

        this.entity =
                entity;

        this.entityId =
                entity instanceof Entity rawEntity
                        ? rawEntity.getId()
                        : -1;

        this.studentInventory =
                studentInventory;

        this.equipmentInventory =
                equipmentInventory;

        this.studentInventory.startOpen(
                playerInventory.player
        );

        this.equipmentInventory.startOpen(
                playerInventory.player
        );

        addStudentSlots();
        addEquipmentSlot();
        addPlayerHotbar(
                playerInventory
        );
    }

    private void addStudentSlots() {
        int inventoryIndex =
                0;

        for (int row = 0;
             row < 3;
             row++) {

            for (int column = 0;
                 column < 3;
                 column++) {

                this.addSlot(
                        new Slot(
                                this.studentInventory,
                                inventoryIndex++,
                                SLOT_START_X
                                        + column
                                        * SLOT_SIZE,
                                SLOT_START_Y
                                        + row
                                        * SLOT_SIZE
                        )
                );
            }
        }
    }

    private void addEquipmentSlot() {
        if (this.entity == null
                || !StudentEquipments.supportsBr(
                this.entity.getStudentId()
        )) {
            return;
        }

        this.equipmentSlotScreenIndex =
                this.slots.size();

        this.addSlot(
                new Slot(
                        this.equipmentInventory,
                        0,
                        EQUIP_SLOT_X,
                        EQUIP_SLOT_Y
                ) {
                    @Override
                    public boolean mayPlace(
                            ItemStack stack
                    ) {
                        return StudentEquipments
                                .isBrEquipped(
                                        BaseStudentScreenHandler
                                                .this
                                                .entity
                                                .getStudentId(),
                                        stack
                                );
                    }

                    @Override
                    public int getMaxStackSize() {
                        return 1;
                    }
                }
        );
    }

    private void addPlayerHotbar(
            Inventory playerInventory
    ) {
        for (int column = 0;
             column < 9;
             column++) {

            this.addSlot(
                    new Slot(
                            playerInventory,
                            column,
                            HOTBAR_X
                                    + column
                                    * SLOT_SIZE,
                            HOTBAR_Y
                    )
            );
        }
    }

    public IStudentEntity resolveEntity(
            Player player
    ) {
        if (this.entity != null) {
            return this.entity;
        }

        if (this.entityId < 0) {
            return null;
        }

        Entity rawEntity =
                player.level()
                        .getEntity(
                                this.entityId
                        );

        return rawEntity
                instanceof IStudentEntity student
                ? student
                : null;
    }

    @Override
    public boolean stillValid(
            Player player
    ) {
        IStudentEntity student =
                resolveEntity(
                        player
                );

        if (!(student
                instanceof Entity studentEntity)) {
            return false;
        }

        return studentEntity.isAlive()
                && player.distanceTo(
                studentEntity
        ) < 8.0F;
    }

    @Override
    public ItemStack quickMoveStack(
            Player player,
            int index
    ) {
        if (index < 0
                || index >= this.slots.size()) {
            return ItemStack.EMPTY;
        }

        Slot slot =
                this.slots.get(
                        index
                );

        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }

        ItemStack sourceStack =
                slot.getItem();

        ItemStack originalStack =
                sourceStack.copy();

        int studentStart =
                0;

        int studentEnd =
                STUDENT_SLOT_COUNT;

        boolean hasEquipmentSlot =
                this.equipmentSlotScreenIndex >= 0;

        int equipmentStart =
                this.equipmentSlotScreenIndex;

        int equipmentEnd =
                hasEquipmentSlot
                        ? equipmentStart + 1
                        : -1;

        int playerStart =
                hasEquipmentSlot
                        ? STUDENT_SLOT_COUNT + 1
                        : STUDENT_SLOT_COUNT;

        int playerEnd =
                this.slots.size();

        if (index >= studentStart
                && index < studentEnd) {

            if (!this.moveItemStackTo(
                    sourceStack,
                    playerStart,
                    playerEnd,
                    true
            )) {
                return ItemStack.EMPTY;
            }

        } else if (hasEquipmentSlot
                && index >= equipmentStart
                && index < equipmentEnd) {

            if (!this.moveItemStackTo(
                    sourceStack,
                    playerStart,
                    playerEnd,
                    true
            )) {
                return ItemStack.EMPTY;
            }

        } else {
            IStudentEntity student =
                    resolveEntity(
                            player
                    );

            boolean moved =
                    false;

            if (hasEquipmentSlot
                    && student != null
                    && StudentEquipments
                    .isBrEquipped(
                            student.getStudentId(),
                            sourceStack
                    )) {

                moved =
                        this.moveItemStackTo(
                                sourceStack,
                                equipmentStart,
                                equipmentEnd,
                                false
                        );
            }

            if (!moved) {
                moved =
                        this.moveItemStackTo(
                                sourceStack,
                                studentStart,
                                studentEnd,
                                false
                        );
            }

            if (!moved) {
                return ItemStack.EMPTY;
            }
        }

        if (sourceStack.isEmpty()) {
            slot.set(
                    ItemStack.EMPTY
            );
        } else {
            slot.setChanged();
        }

        slot.onTake(
                player,
                sourceStack
        );

        return originalStack;
    }

    public int getEquipSlotIndex() {
        return this.equipmentSlotScreenIndex;
    }

    @Override
    public void removed(
            Player player
    ) {
        super.removed(
                player
        );

        this.studentInventory.stopOpen(
                player
        );

        this.equipmentInventory.stopOpen(
                player
        );
    }

    private static Container getStudentContainer(
            IStudentEntity entity
    ) {
        if (entity == null) {
            throw new IllegalArgumentException(
                    "Student entity cannot be null"
            );
        }

        return (Container)
                entity.getStudentInventory();
    }

    private static Container getEquipmentContainer(
            IStudentEntity entity
    ) {
        if (entity == null) {
            throw new IllegalArgumentException(
                    "Student entity cannot be null"
            );
        }

        StudentInventory inventory =
                (StudentInventory)
                        entity.getStudentInventory();

        return (Container)
                inventory.getEquipInv();
    }
}