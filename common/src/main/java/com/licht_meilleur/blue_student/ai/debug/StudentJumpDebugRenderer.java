package com.licht_meilleur.blue_student.ai.debug;

import com.licht_meilleur.blue_student.ai.movement.terrain.jump.StudentJumpTrajectory;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public final class StudentJumpDebugRenderer {

    private StudentJumpDebugRenderer() {
    }

    public static void showPrediction(

            PathfinderMob mob,

            StudentJumpTrajectory trajectory

    ) {

        if (!StudentAiDebug.TERRAIN_JUMP_PARTICLES
                || !(mob.level() instanceof ServerLevel level)) {

            return;
        }

        List<Vec3> points = trajectory.points();

        /*
         * 予測軌道を緑のパーティクルで表示。
         */
        for (int i = 1; i < points.size(); i++) {

            Vec3 from = points.get(i - 1);

            Vec3 to = points.get(i);

            for (int step = 0; step < 3; step++) {

                Vec3 point =
                        from.lerp(to, step / 3.0D);

                level.sendParticles(

                        ParticleTypes.HAPPY_VILLAGER,

                        point.x,

                        point.y + 0.15D,

                        point.z,

                        1,

                        0.0D,

                        0.0D,

                        0.0D,

                        0.0D
                );
            }
        }

        /*
         * 予測着地点。
         */
        Vec3 landing = trajectory.landingPosition();

        level.sendParticles(

                ParticleTypes.HAPPY_VILLAGER,

                landing.x,

                landing.y + 0.10D,

                landing.z,

                12,

                0.20D,

                0.03D,

                0.20D,

                0.0D
        );
    }

    /*
     * 実際の通過位置を白い粒子で表示。
     */
    public static void showActualPosition(
            PathfinderMob mob
    ) {

        if (!StudentAiDebug.TERRAIN_JUMP_PARTICLES
                || !(mob.level() instanceof ServerLevel level)) {

            return;
        }

        level.sendParticles(

                ParticleTypes.END_ROD,

                mob.getX(),

                mob.getY() + 0.15D,

                mob.getZ(),

                1,

                0.0D,

                0.0D,

                0.0D,

                0.0D
        );
    }
}