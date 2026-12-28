package com.licht_meilleur.blue_student.ai_archive.movement.graph;

import com.licht_meilleur.blue_student.ai_archive.vision.terrain.StudentTerrainFeature;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

public record StudentTerrainNode(

        BlockPos floor,

        Set<StudentTerrainFeature> features

) {

    public StudentTerrainNode {

        floor = floor.immutable();

        features = Set.copyOf(features);
    }

    public Vec3 position() {

        return new Vec3(

                floor.getX() + 0.5D,

                floor.getY() + 1.0D,

                floor.getZ() + 0.5D
        );
    }

    public boolean has(
            StudentTerrainFeature feature
    ) {

        return features.contains(feature);
    }

    public boolean isNarrow() {

        return has(
                StudentTerrainFeature.NARROW_FOOTING
        );
    }

    public boolean isOpen() {

        return has(
                StudentTerrainFeature.OPEN_FOOTING
        );
    }

    public boolean isDangerous() {

        return has(
                StudentTerrainFeature.DANGEROUS
        );
    }

    public boolean isUnconfirmed() {

        return has(
                StudentTerrainFeature.UNCONFIRMED
        );
    }
}