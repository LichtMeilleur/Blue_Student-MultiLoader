package com.licht_meilleur.blue_student.registry;

import com.licht_meilleur.blue_student.BlueStudentMod;
import com.licht_meilleur.blue_student.block.entity
        .CraftChamberBlockEntity;
import com.licht_meilleur.blue_student.block.entity
        .OnlyBedBlockEntity;
import com.licht_meilleur.blue_student.block.entity
        .TabletBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.entity.BlockEntityType;

public final class ModBlockEntities {

    public static final ResourceKey<BlockEntityType<?>>
            ONLY_BED_KEY =
            ResourceKey.create(
                    Registries.BLOCK_ENTITY_TYPE,
                    BlueStudentMod.id("only_bed")
            );

    public static final ResourceKey<BlockEntityType<?>>
            TABLET_KEY =
            ResourceKey.create(
                    Registries.BLOCK_ENTITY_TYPE,
                    BlueStudentMod.id("tablet")
            );

    public static final ResourceKey<BlockEntityType<?>>
            CRAFT_CHAMBER_KEY =
            ResourceKey.create(
                    Registries.BLOCK_ENTITY_TYPE,
                    BlueStudentMod.id("craft_chamber")
            );


    public static BlockEntityType<OnlyBedBlockEntity>
            ONLY_BED;

    public static BlockEntityType<TabletBlockEntity>
            TABLET;

    public static BlockEntityType<CraftChamberBlockEntity>
            CRAFT_CHAMBER;


    public static void bindFabric(
            BlockEntityType<OnlyBedBlockEntity> onlyBed,
            BlockEntityType<TabletBlockEntity> tablet,
            BlockEntityType<CraftChamberBlockEntity> craftChamber
    ) {
        ONLY_BED = onlyBed;
        TABLET = tablet;
        CRAFT_CHAMBER = craftChamber;
    }


    public static void bindNeoForge(
            BlockEntityType<OnlyBedBlockEntity> onlyBed,
            BlockEntityType<TabletBlockEntity> tablet,
            BlockEntityType<CraftChamberBlockEntity> craftChamber
    ) {
        ONLY_BED = onlyBed;
        TABLET = tablet;
        CRAFT_CHAMBER = craftChamber;
    }


    private ModBlockEntities() {
    }
}