package com.licht_meilleur.blue_student.registry;

import com.licht_meilleur.blue_student.BlueStudentMod;
import com.licht_meilleur.blue_student.item.TransceiverItem;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

public final class ModItems {

    public static final ResourceKey<Item> TABLET_KEY =
            createKey("tablet");

    public static final ResourceKey<Item> CRAFT_CHAMBER_KEY =
            createKey("craft_chamber");

    public static final ResourceKey<Item> HOSHINO_BR_EQUIP_ITEM_KEY =
            createKey("hoshino_br_equip_item");

    public static final ResourceKey<Item> ALICE_BR_EQUIP_ITEM_KEY =
            createKey("alice_br_equip_item");

    public static final ResourceKey<Item> TICKET_KEY =
            createKey("ticket");


    public static final ResourceKey<Item> TRANSCEIVER_KEY =
            createKey("transceiver");

    public static Item TABLET;
    public static Item CRAFT_CHAMBER;
    public static Item HOSHINO_BR_EQUIP_ITEM;
    public static Item ALICE_BR_EQUIP_ITEM;
    public static Item TICKET;
    public static Item TRANSCEIVER;


    private static boolean fabricRegistered;
    private static boolean bound;


    public static void registerFabric() {
        if (fabricRegistered) {
            return;
        }

        if (!ModBlocks.isBound()) {
            throw new IllegalStateException(
                    "ModBlocks must be registered before ModItems"
            );
        }

        fabricRegistered = true;

        TABLET = Registry.register(
                BuiltInRegistries.ITEM,
                TABLET_KEY.identifier(),
                createTabletBlockItem(
                        ModBlocks.TABLET
                )
        );

        CRAFT_CHAMBER = Registry.register(
                BuiltInRegistries.ITEM,
                CRAFT_CHAMBER_KEY.identifier(),
                createCraftChamberBlockItem(
                        ModBlocks.CRAFT_CHAMBER
                )
        );

        HOSHINO_BR_EQUIP_ITEM = Registry.register(
                BuiltInRegistries.ITEM,
                HOSHINO_BR_EQUIP_ITEM_KEY.identifier(),
                createHoshinoBrEquipItem()
        );

        ALICE_BR_EQUIP_ITEM = Registry.register(
                BuiltInRegistries.ITEM,
                ALICE_BR_EQUIP_ITEM_KEY.identifier(),
                createAliceBrEquipItem()
        );

        TICKET = Registry.register(
                BuiltInRegistries.ITEM,
                TICKET_KEY.identifier(),
                createTicket()
        );

        TRANSCEIVER = Registry.register(
                BuiltInRegistries.ITEM,
                TRANSCEIVER_KEY.identifier(),
                createTransceiver()
        );

        bound = true;
    }


    public static Item createTabletBlockItem(
            Block tabletBlock
    ) {
        return new BlockItem(
                tabletBlock,
                new Item.Properties()
                        .setId(TABLET_KEY)
                        .stacksTo(64)
        );
    }


    public static Item createCraftChamberBlockItem(
            Block craftChamberBlock
    ) {
        return new BlockItem(
                craftChamberBlock,
                new Item.Properties()
                        .setId(CRAFT_CHAMBER_KEY)
                        .stacksTo(64)
        );
    }


    public static Item createHoshinoBrEquipItem() {
        return new Item(
                new Item.Properties()
                        .setId(HOSHINO_BR_EQUIP_ITEM_KEY)
                        .stacksTo(1)
        );
    }


    public static Item createAliceBrEquipItem() {
        return new Item(
                new Item.Properties()
                        .setId(ALICE_BR_EQUIP_ITEM_KEY)
                        .stacksTo(1)
        );
    }


    public static Item createTicket() {
        return new Item(
                new Item.Properties()
                        .setId(TICKET_KEY)
                        .stacksTo(64)
        );
    }

    public static Item createTransceiver() {
        return new TransceiverItem(
                new Item.Properties()
                        .setId(TRANSCEIVER_KEY)
                        .stacksTo(1)
        );
    }


    public static void bindNeoForge(
            Item tablet,
            Item craftChamber,
            Item hoshinoBrEquipItem,
            Item aliceBrEquipItem,
            Item ticket,
            Item transceiver
    ) {
        if (bound) {
            throw new IllegalStateException(
                    "Blue Student items are already bound"
            );
        }

        TABLET = tablet;
        CRAFT_CHAMBER = craftChamber;
        HOSHINO_BR_EQUIP_ITEM = hoshinoBrEquipItem;
        ALICE_BR_EQUIP_ITEM = aliceBrEquipItem;
        TICKET = ticket;
        TRANSCEIVER = transceiver;

        bound = true;
    }


    public static boolean isBound() {
        return bound;
    }


    private static ResourceKey<Item> createKey(
            String name
    ) {
        return ResourceKey.create(
                Registries.ITEM,
                BlueStudentMod.id(name)
        );
    }


    private ModItems() {
    }
}