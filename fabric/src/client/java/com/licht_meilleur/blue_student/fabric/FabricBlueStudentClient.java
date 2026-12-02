package com.licht_meilleur.blue_student.fabric;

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
import com.licht_meilleur.blue_student.fabric.network.BlueStudentFabricClientNetwork;
import com.licht_meilleur.blue_student.registry.ModBlockEntities;
import com.licht_meilleur.blue_student.registry.ModEntities;
import com.licht_meilleur.blue_student.registry.ModScreenHandlers;
import com.licht_meilleur.blue_student.registry.ModStudents;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.entity.EntityRenderers;
import org.joml.Quaternionf;

public class FabricBlueStudentClient
        implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        System.out.println(
                "[BlueStudent] onInitializeClient PRINT"
        );

        TabletScreenOpener.bind(
                TabletScreen::open
        );

        // 生徒
        EntityRenderers.register(
                ModStudents.SHIROKO,
                ShirokoRenderer::new
        );

        EntityRenderers.register(
                ModStudents.HOSHINO,
                HoshinoRenderer::new
        );

        EntityRenderers.register(
                ModStudents.HINA,
                HinaRenderer::new
        );

        EntityRenderers.register(
                ModStudents.KISAKI,
                KisakiRenderer::new
        );

        EntityRenderers.register(
                ModStudents.ALICE,
                AliceRenderer::new
        );

        EntityRenderers.register(
                ModStudents.MARIE,
                MarieRenderer::new
        );

        EntityRenderers.register(
                ModStudents.HIKARI,
                HikariRenderer::new
        );

        EntityRenderers.register(
                ModStudents.NOZOMI,
                NozomiRenderer::new
        );

        EntityRenderers.register(
                ModStudents.MIYU,
                MiyuRenderer::new
        );

        // その他のEntity
        EntityRenderers.register(
                ModEntities.KISAKI_DRAGON,
                KisakiDragonRenderer::new
        );

        EntityRenderers.register(
                ModEntities.SHIROKO_DRONE,
                ShirokoDroneRenderer::new
        );

        EntityRenderers.register(
                ModEntities.TRAIN,
                TrainRenderer::new
        );

        EntityRenderers.register(
                ModEntities.GUN_TRAIN,
                GunTrainRenderer::new
        );

        EntityRenderers.register(
                ModEntities.GO_GO_TRAIN,
                GoGoTrainRenderer::new
        );

        EntityRenderers.register(
                ModEntities.GO_GO_GUN_TRAIN,
                GoGoGunTrainRenderer::new
        );

        EntityRenderers.register(
                ModEntities.STUDENT_BULLET,
                BulletRenderer::new
        );

        EntityRenderers.register(
                ModEntities.SONIC_BEAM,
                SonicBeamRenderer::new
        );

        EntityRenderers.register(
                ModEntities.GUN_TRAIN_SHELL,
                GunTrainShellRenderer::new
        );

        // BlockEntity
        BlockEntityRenderers.register(
                ModBlockEntities.TABLET,
                TabletBlockRenderer::new
        );

        BlockEntityRenderers.register(
                ModBlockEntities.CRAFT_CHAMBER,
                CraftChamberRenderer::new
        );

        BlockEntityRenderers.register(
                ModBlockEntities.ONLY_BED,
                OnlyBedRenderer::new
        );

        // メニュー画面
        MenuScreens.register(
                ModScreenHandlers.STUDENT_MENU,
                StudentScreen::new
        );

        MenuScreens.register(
                ModScreenHandlers.CRAFT_CHAMBER_MENU,
                CraftChamberScreen::new
        );



        BlueStudentFabricClientNetwork.init();


        /*
         * トランシーバーキー登録。
         */
        KeyMappingHelper.registerKeyMapping(
                TransceiverClientInput.OPEN_MENU
        );

        /*
         * 共通クライアント入力処理。
         */
        ClientTickEvents.END_CLIENT_TICK.register(
                TransceiverClientInput::tick
        );

        LevelRenderEvents.COLLECT_SUBMITS.register(
                context -> {

                    var camera =
                            context.levelState()
                                    .cameraRenderState;

                    RallyPointRenderer.submit(
                            context.poseStack(),
                            context.submitNodeCollector(),
                            camera.pos,
                            new Quaternionf(camera.orientation)
                    );
                }
        );





    }
}