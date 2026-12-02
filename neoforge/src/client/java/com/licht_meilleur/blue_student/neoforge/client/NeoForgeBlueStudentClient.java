package com.licht_meilleur.blue_student.neoforge.client;

import com.licht_meilleur.blue_student.ai.hate.EnemyHateManager;
import com.licht_meilleur.blue_student.client.block.CraftChamberRenderer;
import com.licht_meilleur.blue_student.client.block.OnlyBedRenderer;
import com.licht_meilleur.blue_student.client.block.TabletBlockRenderer;
import com.licht_meilleur.blue_student.client.others.GunTrainRenderer;
import com.licht_meilleur.blue_student.client.others.KisakiDragonRenderer;
import com.licht_meilleur.blue_student.client.others.ShirokoDroneRenderer;
import com.licht_meilleur.blue_student.client.others.TrainRenderer;
import com.licht_meilleur.blue_student.client.others.go_go_train.GoGoGunTrainRenderer;
import com.licht_meilleur.blue_student.client.others.go_go_train.GoGoTrainRenderer;
import com.licht_meilleur.blue_student.client.projectile.BulletRenderer;
import com.licht_meilleur.blue_student.client.projectile.GunTrainShellRenderer;
import com.licht_meilleur.blue_student.client.projectile.SonicBeamRenderer;
import com.licht_meilleur.blue_student.client.screen.CraftChamberScreen;
import com.licht_meilleur.blue_student.client.screen.StudentScreen;
import com.licht_meilleur.blue_student.client.screen.TabletScreen;
import com.licht_meilleur.blue_student.client.student_renderer.*;
import com.licht_meilleur.blue_student.client.transceiver.RallyPointRenderer;
import com.licht_meilleur.blue_student.client.transceiver.TransceiverClientInput;
import com.licht_meilleur.blue_student.clienthook.TabletScreenOpener;
import com.licht_meilleur.blue_student.neoforge.NeoForgeBlueStudentMod;
import com.licht_meilleur.blue_student.neoforge.client.network.BlueStudentNeoForgeClientNetwork;
import com.licht_meilleur.blue_student.neoforge.registry.NeoForgeModBlockEntities;
import com.licht_meilleur.blue_student.neoforge.registry.NeoForgeModEntities;
import com.licht_meilleur.blue_student.neoforge.registry.NeoForgeModScreenHandlers;
import com.licht_meilleur.blue_student.neoforge.registry.NeoForgeModStudents;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import org.joml.Quaternionf;

@EventBusSubscriber(
        modid = NeoForgeBlueStudentMod.MOD_ID,
        value = Dist.CLIENT
)
public final class NeoForgeBlueStudentClient {

    private NeoForgeBlueStudentClient() {
    }

    /*
     * =========================================================
     * クライアント初期化
     * =========================================================
     */



    @SubscribeEvent
    public static void clientSetup(
            FMLClientSetupEvent event
    ) {
        event.enqueueWork(
                () ->
                        TabletScreenOpener.bind(
                                TabletScreen::open
                        )
        );


    }

    /*
     * =========================================================
     * Entity・BlockEntity Renderer
     * =========================================================
     */

    @SubscribeEvent
    public static void registerRenderers(
            EntityRenderersEvent.RegisterRenderers event
    ) {
        NeoForgeBlueStudentMod.LOGGER.info(
                "[BlueStudentClient] Registering NeoForge renderers"
        );

        /*
         * 生徒
         */
        event.registerEntityRenderer(
                NeoForgeModStudents.SHIROKO.get(),
                ShirokoRenderer::new
        );

        event.registerEntityRenderer(
                NeoForgeModStudents.HOSHINO.get(),
                HoshinoRenderer::new
        );

        event.registerEntityRenderer(
                NeoForgeModStudents.HINA.get(),
                HinaRenderer::new
        );

        event.registerEntityRenderer(
                NeoForgeModStudents.KISAKI.get(),
                KisakiRenderer::new
        );

        event.registerEntityRenderer(
                NeoForgeModStudents.ALICE.get(),
                AliceRenderer::new
        );

        event.registerEntityRenderer(
                NeoForgeModStudents.MARIE.get(),
                MarieRenderer::new
        );

        event.registerEntityRenderer(
                NeoForgeModStudents.HIKARI.get(),
                HikariRenderer::new
        );

        event.registerEntityRenderer(
                NeoForgeModStudents.NOZOMI.get(),
                NozomiRenderer::new
        );

        event.registerEntityRenderer(
                NeoForgeModStudents.MIYU.get(),
                MiyuRenderer::new
        );

        /*
         * 生徒関連Entity
         */
        event.registerEntityRenderer(
                NeoForgeModEntities.KISAKI_DRAGON.get(),
                KisakiDragonRenderer::new
        );

        event.registerEntityRenderer(
                NeoForgeModEntities.SHIROKO_DRONE.get(),
                ShirokoDroneRenderer::new
        );

        /*
         * 列車
         */
        event.registerEntityRenderer(
                NeoForgeModEntities.TRAIN.get(),
                TrainRenderer::new
        );

        event.registerEntityRenderer(
                NeoForgeModEntities.GUN_TRAIN.get(),
                GunTrainRenderer::new
        );

        event.registerEntityRenderer(
                NeoForgeModEntities.GO_GO_TRAIN.get(),
                GoGoTrainRenderer::new
        );

        event.registerEntityRenderer(
                NeoForgeModEntities.GO_GO_GUN_TRAIN.get(),
                GoGoGunTrainRenderer::new
        );

        /*
         * Projectile
         */
        event.registerEntityRenderer(
                NeoForgeModEntities.STUDENT_BULLET.get(),
                BulletRenderer::new
        );

        event.registerEntityRenderer(
                NeoForgeModEntities.SONIC_BEAM.get(),
                SonicBeamRenderer::new
        );

        event.registerEntityRenderer(
                NeoForgeModEntities.GUN_TRAIN_SHELL.get(),
                GunTrainShellRenderer::new
        );

        /*
         * BlockEntity
         */
        event.registerBlockEntityRenderer(
                NeoForgeModBlockEntities.TABLET.get(),
                TabletBlockRenderer::new
        );

        event.registerBlockEntityRenderer(
                NeoForgeModBlockEntities.CRAFT_CHAMBER.get(),
                CraftChamberRenderer::new
        );

        event.registerBlockEntityRenderer(
                NeoForgeModBlockEntities.ONLY_BED.get(),
                OnlyBedRenderer::new
        );
    }

    /*
     * =========================================================
     * Menu Screen
     * =========================================================
     */

    @SubscribeEvent
    public static void registerScreens(
            RegisterMenuScreensEvent event
    ) {
        event.register(
                NeoForgeModScreenHandlers.STUDENT_MENU.get(),
                StudentScreen::new
        );

        event.register(
                NeoForgeModScreenHandlers.CRAFT_CHAMBER_MENU.get(),
                CraftChamberScreen::new
        );
    }

    /*
     * =========================================================
     * クライアント側Payload
     * =========================================================
     */

    @SubscribeEvent
    public static void registerClientPayloads(
            RegisterClientPayloadHandlersEvent event
    ) {
        BlueStudentNeoForgeClientNetwork
                .registerClientPayloads(
                        event
                );
    }

    @SubscribeEvent
    public static void registerKeyMappings(
            RegisterKeyMappingsEvent event
    ) {
        event.register(
                TransceiverClientInput.OPEN_MENU
        );
    }

    @SubscribeEvent
    public static void clientTick(
            ClientTickEvent.Post event
    ) {
        TransceiverClientInput.tick(
                Minecraft.getInstance()
        );
    }

    @SubscribeEvent
    public static void submitRallyPoint(
            SubmitCustomGeometryEvent event
    ) {

        var camera =
                event.getLevelRenderState()
                        .cameraRenderState;

        RallyPointRenderer.submit(
                event.getPoseStack(),
                event.getSubmitNodeCollector(),
                camera.pos,
                new Quaternionf(camera.orientation)
        );
    }
}