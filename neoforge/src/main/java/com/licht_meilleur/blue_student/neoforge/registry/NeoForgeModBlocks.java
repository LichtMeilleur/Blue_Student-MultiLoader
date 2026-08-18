package com.licht_meilleur.blue_student.neoforge.registry;

import com.licht_meilleur.blue_student.block.OnlyBedBlock;
import com.licht_meilleur.blue_student.neoforge.NeoForgeBlueStudentMod;
import com.licht_meilleur.blue_student.registry.ModBlocks;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class NeoForgeModBlocks {

    public static final DeferredRegister.Blocks BLOCKS =
            DeferredRegister.createBlocks(
                    NeoForgeBlueStudentMod.MOD_ID
            );


    public static final DeferredBlock<OnlyBedBlock> ONLY_BED =
            BLOCKS.register(
                    "only_bed",
                    ModBlocks::createOnlyBed
            );


    public static final DeferredBlock<Block> TABLET =
            BLOCKS.register(
                    "tablet",
                    ModBlocks::createTablet
            );


    public static final DeferredBlock<Block> CRAFT_CHAMBER =
            BLOCKS.register(
                    "craft_chamber",
                    ModBlocks::createCraftChamber
            );


    public static void register(
            IEventBus modBus
    ) {
        BLOCKS.register(modBus);
    }


    public static void bindCommonReferences() {
        ModBlocks.bindNeoForge(
                ONLY_BED.get(),
                TABLET.get(),
                CRAFT_CHAMBER.get()
        );
    }


    private NeoForgeModBlocks() {
    }
}