package com.licht_meilleur.blue_student.neoforge.registry;

import com.licht_meilleur.blue_student.block.entity.CraftChamberBlockEntity;
import com.licht_meilleur.blue_student.block.entity.OnlyBedBlockEntity;
import com.licht_meilleur.blue_student.block.entity.TabletBlockEntity;
import com.licht_meilleur.blue_student.neoforge.NeoForgeBlueStudentMod;
import com.licht_meilleur.blue_student.registry.ModBlockEntities;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class NeoForgeModBlockEntities {

    public static final DeferredRegister<BlockEntityType<?>>
            BLOCK_ENTITY_TYPES =
            DeferredRegister.create(
                    Registries.BLOCK_ENTITY_TYPE,
                    NeoForgeBlueStudentMod.MOD_ID
            );


    public static final DeferredHolder<
            BlockEntityType<?>,
            BlockEntityType<OnlyBedBlockEntity>
            > ONLY_BED =
            BLOCK_ENTITY_TYPES.register(
                    "only_bed",
                    () -> new BlockEntityType<>(
                            OnlyBedBlockEntity::new,
                            false,
                            NeoForgeModBlocks.ONLY_BED.get()
                    )
            );


    public static final DeferredHolder<
            BlockEntityType<?>,
            BlockEntityType<TabletBlockEntity>
            > TABLET =
            BLOCK_ENTITY_TYPES.register(
                    "tablet",
                    () -> new BlockEntityType<>(
                            TabletBlockEntity::new,
                            false,
                            NeoForgeModBlocks.TABLET.get()
                    )
            );


    public static final DeferredHolder<
            BlockEntityType<?>,
            BlockEntityType<CraftChamberBlockEntity>
            > CRAFT_CHAMBER =
            BLOCK_ENTITY_TYPES.register(
                    "craft_chamber",
                    () -> new BlockEntityType<>(
                            CraftChamberBlockEntity::new,
                            false,
                            NeoForgeModBlocks.CRAFT_CHAMBER.get()
                    )
            );


    public static void register(
            IEventBus modBus
    ) {
        BLOCK_ENTITY_TYPES.register(modBus);
    }


    public static void bindCommonReferences() {
        ModBlockEntities.bindNeoForge(
                ONLY_BED.get(),
                TABLET.get(),
                CRAFT_CHAMBER.get()
        );
    }


    private NeoForgeModBlockEntities() {
    }
}