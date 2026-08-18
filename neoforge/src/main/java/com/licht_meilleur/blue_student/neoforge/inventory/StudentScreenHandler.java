package com.licht_meilleur.blue_student.neoforge.inventory;

import com.licht_meilleur.blue_student.inventory.BaseStudentScreenHandler;
import com.licht_meilleur.blue_student.inventory.StudentMenuData;
import com.licht_meilleur.blue_student.registry.ModScreenHandlers;
import com.licht_meilleur.blue_student.student.IStudentEntity;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;

public class StudentScreenHandler
        extends BaseStudentScreenHandler {

    /**
     * ExtendedMenuTypeがクライアント側で使用するコンストラクタ。
     */
    public StudentScreenHandler(
            int syncId,
            Inventory playerInventory,
            StudentMenuData data
    ) {
        this(
                syncId,
                playerInventory,
                findStudent(
                        playerInventory,
                        data.entityId()
                )
        );
    }

    public StudentScreenHandler(
            int syncId,
            Inventory playerInventory,
            IStudentEntity entity
    ) {
        super(
                ModScreenHandlers.STUDENT_MENU,
                syncId,
                playerInventory,
                entity
        );
    }

    public StudentScreenHandler(
            int syncId,
            Inventory playerInventory,
            IStudentEntity entity,
            Container studentInventory,
            Container equipmentInventory
    ) {
        super(
                ModScreenHandlers.STUDENT_MENU,
                syncId,
                playerInventory,
                entity,
                studentInventory,
                equipmentInventory
        );
    }

    private static IStudentEntity findStudent(
            Inventory playerInventory,
            int entityId
    ) {
        Entity entity =
                playerInventory.player
                        .level()
                        .getEntity(entityId);

        if (entity instanceof IStudentEntity student) {
            return student;
        }

        throw new IllegalStateException(
                "Student entity was not found: entityId="
                        + entityId
        );
    }
}