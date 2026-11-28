package com.licht_meilleur.blue_student.client.transceiver;

import com.licht_meilleur.blue_student.BlueStudentMod;
import com.licht_meilleur.blue_student.network.BlueStudentNetwork;
import com.licht_meilleur.blue_student.registry.ModItems;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

public final class TransceiverClientInput {

    private static final KeyMapping.Category CATEGORY =
            KeyMapping.Category.register(
                    BlueStudentMod.id("controls")
            );

    public static final KeyMapping OPEN_MENU =
            new KeyMapping(
                    "key.blue_student.open_transceiver",
                    InputConstants.Type.KEYSYM,
                    GLFW.GLFW_KEY_O,
                    CATEGORY
            );

    private static boolean attackWasDown = false;

    private static Object lastConnection = null;

    private TransceiverClientInput() {
    }

    public static boolean isHoldingTransceiver(
            Minecraft mc
    ) {
        if (mc.player == null) {
            return false;
        }

        return mc.player.getMainHandItem()
                .is(ModItems.TRANSCEIVER)

                || mc.player.getOffhandItem()
                .is(ModItems.TRANSCEIVER);
    }

    public static void tick(Minecraft mc) {

        /*
         * 別のサーバーやワールドへ接続した際、
         * 前のワールドの描画データを破棄。
         */
        Object connection = mc.getConnection();

        if (connection != lastConnection) {

            TransceiverClientState.clear();

            lastConnection = connection;

            attackWasDown = false;
        }

        boolean canOperate =
                mc.player != null
                        && mc.level != null
                        && mc.screen == null
                        && !mc.player.isSpectator()
                        && isHoldingTransceiver(mc);

        /*
         * Oキー入力。
         */
        boolean openPressed = false;

        while (OPEN_MENU.consumeClick()) {

            openPressed = true;
        }

        if (canOperate && openPressed) {

            BlueStudentNetwork
                    .sendRequestOpenTransceiver();
        }

        /*
         * 左クリックの押し始めを検知。
         *
         * keyAttackを参照するため、
         * 攻撃キーの設定変更にも対応できる。
         */
        boolean attackDown =
                mc.options.keyAttack.isDown();

        if (canOperate
                && attackDown
                && !attackWasDown) {

            BlueStudentNetwork
                    .sendClearTransceiverTarget();
        }

        attackWasDown = attackDown;
    }
}