package com.licht_meilleur.blue_student.ai_archive.movement;

import com.licht_meilleur.blue_student.ai.movement.StudentMovementMode;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

public record StudentMovementRequest(

        StudentMovementPurpose purpose,

        @Nullable Vec3 destination,

        @Nullable LivingEntity referenceEntity,

        double preferredDistance,

        double arrivalDistance,

        StudentMovementMode movementMode,

        boolean allowJump,

        boolean allowClimb,

        boolean allowDrop

) {

    /*
     * 座標指定による移動要求。
     */
    public static StudentMovementRequest moveTo(

            StudentMovementPurpose purpose,

            Vec3 destination,

            double arrivalDistance,

            StudentMovementMode mode

    ) {

        return new StudentMovementRequest(

                purpose,

                destination,

                null,

                0.0D,

                arrivalDistance,

                mode,

                true,

                true,

                true
        );
    }

    /*
     * 対象Entityを基準とする移動要求。
     */
    public static StudentMovementRequest relativeTo(

            StudentMovementPurpose purpose,

            LivingEntity reference,

            double preferredDistance,

            StudentMovementMode mode

    ) {

        return new StudentMovementRequest(

                purpose,

                null,

                reference,

                preferredDistance,

                0.8D,

                mode,

                true,

                true,

                true
        );
    }

    /*
     * 特殊地形移動の許可設定。
     */
    public StudentMovementRequest withTerrainPermission(

            boolean jump,

            boolean climb,

            boolean drop

    ) {

        return new StudentMovementRequest(

                purpose,

                destination,

                referenceEntity,

                preferredDistance,

                arrivalDistance,

                movementMode,

                jump,

                climb,

                drop
        );
    }

    /*
     * 移動速度の変更。
     */
    public StudentMovementRequest withMovementMode(
            StudentMovementMode mode
    ) {

        return new StudentMovementRequest(

                purpose,

                destination,

                referenceEntity,

                preferredDistance,

                arrivalDistance,

                mode,

                allowJump,

                allowClimb,

                allowDrop
        );
    }
}