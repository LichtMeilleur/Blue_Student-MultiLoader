package com.licht_meilleur.blue_student.registry;

import com.licht_meilleur.blue_student.BlueStudentMod;
import com.licht_meilleur.blue_student.block.CraftChamberBlock;
import com.licht_meilleur.blue_student.block.OnlyBedBlock;
import com.licht_meilleur.blue_student.block.TabletBlock;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

public final class ModBlocks {

    public static final ResourceKey<Block> ONLY_BED_KEY =
            createKey("only_bed");

    public static final ResourceKey<Block> TABLET_KEY =
            createKey("tablet");

    public static final ResourceKey<Block> CRAFT_CHAMBER_KEY =
            createKey("craft_chamber");


    public static OnlyBedBlock ONLY_BED;
    public static Block TABLET;
    public static Block CRAFT_CHAMBER;


    private static boolean fabricRegistered;
    private static boolean bound;


    public static void registerFabric() {
        if (fabricRegistered) {
            return;
        }

        fabricRegistered = true;

        ONLY_BED = Registry.register(
                BuiltInRegistries.BLOCK,
                ONLY_BED_KEY.identifier(),
                createOnlyBed()
        );

        TABLET = Registry.register(
                BuiltInRegistries.BLOCK,
                TABLET_KEY.identifier(),
                createTablet()
        );

        CRAFT_CHAMBER = Registry.register(
                BuiltInRegistries.BLOCK,
                CRAFT_CHAMBER_KEY.identifier(),
                createCraftChamber()
        );

        bound = true;
    }


    public static OnlyBedBlock createOnlyBed() {
        return new OnlyBedBlock(
                BlockBehaviour.Properties.of()
                        .setId(ONLY_BED_KEY)
                        .strength(1.0F)
                        .noOcclusion()
        );
    }


    public static Block createTablet() {
        return new TabletBlock(
                BlockBehaviour.Properties.of()
                        .setId(TABLET_KEY)
                        .strength(1.0F)
                        .noOcclusion()
        );
    }


    public static Block createCraftChamber() {
        return new CraftChamberBlock(
                BlockBehaviour.Properties.of()
                        .setId(CRAFT_CHAMBER_KEY)
                        .strength(1.0F)
                        .noOcclusion()
        );
    }


    public static void bindNeoForge(
            OnlyBedBlock onlyBed,
            Block tablet,
            Block craftChamber
    ) {
        if (bound) {
            throw new IllegalStateException(
                    "Blue Student blocks are already bound"
            );
        }

        ONLY_BED = onlyBed;
        TABLET = tablet;
        CRAFT_CHAMBER = craftChamber;

        bound = true;
    }


    public static boolean isBound() {
        return bound;
    }


    private static ResourceKey<Block> createKey(
            String name
    ) {
        return ResourceKey.create(
                Registries.BLOCK,
                BlueStudentMod.id(name)
        );
    }


    private ModBlocks() {
    }
}