package com.licht_meilleur.blue_student.neoforge.registry;

import com.licht_meilleur.blue_student.neoforge.NeoForgeBlueStudentMod;
import com.licht_meilleur.blue_student.registry.ModItemGroups;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class NeoForgeModItemGroups {

    public static final DeferredRegister<CreativeModeTab>
            CREATIVE_MODE_TABS =
            DeferredRegister.create(
                    BuiltInRegistries.CREATIVE_MODE_TAB,
                    NeoForgeBlueStudentMod.MOD_ID
            );


    public static final DeferredHolder<
            CreativeModeTab,
            CreativeModeTab
            > BLUE_STUDENT_GROUP =
            CREATIVE_MODE_TABS.register(
                    "blue_student",
                    () -> ModItemGroups.createBlueStudentGroup(
                            NeoForgeModItems.TABLET.get(),
                            NeoForgeModItems.CRAFT_CHAMBER.get(),
                            NeoForgeModItems.TICKET.get(),
                            NeoForgeModItems
                                    .HOSHINO_BR_EQUIP_ITEM
                                    .get(),
                            NeoForgeModItems
                                    .ALICE_BR_EQUIP_ITEM
                                    .get(),
                            NeoForgeModItems
                                    .TRANSCEIVER
                                    .get()
                    )
            );


    public static void register(
            IEventBus modBus
    ) {
        CREATIVE_MODE_TABS.register(modBus);
    }


    public static void bindCommonReferences() {
        ModItemGroups.bindNeoForge(
                BLUE_STUDENT_GROUP.get()
        );
    }


    private NeoForgeModItemGroups() {
    }
}