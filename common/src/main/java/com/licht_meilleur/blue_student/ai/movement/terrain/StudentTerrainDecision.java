package com.licht_meilleur.blue_student.ai.movement.terrain;

import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public record StudentTerrainDecision(

        StudentTerrainAction action,

        Vec3 target,

        double speedMultiplier,

        String reason,

        @Nullable Vec3 actionStart

) {

    /*
     * 既存の地形パターンとの互換性。
     */
    public StudentTerrainDecision(
            StudentTerrainAction action,
            Vec3 target,
            double speedMultiplier,
            String reason
    ) {

        this(
                action,
                target,
                speedMultiplier,
                reason,
                null
        );
    }

    public static StudentTerrainDecision walk(
            Vec3 target,
            String reason
    ) {

        return new StudentTerrainDecision(
                StudentTerrainAction.WALK,
                target,
                1.0D,
                reason
        );
    }

    public static StudentTerrainDecision jump(
            Vec3 target,
            String reason
    ) {

        return new StudentTerrainDecision(
                StudentTerrainAction.JUMP,
                target,
                1.08D,
                reason
        );
    }

    public static StudentTerrainDecision drop(
            Vec3 target,
            String reason
    ) {

        return new StudentTerrainDecision(
                StudentTerrainAction.DROP,
                target,
                1.0D,
                reason
        );
    }

    public static StudentTerrainDecision climb(
            Vec3 target,
            String reason
    ) {

        return new StudentTerrainDecision(
                StudentTerrainAction.CLIMB,
                target,
                0.9D,
                reason
        );
    }

    /*
     * 登攀開始地点と出口を指定する。
     */
    public static StudentTerrainDecision climb(
            Vec3 start,
            Vec3 target,
            String reason
    ) {

        return new StudentTerrainDecision(
                StudentTerrainAction.CLIMB,
                target,
                0.9D,
                reason,
                start
        );
    }

    public static StudentTerrainDecision blocked(
            Vec3 target,
            String reason
    ) {

        return new StudentTerrainDecision(
                StudentTerrainAction.BLOCKED,
                target,
                0.0D,
                reason
        );
    }
}