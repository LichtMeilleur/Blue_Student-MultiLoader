package com.licht_meilleur.blue_student.client.student_model;

import com.geckolib.renderer.base.GeoRenderState;
import com.licht_meilleur.blue_student.BlueStudentMod;
import com.licht_meilleur.blue_student.client.BaseStudentModel;
import com.licht_meilleur.blue_student.client.StudentRenderTickets;
import com.licht_meilleur.blue_student.entity.MiyuEntity;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

public class MiyuModel
        extends BaseStudentModel<MiyuEntity> {

    private static final Identifier NORMAL_TEXTURE =
            BlueStudentMod.id(
                    "textures/entity/miyu.png"
            );

    private static final Identifier GHOSTING_TEXTURE =
            BlueStudentMod.id(
                    "textures/entity/miyu_ghosting.png"
            );

    public MiyuModel() {
        super(
                "miyu",
                "textures/entity/miyu.png",
                "miyu"
        );
    }

    @Override
    public Identifier getTextureResource(
            GeoRenderState renderState
    ) {
        boolean ghosting =
                renderState.getOrDefaultGeckolibData(
                        StudentRenderTickets.MIYU_GHOSTING,
                        false
                );

        return ghosting
                ? GHOSTING_TEXTURE
                : NORMAL_TEXTURE;
    }

    @Override
    public RenderType getRenderType(
            GeoRenderState renderState,
            Identifier texture
    ) {
        boolean ghosting =
                renderState.getOrDefaultGeckolibData(
                        StudentRenderTickets.MIYU_GHOSTING,
                        false
                );

        return ghosting
                ? RenderTypes.entityTranslucent(texture)
                : super.getRenderType(renderState, texture);
    }
}