package com.licht_meilleur.blue_student.client.transceiver;

import com.licht_meilleur.blue_student.BlueStudentMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

public final class RallyPointRenderer {

    private static final Identifier TEXTURE =
            BlueStudentMod.id(
                    "textures/gui/rally_point_arrow.png"
            );

    /*
     * 矢印の大きさ。
     * 1.0で1ブロック分。
     */
    private static final float SIZE = 0.75F;

    /*
     * 矢印の表示高度。
     */
    private static final double HEIGHT = 1.2D;

    /*
     * 上下に浮遊する幅と速度。
     */
    private static final double BOB_AMPLITUDE = 0.12D;

    private static final double BOB_SPEED = 2.5D;

    /*
     * 不透明度。
     * 255 = 完全に不透明。
     */
    private static final int ALPHA = 192;

    /*
     * 最大描画距離。
     */
    private static final double MAX_DISTANCE = 96.0D;

    private static final int FULL_BRIGHT = 0x00F000F0;

    private RallyPointRenderer() {
    }

    public static void submit(
            PoseStack poseStack,
            SubmitNodeCollector collector,
            Vec3 cameraPosition,
            Quaternionf cameraRotation
    ) {

        BlockPos target =
                TransceiverClientState
                        .getTargetPosition();

        if (target == null) {
            return;
        }

        Vec3 center =
                Vec3.atBottomCenterOf(target);

        if (center.distanceToSqr(cameraPosition)
                > MAX_DISTANCE * MAX_DISTANCE) {
            return;
        }

        /*
         * 滑らかな上下移動。
         */
        double time =
                System.nanoTime()
                        / 1_000_000_000.0D;

        double bob =
                Math.sin(time * BOB_SPEED)
                        * BOB_AMPLITUDE;

        double x =
                center.x - cameraPosition.x;

        double y =
                center.y
                        + HEIGHT
                        + bob
                        - cameraPosition.y;

        double z =
                center.z - cameraPosition.z;

        poseStack.pushPose();

        try {

            poseStack.translate(x, y, z);

            /*
             * 常にカメラを向くビルボード。
             */
            poseStack.mulPose(cameraRotation);

            collector.submitCustomGeometry(
                    poseStack,
                    RenderTypes.entityTranslucent(TEXTURE),

                    RallyPointRenderer::drawArrow
            );

        } finally {

            poseStack.popPose();
        }
    }

    private static void drawArrow(
            PoseStack.Pose pose,
            VertexConsumer buffer
    ) {
        float half = SIZE * 0.5F;

        vertex(
                pose, buffer,
                -half, -half,
                0.0F, 1.0F
        );

        vertex(
                pose, buffer,
                half, -half,
                1.0F, 1.0F
        );

        vertex(
                pose, buffer,
                half, half,
                1.0F, 0.0F
        );

        vertex(
                pose, buffer,
                -half, half,
                0.0F, 0.0F
        );
    }

    private static void vertex(
            PoseStack.Pose pose,
            VertexConsumer buffer,
            float x,
            float y,
            float u,
            float v
    ) {

        buffer.addVertex(
                        pose.pose(),
                        x,
                        y,
                        0.0F
                )
                .setColor(
                        255,
                        255,
                        255,
                        ALPHA
                )
                .setUv(u, v)
                .setOverlay(
                        OverlayTexture.NO_OVERLAY
                )
                .setLight(FULL_BRIGHT)
                .setNormal(
                        pose,
                        0.0F,
                        0.0F,
                        1.0F
                );
    }
}