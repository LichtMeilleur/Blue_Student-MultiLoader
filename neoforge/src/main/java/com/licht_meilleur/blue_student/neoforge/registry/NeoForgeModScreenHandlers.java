package com.licht_meilleur.blue_student.neoforge.registry;

import com.licht_meilleur.blue_student.inventory.*;
import com.licht_meilleur.blue_student.neoforge.NeoForgeBlueStudentMod;
import com.licht_meilleur.blue_student.neoforge.inventory.CraftChamberScreenHandler;
import com.licht_meilleur.blue_student.neoforge.inventory.StudentScreenHandler;
import com.licht_meilleur.blue_student.registry.ModScreenHandlers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class NeoForgeModScreenHandlers {

    public static final DeferredRegister<MenuType<?>>
            MENUS =
            DeferredRegister.create(
                    BuiltInRegistries.MENU,
                    NeoForgeBlueStudentMod.MOD_ID
            );

    /*
     * Screen側がBaseハンドラーを型引数にしているため、
     * MenuTypeもBase型で公開する。
     */
    public static final DeferredHolder<
            MenuType<?>,
            MenuType<BaseStudentScreenHandler>
            > STUDENT_MENU =
            MENUS.register(
                    "student_menu",
                    () ->
                            IMenuTypeExtension.create(
                                    NeoForgeModScreenHandlers
                                            ::createStudent
                            )
            );

    public static final DeferredHolder<
            MenuType<?>,
            MenuType<BaseCraftChamberScreenHandler>
            > CRAFT_CHAMBER_MENU =
            MENUS.register(
                    "craft_chamber_menu",
                    () ->
                            IMenuTypeExtension.create(
                                    NeoForgeModScreenHandlers
                                            ::createCraftChamber
                            )
            );

    private static BaseStudentScreenHandler
    createStudent(
            int syncId,
            Inventory inventory,
            RegistryFriendlyByteBuf buffer
    ) {
        StudentMenuData data =
                StudentMenuData.STREAM_CODEC.decode(
                        buffer
                );

        return new StudentScreenHandler(
                syncId,
                inventory,
                data
        );
    }

    private static BaseCraftChamberScreenHandler
    createCraftChamber(
            int syncId,
            Inventory inventory,
            RegistryFriendlyByteBuf buffer
    ) {
        CraftChamberMenuData data =
                CraftChamberMenuData.STREAM_CODEC.decode(
                        buffer
                );

        return new CraftChamberScreenHandler(
                syncId,
                inventory,
                data
        );
    }

    public static void register(
            IEventBus modBus
    ) {
        MENUS.register(
                modBus
        );
    }

    public static void bindCommonReferences() {
        /*
         * クライアント・サーバー双方で使用する
         * MenuTypeをcommonへ渡す。
         */
        ModScreenHandlers.bind(
                STUDENT_MENU.get(),
                CRAFT_CHAMBER_MENU.get()
        );

        /*
         * CraftChamberBlockEntity#createMenu()から
         * NeoForge版ScreenHandlerを生成できるようにする。
         */
        CraftChamberMenuFactory.bind(
                CraftChamberScreenHandler::new
        );
    }

    private NeoForgeModScreenHandlers() {
    }
}