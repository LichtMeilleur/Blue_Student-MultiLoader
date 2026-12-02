package com.licht_meilleur.blue_student.ai.movement.terrain;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

public final class StudentTerrainMonitor {

    /*
     * 最低限の前方確認距離。
     */
    private static final double MIN_LOOK_AHEAD = 1.0D;

    /*
     * 高速移動時の確認距離上限。
     */
    private static final double MAX_LOOK_AHEAD = 2.0D;

    private static final double SAMPLE_INTERVAL = 0.25D;

    private final StudentTerrainSensor terrainSensor =
            new StudentTerrainSensor();

    /*
     * null:
     * 通常移動を継続できる。
     *
     * JUMP / CLIMB / DROP:
     * 特殊移動に切り替える。
     *
     * BLOCKED:
     * 危険なので通常移動を停止する。
     */
    @Nullable
    public StudentTerrainDecision inspect(

            PathfinderMob mob,

            Vec3 movementDirection

    ) {

        if (!mob.onGround()) {

            return null;
        }

        Vec3 direction = new Vec3(

                movementDirection.x,

                0.0D,

                movementDirection.z

        ).normalize();

        if (direction.lengthSqr() < 1.0E-6D) {

            return null;
        }

        double currentSpeed =
                mob.getDeltaMovement()
                        .horizontalDistance();

        /*
         * 走行速度に応じて前方確認距離を広げる。
         */
        double lookAhead = Math.min(

                MAX_LOOK_AHEAD,

                Math.max(

                        MIN_LOOK_AHEAD,

                        currentSpeed * 3.0D
                                + mob.getBbWidth() * 0.5D
                )
        );

        if (!hasUnsafeGroundAhead(
                mob,
                direction,
                lookAhead
        )) {

            return null;
        }

        /*
         * 危険地形を発見したので、
         * 地形パターンを使って通過方法を調べる。
         */
        StudentTerrainDecision decision =
                terrainSensor.analyze(
                        mob,
                        direction
                );

        if (decision == null) {

            return blocked(
                    mob,
                    "unsafe_ground_no_pattern"
            );
        }

        return switch (decision.action()) {

            case JUMP, CLIMB, DROP -> decision;

            case BLOCKED -> decision;

            /*
             * 少し先に危険地形があるが、
             * 現在地の正面はまだ歩行可能。
             *
             * 直近の足場が安全なら移動を継続する。
             */
            case WALK -> {

                double immediateDistance =
                        Math.max(

                                0.40D,

                                currentSpeed * 2.0D
                                        + mob.getBbWidth() * 0.5D
                        );

                if (hasUnsafeGroundAhead(

                        mob,

                        direction,

                        immediateDistance

                )) {

                    yield blocked(
                            mob,
                            "unsafe_ground_immediate"
                    );
                }

                yield null;
            }
        };
    }

    /*
     * 前方に通常歩行では危険な落差があるか。
     *
     * 1段の下りは通常移動として許可する。
     * 2段以上の下りは特殊地形として扱う。
     */
    private boolean hasUnsafeGroundAhead(

            PathfinderMob mob,

            Vec3 direction,

            double distance

    ) {

        Level level = mob.level();

        for (double step = SAMPLE_INTERVAL;

             step <= distance + 1.0E-6D;

             step += SAMPLE_INTERVAL) {

            Vec3 sample =
                    mob.position().add(
                            direction.scale(step)
                    );

            BlockPos feet =
                    StudentTerrainUtil.feetPos(sample);

            if (!level.hasChunkAt(feet)) {

                return true;
            }

            /*
             * 現在と同じ高さの足場。
             */
            if (StudentTerrainUtil.isStandable(
                    level,
                    feet
            )) {

                continue;
            }

            /*
             * 1段上の足場。
             */
            if (StudentTerrainUtil.isStandable(
                    level,
                    feet.above()
            )) {

                continue;
            }

            /*
             * 1段下の足場。
             */
            if (StudentTerrainUtil.isStandable(
                    level,
                    feet.below()
            )) {

                continue;
            }

            /*
             * 壁についてはNavigationに任せる。
             *
             * 足元と頭上が空いているのに
             * 支える足場がない場合を検出する。
             */
            if (StudentTerrainUtil.hasHeadRoom(
                    level,
                    feet
            )) {

                return true;
            }
        }

        return false;
    }

    private StudentTerrainDecision blocked(

            PathfinderMob mob,

            String reason

    ) {

        return StudentTerrainDecision.blocked(

                mob.position(),

                reason
        );
    }
}