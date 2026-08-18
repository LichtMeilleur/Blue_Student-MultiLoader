package com.licht_meilleur.blue_student.registry;

import com.licht_meilleur.blue_student.inventory.BaseCraftChamberScreenHandler;
import com.licht_meilleur.blue_student.inventory.BaseStudentScreenHandler;
import net.minecraft.world.inventory.MenuType;

public final class ModScreenHandlers {

    public static MenuType<BaseStudentScreenHandler>
            STUDENT_MENU;

    public static MenuType<BaseCraftChamberScreenHandler>
            CRAFT_CHAMBER_MENU;

    private static boolean bound;

    private ModScreenHandlers() {
    }

    @SuppressWarnings({
            "unchecked",
            "rawtypes"
    })
    public static void bind(
            MenuType<? extends BaseStudentScreenHandler>
                    studentMenu,
            MenuType<? extends BaseCraftChamberScreenHandler>
                    craftChamberMenu
    ) {
        if (bound) {
            throw new IllegalStateException(
                    "Blue Student menu types are already bound"
            );
        }

        STUDENT_MENU =
                (MenuType) studentMenu;

        CRAFT_CHAMBER_MENU =
                (MenuType) craftChamberMenu;

        bound = true;
    }
}