package com.licht_meilleur.blue_student.client.layer;

import com.geckolib.cache.model.GeoBone;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.layer.builtin.BlockAndItemGeoLayer;
import com.licht_meilleur.blue_student.client.StudentRenderer;
import com.licht_meilleur.blue_student.client.StudentRenderTickets;
import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public class StudentEatingItemLayer<
        T extends AbstractStudentEntity,
        R extends LivingEntityRenderState & GeoRenderState
        > extends BlockAndItemGeoLayer<T, Void, R> {

    /*
     * Blockbench側の食事アイテム描画ボーン。
     */
    public static final String EAT_ITEM_BONE =
            "eat_item_locator";

    /*
     * 描画位置の調整。
     */
    private static final float OFFSET_X = 0.0F;
    private static final float OFFSET_Y = 0.0F;
    private static final float OFFSET_Z = 0.0F;

    /*
     * 描画角度の調整。
     */
    private static final float ROTATION_X = 0.0F;
    private static final float ROTATION_Y = 0.0F;
    private static final float ROTATION_Z = 0.0F;

    /*
     * アイテムの描画サイズ。
     */
    private static final float ITEM_SCALE = 0.5F;

    private static final ItemDisplayContext DISPLAY_CONTEXT =
            ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;

    public StudentEatingItemLayer(
            EntityRendererProvider.Context context,
            StudentRenderer<T, R> renderer
    ) {
        super(context, renderer);
    }

    @Override
    public void addRenderData(
            T animatable,
            Void relatedObject,
            R renderState,
            float partialTick
    ) {
        ItemStack stack =
                animatable.getEatingStackForRender();

        /*
         * 食事中のアイテムをRenderStateへ保存。
         */
        renderState.addGeckolibData(
                StudentRenderTickets.EATING_STACK,
                stack.copy()
        );

        /*
         * GeckoLibのアイテム描画情報を登録。
         */
        renderState.addGeckolibData(
                CONTENTS,
                getRelevantBones(
                        animatable,
                        relatedObject,
                        renderState,
                        partialTick
                )
        );
    }

    @Override
    protected List<RenderData> getRelevantBones(
            T animatable,
            Void relatedObject,
            R renderState,
            float partialTick
    ) {
        ItemStack stack =
                renderState.getGeckolibData(
                        StudentRenderTickets.EATING_STACK
                );

        /*
         * 食事中でなければ描画しない。
         */
        if (stack == null || stack.isEmpty()) {
            return List.of();
        }

        /*
         * Minecraftのアイテム描画状態を生成。
         */
        ItemStackRenderState itemState =
                new ItemStackRenderState();

        this.itemModelResolver.updateForLiving(
                itemState,
                stack,
                DISPLAY_CONTEXT,
                animatable
        );

        if (itemState.isEmpty()) {
            return List.of();
        }

        /*
         * 指定ボーンにアイテムを関連付ける。
         */
        return List.of(
                RenderData.item(
                        EAT_ITEM_BONE,
                        DISPLAY_CONTEXT,
                        itemState
                )
        );
    }

    @Override
    protected void submitItemStackRender(
            PoseStack poseStack,
            GeoBone bone,
            ItemStackRenderState stackState,
            ItemDisplayContext displayContext,
            R renderState,
            SubmitNodeCollector renderTasks,
            int packedLight
    ) {
        poseStack.pushPose();

        /*
         * 描画位置。
         */
        poseStack.translate(
                OFFSET_X,
                OFFSET_Y,
                OFFSET_Z
        );

        /*
         * 描画角度。
         */
        poseStack.mulPose(
                Axis.XP.rotationDegrees(ROTATION_X)
        );

        poseStack.mulPose(
                Axis.YP.rotationDegrees(ROTATION_Y)
        );

        poseStack.mulPose(
                Axis.ZP.rotationDegrees(ROTATION_Z)
        );

        /*
         * 描画サイズ。
         */
        poseStack.scale(
                ITEM_SCALE,
                ITEM_SCALE,
                ITEM_SCALE
        );

        super.submitItemStackRender(
                poseStack,
                bone,
                stackState,
                displayContext,
                renderState,
                renderTasks,
                packedLight
        );

        poseStack.popPose();
    }
}