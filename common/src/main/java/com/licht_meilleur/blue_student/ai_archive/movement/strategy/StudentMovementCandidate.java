package com.licht_meilleur.blue_student.ai_archive.movement.strategy;

import net.minecraft.world.phys.Vec3;

public record StudentMovementCandidate(

        Vec3 position,

        double score,

        String reason

) {

    public StudentMovementCandidate addScore(double value) {

        return new StudentMovementCandidate(

                position,

                score + value,

                reason
        );
    }
}