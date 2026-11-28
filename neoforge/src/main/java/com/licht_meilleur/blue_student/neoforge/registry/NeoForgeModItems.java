package com.licht_meilleur.blue_student.neoforge.registry;

import com.licht_meilleur.blue_student.neoforge.NeoForgeBlueStudentMod;
import com.licht_meilleur.blue_student.registry.ModItems;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class NeoForgeModItems {

    public static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(
                    NeoForgeBlueStudentMod.MOD_ID
            );


    public static final DeferredItem<Item> TABLET =
            ITEMS.register(
                    "tablet",
                    () -> ModItems.createTabletBlockItem(
                            NeoForgeModBlocks.TABLET.get()
                    )
            );


    public static final DeferredItem<Item> CRAFT_CHAMBER =
            ITEMS.register(
                    "craft_chamber",
                    () -> ModItems.createCraftChamberBlockItem(
                            NeoForgeModBlocks.CRAFT_CHAMBER.get()
                    )
            );


    public static final DeferredItem<Item>
            HOSHINO_BR_EQUIP_ITEM =
            ITEMS.register(
                    "hoshino_br_equip_item",
                    ModItems::createHoshinoBrEquipItem
            );


    public static final DeferredItem<Item>
            ALICE_BR_EQUIP_ITEM =
            ITEMS.register(
                    "alice_br_equip_item",
                    ModItems::createAliceBrEquipItem
            );


    public static final DeferredItem<Item> TICKET =
            ITEMS.register(
                    "ticket",
                    ModItems::createTicket
            );


    public static final DeferredItem<Item> TRANSCEIVER =
            ITEMS.register(
                    "transceiver",
                    ModItems::createTransceiver
            );


    public static void register(
            IEventBus modBus
    ) {
        ITEMS.register(modBus);
    }


    public static void bindCommonReferences() {
        ModItems.bindNeoForge(
                TABLET.get(),
                CRAFT_CHAMBER.get(),
                HOSHINO_BR_EQUIP_ITEM.get(),
                ALICE_BR_EQUIP_ITEM.get(),
                TICKET.get(),
                TRANSCEIVER.get()
        );
    }


    private NeoForgeModItems() {
    }
}