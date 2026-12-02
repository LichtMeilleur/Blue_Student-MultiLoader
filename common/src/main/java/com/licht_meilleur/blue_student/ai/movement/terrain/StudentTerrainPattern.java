package com.licht_meilleur.blue_student.ai.movement.terrain;

import org.jetbrains.annotations.Nullable;

public interface StudentTerrainPattern {

    @Nullable
    StudentTerrainDecision analyze(
            StudentTerrainContext context
    );
}