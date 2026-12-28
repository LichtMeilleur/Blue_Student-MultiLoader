package com.licht_meilleur.blue_student.ai_archive.vision.terrain;

import net.minecraft.core.BlockPos;

import java.util.Set;

public record StudentTerrainFeaturePoint(

        BlockPos position,

        Set<StudentTerrainFeature> features

) {

    public StudentTerrainFeaturePoint {

        position = position.immutable();

        features = Set.copyOf(features);
    }

    public boolean has(
            StudentTerrainFeature feature
    ) {

        return features.contains(feature);
    }

    public boolean hasAll(
            Set<StudentTerrainFeature> required
    ) {

        return features.containsAll(required);
    }
}