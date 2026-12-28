package com.licht_meilleur.blue_student.ai_archive.vision.terrain;

import net.minecraft.core.BlockPos;

public record StudentTerrainTransition(

        Type type,

        BlockPos targetFloor,

        int heightDifference

) {

    public enum Type {

        WALK,

        STEP_UP,

        STEP_DOWN,

        DROP_CANDIDATE,

        CLIMB_CANDIDATE,

        GAP_CANDIDATE,

        BLOCKED,

        DANGEROUS,

        UNKNOWN
    }

    public boolean isWalkCandidate() {

        return type == Type.WALK

                || type == Type.STEP_UP

                || type == Type.STEP_DOWN;
    }

    public boolean hasKnownDestination() {

        return targetFloor != null;
    }

    public static StudentTerrainTransition unknown() {

        return new StudentTerrainTransition(

                Type.UNKNOWN,

                null,

                0
        );
    }
}