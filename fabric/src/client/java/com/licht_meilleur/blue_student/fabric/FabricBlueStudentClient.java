package com.licht_meilleur.blue_student.fabric;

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
import com.licht_meilleur.blue_student.client.student_renderer.AliceRenderer;
import com.licht_meilleur.blue_student.client.student_renderer.HikariRenderer;
import com.licht_meilleur.blue_student.client.student_renderer.HinaRenderer;
import com.licht_meilleur.blue_student.client.student_renderer.HoshinoRenderer;
import com.licht_meilleur.blue_student.client.student_renderer.KisakiRenderer;
import com.licht_meilleur.blue_student.client.student_renderer.MarieRenderer;
import com.licht_meilleur.blue_student.client.student_renderer.NozomiRenderer;
import com.licht_meilleur.blue_student.client.student_renderer.ShirokoRenderer;
import com.licht_meilleur.blue_student.clienthook.TabletScreenOpener;
import com.licht_meilleur.blue_student.fabric.network.BlueStudentFabricClientNetwork;
import com.licht_meilleur.blue_student.registry.ModBlockEntities;
import com.licht_meilleur.blue_student.registry.ModEntities;
import com.licht_meilleur.blue_student.registry.ModScreenHandlers;
import com.licht_meilleur.blue_student.registry.ModStudents;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.entity.EntityRenderers;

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
    }
}