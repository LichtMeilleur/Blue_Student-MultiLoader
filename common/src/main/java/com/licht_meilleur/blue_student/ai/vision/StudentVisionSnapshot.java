package com.licht_meilleur.blue_student.ai.vision;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;

public record StudentVisionSnapshot(

        Vec3 eyePosition,

        Vec3 forward,

        StudentVisionProfile profile,

        long gameTime,

        List<StudentVisionLayer> layers,

        Map<BlockPos, Short> observedBlocks,

        int rayCount,

        long voxelChecks,

        long elapsedNanos

) {

    public StudentVisionSnapshot {

        layers = List.copyOf(layers);

        observedBlocks = Map.copyOf(
                observedBlocks
        );
    }

    public int observedBlockCount() {

        return observedBlocks.size();
    }

    public double elapsedMillis() {

        return elapsedNanos / 1_000_000.0D;
    }
}