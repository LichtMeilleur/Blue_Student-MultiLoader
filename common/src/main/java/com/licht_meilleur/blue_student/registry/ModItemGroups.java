package com.licht_meilleur.blue_student.registry;

import com.licht_meilleur.blue_student.BlueStudentMod;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class ModItemGroups {

    public static CreativeModeTab BLUE_STUDENT_GROUP;

    private static boolean fabricRegistered;
    private static boolean bound;


    public static CreativeModeTab createBlueStudentGroup(
            Item tablet,
            Item craftChamber,
            Item ticket,
            Item hoshinoEquip,
            Item aliceEquip,
            Item transceiver
    ) {
        /*
         * new CreativeModeTab.Builder(...)ではなく、
         * このstatic builder()を使用します。
         */
        return CreativeModeTab.builder(
                        CreativeModeTab.Row.TOP,
                        0
                )
                .icon(() -> new ItemStack(tablet))
                .title(
                        Component.translatable(
                                "itemGroup.blue_student"
                        )
                )
                .displayItems((parameters, output) -> {
                    output.accept(tablet);
                    output.accept(craftChamber);
                    output.accept(ticket);
                    output.accept(hoshinoEquip);
                    output.accept(aliceEquip);
                    output.accept(transceiver);
                })
                .build();
    }


    public static void registerFabric() {
        if (fabricRegistered) {
            return;
        }

        if (!ModItems.isBound()) {
            throw new IllegalStateException(
                    "ModItems must be registered before ModItemGroups"
            );
        }

        fabricRegistered = true;

        BLUE_STUDENT_GROUP = Registry.register(
                BuiltInRegistries.CREATIVE_MODE_TAB,
                BlueStudentMod.id("blue_student"),
                createBlueStudentGroup(
                        ModItems.TABLET,
                        ModItems.CRAFT_CHAMBER,
                        ModItems.TICKET,
                        ModItems.HOSHINO_BR_EQUIP_ITEM,
                        ModItems.ALICE_BR_EQUIP_ITEM,
                        ModItems.TRANSCEIVER
                )
        );

        bound = true;
    }


    public static void bindNeoForge(
            CreativeModeTab blueStudentGroup
    ) {
        if (bound) {
            throw new IllegalStateException(
                    "Blue Student item group is already bound"
            );
        }

        BLUE_STUDENT_GROUP = blueStudentGroup;
        bound = true;
    }


    private ModItemGroups() {
    }
}