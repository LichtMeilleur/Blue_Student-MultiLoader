package com.licht_meilleur.blue_student.fabric;

import com.licht_meilleur.blue_student.ai_archive.combat.hate.EnemyHateManager;
import com.licht_meilleur.blue_student.block.entity.CraftChamberBlockEntity;
import com.licht_meilleur.blue_student.block.entity.OnlyBedBlockEntity;
import com.licht_meilleur.blue_student.block.entity.TabletBlockEntity;
import com.licht_meilleur.blue_student.command.BlueStudentDebugCommands;
import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;
import com.licht_meilleur.blue_student.entity.HinaEntity;
import com.licht_meilleur.blue_student.fabric.bed.BedLinkEvents;
import com.licht_meilleur.blue_student.fabric.network.BlueStudentFabricNetwork;
import com.licht_meilleur.blue_student.fabric.registry.FabricModScreenHandlers;
import com.licht_meilleur.blue_student.fabric.state.FabricStudentStateManagers;
import com.licht_meilleur.blue_student.registry.ModBlockEntities;
import com.licht_meilleur.blue_student.registry.ModBlocks;
import com.licht_meilleur.blue_student.registry.ModEntities;
import com.licht_meilleur.blue_student.registry.ModItemGroups;
import com.licht_meilleur.blue_student.registry.ModItems;
import com.licht_meilleur.blue_student.registry.ModStudents;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.function.Consumer;

public final class FabricBlueStudentMod
        implements ModInitializer {

    public static final String MOD_ID =
            "blue_student";

    public static final Logger LOGGER =
            LoggerFactory.getLogger(
                    MOD_ID
            );

    public static Consumer<BlockPos>
            OPEN_TABLET_SCREEN =
            null;

    private static BlockEntityType<OnlyBedBlockEntity>
            onlyBedBlockEntityType;

    private static BlockEntityType<TabletBlockEntity>
            tabletBlockEntityType;

    private static BlockEntityType<CraftChamberBlockEntity>
            craftChamberBlockEntityType;

    @Override
    public void onInitialize() {
        LOGGER.info(
                "[BlueStudent] Fabric initialization start"
        );

        /*
         * BlockEntityTypeが対応ブロックを必要とするため、
         * 必ず先にBlockを登録する。
         */
        ModBlocks.registerFabric();

        /*
         * Fabric用BlockEntityType登録。
         */
        onlyBedBlockEntityType =
                Registry.register(
                        BuiltInRegistries.BLOCK_ENTITY_TYPE,
                        ModBlockEntities
                                .ONLY_BED_KEY
                                .identifier(),
                        FabricBlockEntityTypeBuilder.create(
                                OnlyBedBlockEntity::new,
                                ModBlocks.ONLY_BED
                        ).build()
                );

        tabletBlockEntityType =
                Registry.register(
                        BuiltInRegistries.BLOCK_ENTITY_TYPE,
                        ModBlockEntities
                                .TABLET_KEY
                                .identifier(),
                        FabricBlockEntityTypeBuilder.create(
                                TabletBlockEntity::new,
                                ModBlocks.TABLET
                        ).build()
                );

        craftChamberBlockEntityType =
                Registry.register(
                        BuiltInRegistries.BLOCK_ENTITY_TYPE,
                        ModBlockEntities
                                .CRAFT_CHAMBER_KEY
                                .identifier(),
                        FabricBlockEntityTypeBuilder.create(
                                CraftChamberBlockEntity::new,
                                ModBlocks.CRAFT_CHAMBER
                        ).build()
                );


        CommandRegistrationCallback.EVENT.register(
                (dispatcher, registryAccess, environment) -> {

                    BlueStudentDebugCommands.register(
                            dispatcher
                    );
                }
        );

        /*
         * ヘイト蓄積。
         */
        ServerLivingEntityEvents.AFTER_DAMAGE.register(

                (
                        entity,
                        source,
                        baseDamageTaken,
                        damageTaken,
                        blocked
                ) -> {

                    if (blocked) {

                        return;
                    }

                    EnemyHateManager.onDamage(

                            entity,

                            source,

                            damageTaken
                    );
                }
        );

        /*
         * ヘイト比較とターゲット管理。
         */
        ServerTickEvents.END_SERVER_TICK.register(

                EnemyHateManager::tickServer
        );

        /*
         * サーバー終了時のデータ削除。
         */
        ServerLifecycleEvents.SERVER_STOPPING.register(

                EnemyHateManager::clearServer
        );

        /*
         * common側の参照へFabricの登録結果を渡す。
         */
        ModBlockEntities.bindFabric(
                onlyBedBlockEntityType,
                tabletBlockEntityType,
                craftChamberBlockEntityType
        );
        ModItems.registerFabric();

        ModStudents.registerFabric();
        ModEntities.registerFabric();


        BlueStudentFabricNetwork.init();

        FabricStudentStateManagers.register();

        registerStudentAttributes();

        FabricModScreenHandlers.register();

        BedLinkEvents.register();

        ModItemGroups.registerFabric();

        LOGGER.info(
                "[BlueStudent] Fabric initialization complete"
        );
    }

    private static void registerStudentAttributes() {

        FabricDefaultAttributeRegistry.register(
                ModStudents.SHIROKO,
                AbstractStudentEntity.createAttributes()
        );

        FabricDefaultAttributeRegistry.register(
                ModStudents.HOSHINO,
                AbstractStudentEntity.createAttributes()
        );

        FabricDefaultAttributeRegistry.register(
                ModStudents.HINA,
                HinaEntity.createAttributes()
        );

        FabricDefaultAttributeRegistry.register(
                ModStudents.KISAKI,
                AbstractStudentEntity.createAttributes()
        );

        FabricDefaultAttributeRegistry.register(
                ModStudents.ALICE,
                AbstractStudentEntity.createAttributes()
        );

        FabricDefaultAttributeRegistry.register(
                ModStudents.MARIE,
                AbstractStudentEntity.createAttributes()
        );

        FabricDefaultAttributeRegistry.register(
                ModStudents.HIKARI,
                AbstractStudentEntity.createAttributes()
        );

        FabricDefaultAttributeRegistry.register(
                ModStudents.NOZOMI,
                AbstractStudentEntity.createAttributes()
        );

        FabricDefaultAttributeRegistry.register(
                ModStudents.MIYU,
                AbstractStudentEntity.createAttributes()
        );
    }
}