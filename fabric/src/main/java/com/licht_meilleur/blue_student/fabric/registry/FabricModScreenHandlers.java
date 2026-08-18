package com.licht_meilleur.blue_student.fabric.registry;

import com.licht_meilleur.blue_student.BlueStudentMod;
import com.licht_meilleur.blue_student.fabric.inventory.CraftChamberScreenHandler;
import com.licht_meilleur.blue_student.fabric.inventory.StudentScreenHandler;
import com.licht_meilleur.blue_student.inventory.*;

import com.licht_meilleur.blue_student.registry.ModScreenHandlers;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;

public final class FabricModScreenHandlers {

    private static boolean registered;


    public static void register() {
        if (registered) {
            return;
        }

        registered = true;

        MenuType<StudentScreenHandler> studentMenu =
                Registry.register(
                        BuiltInRegistries.MENU,
                        BlueStudentMod.id("student_menu"),
                        new ExtendedMenuType<
                                StudentScreenHandler,
                                StudentMenuData
                                >(
                                StudentScreenHandler::new,
                                StudentMenuData.STREAM_CODEC
                        )
                );

        MenuType<CraftChamberScreenHandler>
                craftChamberMenu =
                Registry.register(
                        BuiltInRegistries.MENU,
                        BlueStudentMod.id(
                                "craft_chamber_menu"
                        ),
                        new ExtendedMenuType<
                                CraftChamberScreenHandler,
                                CraftChamberMenuData
                                >(
                                CraftChamberScreenHandler::new,
                                CraftChamberMenuData.STREAM_CODEC
                        )
                );

        ModScreenHandlers.bind(
                studentMenu,
                craftChamberMenu
        );

        CraftChamberMenuFactory.bind(
                CraftChamberScreenHandler::new
        );


        StudentMenuOpener.bind(
                (
                        serverPlayer,
                        student
                ) ->
                        serverPlayer.openMenu(
                                new ExtendedMenuProvider<
                                        StudentMenuData
                                        >() {

                                    @Override
                                    public StudentMenuData
                                    getScreenOpeningData(
                                            ServerPlayer player
                                    ) {
                                        return new StudentMenuData(
                                                student.getId()
                                        );
                                    }

                                    @Override
                                    public Component getDisplayName() {
                                        return student.getDisplayName();
                                    }

                                    @Override
                                    public AbstractContainerMenu createMenu(
                                            int syncId,
                                            Inventory playerInventory,
                                            Player player
                                    ) {
                                        return new StudentScreenHandler(
                                                syncId,
                                                playerInventory,
                                                student
                                        );
                                    }
                                }
                        )
        );

        /*
         * サーバー側メニュー本体の生成処理。
         */
        CraftChamberMenuFactory.bind(
                CraftChamberScreenHandler::new
        );

        /*
         * Fabric用の追加データ付き画面オープン処理。
         */
        CraftChamberMenuOpener.bind(
                (
                        serverPlayer,
                        chamber
                ) ->
                        serverPlayer.openMenu(
                                new ExtendedMenuProvider<
                                        CraftChamberMenuData
                                        >() {

                                    @Override
                                    public CraftChamberMenuData
                                    getScreenOpeningData(
                                            ServerPlayer player
                                    ) {
                                        return new CraftChamberMenuData(
                                                chamber.getBlockPos()
                                        );
                                    }

                                    @Override
                                    public Component
                                    getDisplayName() {
                                        return chamber
                                                .getDisplayName();
                                    }

                                    @Override
                                    public AbstractContainerMenu
                                    createMenu(
                                            int syncId,
                                            Inventory playerInventory,
                                            Player player
                                    ) {
                                        return chamber.createMenu(
                                                syncId,
                                                playerInventory,
                                                player
                                        );
                                    }
                                }
                        )
        );
    }


    private FabricModScreenHandlers() {
    }
}