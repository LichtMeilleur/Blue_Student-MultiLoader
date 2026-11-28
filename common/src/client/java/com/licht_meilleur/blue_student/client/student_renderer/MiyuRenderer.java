package com.licht_meilleur.blue_student.client.student_renderer;

import com.geckolib.renderer.base.GeoRenderState;
import com.licht_meilleur.blue_student.client.StudentRenderTickets;
import com.licht_meilleur.blue_student.client.StudentRenderer;
import com.licht_meilleur.blue_student.client.student_model.MiyuModel;
import com.licht_meilleur.blue_student.entity.MiyuEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

public class MiyuRenderer<
        R extends LivingEntityRenderState
                & GeoRenderState
        > extends StudentRenderer<MiyuEntity, R> {

    public MiyuRenderer(
            EntityRendererProvider.Context context
    ) {
        super(
                context,
                new MiyuModel(),
                0.4F
        );
    }

    /*
     * Entity側のゴースティング状態を
     * RenderStateへ格納する。
     */
    @Override
    public void addRenderData(
            MiyuEntity animatable,
            Void relatedObject,
            R renderState,
            float partialTick
    ) {
        super.addRenderData(
                animatable,
                relatedObject,
                renderState,
                partialTick
        );

        renderState.addGeckolibData(
                StudentRenderTickets.MIYU_GHOSTING,
                animatable.isGhosting()
        );
    }

    /*
     * ゴースティング中だけ
     * アルファ透過対応のRenderTypeへ切り替える。
     */
    @Override
    public RenderType getRenderType(
            R renderState,
            Identifier texture
    ) {
        boolean ghosting =
                renderState.getOrDefaultGeckolibData(
                        StudentRenderTickets.MIYU_GHOSTING,
                        false
                );

        if (ghosting) {
            return RenderTypes.entityTranslucent(
                    texture
            );
        }

        return super.getRenderType(
                renderState,
                texture
        );
    }
}