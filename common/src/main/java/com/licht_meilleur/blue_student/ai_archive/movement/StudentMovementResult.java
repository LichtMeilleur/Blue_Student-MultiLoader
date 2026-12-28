package com.licht_meilleur.blue_student.ai_archive.movement;

import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

public record StudentMovementResult(

        Status status,

        @Nullable StudentMovementPurpose purpose,

        @Nullable Vec3 destination,

        double remainingDistance,

        String reason

) {

    public enum Status {

        IDLE,

        THINKING,

        MOVING,

        TERRAIN_MOVING,

        WAITING,

        ARRIVED,

        FAILED
    }

    public static StudentMovementResult idle() {

        return new StudentMovementResult(

                Status.IDLE,

                null,

                null,

                0.0D,

                "idle"
        );
    }

    public boolean isMoving() {

        return status == Status.MOVING

                || status == Status.TERRAIN_MOVING;
    }

    public boolean isTerrainMoving() {

        return status == Status.TERRAIN_MOVING;
    }

    public boolean isArrived() {

        return status == Status.ARRIVED;
    }

    public boolean isFailed() {

        return status == Status.FAILED;
    }

    public boolean isBusy() {

        return status == Status.THINKING

                || status == Status.MOVING

                || status == Status.TERRAIN_MOVING

                || status == Status.WAITING;
    }
}