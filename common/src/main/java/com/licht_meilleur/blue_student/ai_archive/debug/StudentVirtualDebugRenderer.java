package com.licht_meilleur.blue_student.ai_archive.debug;

import com.licht_meilleur.blue_student.ai_archive.simulation.StudentMovementSimulation;
import com.licht_meilleur.blue_student.ai_archive.simulation.StudentVirtualEntity;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;

import net.minecraft.server.level.ServerLevel;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import net.minecraft.world.phys.Vec3;

public final class StudentVirtualDebugRenderer {

    /*
     * デバッグ表示のON/OFF。
     */
    public static final boolean ENABLED = true;

    private StudentVirtualDebugRenderer() {
    }

    /*
     * 仮想生徒の身体を表示する。
     */
    public static void render(

            ServerLevel level,

            StudentVirtualEntity body,

            StudentMovementSimulation.Status status

    ) {

        if (!ENABLED) {

            return;
        }

        BlockState appearance = switch (status) {

            /*
             * 思考・探索中。
             */
            case SEARCHING ->
                    Blocks.VERDANT_FROGLIGHT
                            .defaultBlockState();

            /*
             * 最接近地点を発見。
             */
            case FOUND ->
                    Blocks.DIAMOND_BLOCK
                            .defaultBlockState();

            /*
             * 待機・失敗。
             */
            case WAITING, FAILED ->
                    Blocks.REDSTONE_BLOCK
                            .defaultBlockState();

            case IDLE ->
                    Blocks.PEARLESCENT_FROGLIGHT
                            .defaultBlockState();
        };

        Vec3 position =
                body.getPosition();

        double halfWidth =
                body.getWidth() * 0.5D;

        double height =
                body.getHeight();

        BlockParticleOption particle =
                new BlockParticleOption(

                        ParticleTypes.BLOCK,

                        appearance
                );

        /*
         * 身体の下端・中央・上端を表示。
         */
        for (int layer = 0; layer <= 2; layer++) {

            double y =

                    position.y

                            + height * layer / 2.0D;

            drawSquare(

                    level,

                    particle,

                    position.x,

                    y,

                    position.z,

                    halfWidth
            );
        }

        /*
         * 身体の縦方向の四隅。
         */
        for (int sx : new int[]{-1, 1}) {

            for (int sz : new int[]{-1, 1}) {

                for (int i = 1; i < 8; i++) {

                    spawn(

                            level,

                            particle,

                            position.x + halfWidth * sx,

                            position.y + height * i / 8.0D,

                            position.z + halfWidth * sz
                    );
                }
            }
        }
    }

    private static void drawSquare(

            ServerLevel level,

            BlockParticleOption particle,

            double x,

            double y,

            double z,

            double radius

    ) {

        for (int i = 0; i <= 3; i++) {

            double offset =

                    -radius

                            + radius * 2.0D * i / 3.0D;

            spawn(

                    level,

                    particle,

                    x + offset,

                    y,

                    z - radius
            );

            spawn(

                    level,

                    particle,

                    x + offset,

                    y,

                    z + radius
            );

            spawn(

                    level,

                    particle,

                    x - radius,

                    y,

                    z + offset
            );

            spawn(

                    level,

                    particle,

                    x + radius,

                    y,

                    z + offset
            );
        }
    }

    /*
     * 確定した移動経路を表示する。
     */
    public static void renderRoute(

            ServerLevel level,

            StudentMovementSimulation.Result result

    ) {

        if (!ENABLED) {

            return;
        }

        for (var step : result.steps()) {

            Vec3 from = step.from();

            Vec3 to = step.to();

            Vec3 difference =
                    to.subtract(from);

            int samples = Math.max(

                    1,

                    (int) Math.ceil(
                            difference.length() / 0.5D
                    )
            );

            for (int i = 0; i <= samples; i++) {

                Vec3 point = from.add(

                        difference.scale(
                                (double) i / samples
                        )
                );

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
    }

    /*
     * 仮想リードを表示する。
     */
    public static void renderTether(

            ServerLevel level,

            Vec3 virtualPosition,

            Vec3 ownerPosition

    ) {

        if (!ENABLED) {

            return;
        }

        Vec3 from =
                virtualPosition.add(
                        0.0D, 1.0D, 0.0D
                );

        Vec3 to =
                ownerPosition.add(
                        0.0D, 1.0D, 0.0D
                );

        Vec3 difference =
                to.subtract(from);

        int samples = Math.max(

                1,

                Math.min(

                        64,

                        (int) Math.ceil(
                                difference.length() / 1.5D
                        )
                )
        );

        for (int i = 0; i <= samples; i++) {

            Vec3 point = from.add(

                    difference.scale(
                            (double) i / samples
                    )
            );

            level.sendParticles(

                    ParticleTypes.END_ROD,

                    point.x,

                    point.y,

                    point.z,

                    1,

                    0.0D,

                    0.0D,

                    0.0D,

                    0.0D
            );
        }
    }

    private static void spawn(

            ServerLevel level,

            BlockParticleOption particle,

            double x,

            double y,

            double z

    ) {

        level.sendParticles(

                particle,

                x,

                y,

                z,

                1,

                0.0D,

                0.0D,

                0.0D,

                0.0D
        );
    }
}