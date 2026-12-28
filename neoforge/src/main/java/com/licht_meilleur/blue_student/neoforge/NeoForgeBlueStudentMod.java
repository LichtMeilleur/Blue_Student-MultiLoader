package com.licht_meilleur.blue_student.neoforge;

import com.licht_meilleur.blue_student.ai.hate.EnemyHateManager;
import com.licht_meilleur.blue_student.command.BlueStudentDebugCommands;
import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;
import com.licht_meilleur.blue_student.entity.HinaEntity;
import com.licht_meilleur.blue_student.inventory.MenuOpeningBridge;
import com.licht_meilleur.blue_student.neoforge.bed.BedLinkEvents;
import com.licht_meilleur.blue_student.neoforge.inventory.NeoForgeMenuOpeners;
import com.licht_meilleur.blue_student.neoforge.loot.ModLoot;
import com.licht_meilleur.blue_student.neoforge.network.BlueStudentNeoForgeNetwork;
import com.licht_meilleur.blue_student.neoforge.registry.NeoForgeModBlockEntities;
import com.licht_meilleur.blue_student.neoforge.registry.NeoForgeModBlocks;
import com.licht_meilleur.blue_student.neoforge.registry.NeoForgeModEntities;
import com.licht_meilleur.blue_student.neoforge.registry.NeoForgeModItemGroups;
import com.licht_meilleur.blue_student.neoforge.registry.NeoForgeModItems;
import com.licht_meilleur.blue_student.neoforge.registry.NeoForgeModScreenHandlers;
import com.licht_meilleur.blue_student.neoforge.registry.NeoForgeModStudents;
import com.licht_meilleur.blue_student.neoforge.state.NeoForgeStudentStateManagers;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(NeoForgeBlueStudentMod.MOD_ID)
public final class NeoForgeBlueStudentMod {

    public static final String MOD_ID =
            "blue_student";

    public static final Logger LOGGER =
            LoggerFactory.getLogger(
                    MOD_ID
            );

    public NeoForgeBlueStudentMod(
            IEventBus modBus
    ) {
        LOGGER.info(
                "[BlueStudent] NeoForge initialization start"
        );

        /*
         * =====================================================
         * Registry
         * =====================================================
         *
         * BlockEntityとBlockItemがBlockを参照するため、
         * Blockを先に登録する。
         */

        NeoForgeModBlocks.register(
                modBus
        );

        NeoForgeModItems.register(
                modBus
        );

        NeoForgeModStudents.register(
                modBus
        );

        NeoForgeModEntities.register(
                modBus
        );

        NeoForgeModBlockEntities.register(
                modBus
        );

        NeoForgeModScreenHandlers.register(
                modBus
        );

        NeoForgeModItemGroups
                .CREATIVE_MODE_TABS
                .register(
                        modBus
                );



        /*
         * =====================================================
         * Mod Bus
         * =====================================================
         */

        modBus.addListener(
                this::commonSetup
        );

        modBus.addListener(
                this::registerAttributes
        );

        modBus.addListener(
                BlueStudentNeoForgeNetwork
                        ::registerPayloads
        );

        /*
         * =====================================================
         * Game Bus
         * =====================================================
         */

        NeoForge.EVENT_BUS.addListener(
                NeoForgeStudentStateManagers
                        ::onServerTick
        );


        NeoForge.EVENT_BUS.register(
                BedLinkEvents.class
        );

        NeoForge.EVENT_BUS.addListener(

                (LivingDamageEvent.Post event) -> {

                    EnemyHateManager.onDamage(

                            event.getEntity(),

                            event.getSource(),

                            event.getNewDamage()
                    );
                }
        );

        NeoForge.EVENT_BUS.addListener(

                (ServerTickEvent.Post event) -> {

                    EnemyHateManager.tickServer(

                            event.getServer()
                    );
                }
        );

        NeoForge.EVENT_BUS.addListener(

                (ServerStoppingEvent event) -> {

                    EnemyHateManager.clearServer(

                            event.getServer()
                    );
                }
        );

        NeoForge.EVENT_BUS.addListener(
                this::onRegisterCommands
        );

        /*
         * Loot初期化
         */
        ModLoot.init();

        LOGGER.info(
                "[BlueStudent] NeoForge initialization registration complete"
        );
    }

    /*
     * =========================================================
     * Common Setup
     * =========================================================
     */

    private void commonSetup(
            FMLCommonSetupEvent event
    ) {
        event.enqueueWork(() -> {
            NeoForgeModBlocks
                    .bindCommonReferences();

            NeoForgeModItems
                    .bindCommonReferences();

            NeoForgeModStudents
                    .bindCommonReferences();

            NeoForgeModEntities
                    .bindCommonReferences();

            NeoForgeModBlockEntities
                    .bindCommonReferences();

            /*
             * MenuTypeとFactoryを先にバインド。
             */
            NeoForgeModScreenHandlers
                    .bindCommonReferences();

            /*
             * その後、GUIを開く処理をバインド。
             */
            NeoForgeMenuOpeners.bind();

            LOGGER.info(
                    "[BlueStudent] Common registry references bound"
            );
        });
    }

    /*
     * =========================================================
     * Entity Attributes
     * =========================================================
     */

    private void registerAttributes(
            EntityAttributeCreationEvent event
    ) {
        /*
         * このイベントではcommonSetupによるbindが
         * 完了していない可能性があるため、
         * NeoForge側DeferredHolderを直接使用する。
         */

        event.put(
                NeoForgeModStudents.SHIROKO.get(),
                AbstractStudentEntity
                        .createAttributes()
                        .build()
        );

        event.put(
                NeoForgeModStudents.HOSHINO.get(),
                AbstractStudentEntity
                        .createAttributes()
                        .build()
        );

        event.put(
                NeoForgeModStudents.HINA.get(),
                HinaEntity
                        .createAttributes()
                        .build()
        );

        event.put(
                NeoForgeModStudents.KISAKI.get(),
                AbstractStudentEntity
                        .createAttributes()
                        .build()
        );

        event.put(
                NeoForgeModStudents.ALICE.get(),
                AbstractStudentEntity
                        .createAttributes()
                        .build()
        );

        event.put(
                NeoForgeModStudents.MARIE.get(),
                AbstractStudentEntity
                        .createAttributes()
                        .build()
        );

        event.put(
                NeoForgeModStudents.HIKARI.get(),
                AbstractStudentEntity
                        .createAttributes()
                        .build()
        );

        event.put(
                NeoForgeModStudents.NOZOMI.get(),
                AbstractStudentEntity
                        .createAttributes()
                        .build()
        );

        event.put(
                NeoForgeModStudents.MIYU.get(),
                AbstractStudentEntity
                        .createAttributes()
                        .build()
        );
    }

    /*
     * =========================================================
     * Commands
     * =========================================================
     */


    private void onRegisterCommands(
            RegisterCommandsEvent event
    ) {

        BlueStudentDebugCommands.register(
                event.getDispatcher()
        );
    }


}