package com.licht_meilleur.blue_student.ai.movement.route;

import com.licht_meilleur.blue_student.ai.movement.layer.StudentMovementLayer;
import com.licht_meilleur.blue_student.ai.vision.spatial.StudentBlockFlags;
import com.licht_meilleur.blue_student.ai_archive.movement.terrain.StudentTerrainUtil;
import com.licht_meilleur.blue_student.entity.ShirokoEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

public final class StudentClimbRouteFinder {

    private static final int MAX_CLIMB_HEIGHT = 8;

    private static final double MAX_ENTRY_DISTANCE = 1.6D;

    private StudentClimbRouteFinder() {
    }

    public record Route(
            Vec3 entry,
            Vec3 exit,
            double score
    ) {
    }

    @Nullable
    public static Route find(
            ShirokoEntity student,
            Vec3 destination
    ) {

        var analysis =
                student.getLatestTerrainAnalysis();

        if (analysis == null
                || !student.onGround()) {

            return null;
        }

        Vec3 origin = student.position();

        int startY = (int) Math.floor(
                origin.y + 0.05D
        );

        boolean ascending =
                destination.y > origin.y + 0.5D;

        boolean descending =
                destination.y < origin.y - 0.5D;

        if (!ascending && !descending) {

            return null;
        }

        int verticalDirection =
                ascending ? 1 : -1;

        double currentScore =
                distanceScore(origin, destination);

        Route best = null;

        BlockPos center =
                BlockPos.containing(origin);

        /*
         * 身体周辺の認識済み梯子を探す。
         */
        for (int dx = -1; dx <= 1; dx++) {

            for (int dz = -1; dz <= 1; dz++) {

                int x = center.getX() + dx;

                int z = center.getZ() + dz;

                Vec3 entry = new Vec3(
                        x + 0.5D,
                        startY,
                        z + 0.5D
                );

                if (entry.subtract(origin)
                        .horizontalDistance()
                        > MAX_ENTRY_DISTANCE) {

                    continue;
                }

                /*
                 * 梯子まで身体が通れるか確認する。
                 */
                if (!StudentTerrainUtil.hasClearBodyPath(
                        student,
                        origin,
                        entry
                )) {

                    continue;
                }

                /*
                 * 上下に連続する梯子を確認する。
                 */
                for (int step = 1;

                     step <= MAX_CLIMB_HEIGHT;

                     step++) {

                    int ladderY = ascending

                            ? startY + step - 1

                            : startY - step;

                    BlockPos ladder =
                            new BlockPos(x, ladderY, z);

                    if (!isKnownClimbable(
                            student,
                            ladder
                    )) {

                        break;
                    }

                    int exitY =
                            startY
                                    + verticalDirection * step;

                    StudentMovementLayer layer =
                            analysis.layerAt(exitY - 1);

                    if (layer == null) {

                        continue;
                    }

                    /*
                     * 梯子の隣接方向に足場が存在するか。
                     */
                    for (Direction direction :
                            Direction.Plane.HORIZONTAL) {

                        BlockPos floor = new BlockPos(

                                x + direction.getStepX(),

                                exitY - 1,

                                z + direction.getStepZ()
                        );

                        if (!layer.isWalkable(

                                floor.getX(),

                                floor.getZ()

                        )) {

                            continue;
                        }

                        Vec3 exit = new Vec3(

                                floor.getX() + 0.5D,

                                exitY,

                                floor.getZ() + 0.5D
                        );

                        double score =
                                distanceScore(
                                        exit,
                                        destination
                                );

                        if (score >= currentScore - 0.2D) {

                            continue;
                        }

                        if (!StudentTerrainUtil
                                .isStableStandingPosition(
                                        student,
                                        exit
                                )) {

                            continue;
                        }

                        if (best == null
                                || score < best.score()) {

                            best = new Route(
                                    entry,
                                    exit,
                                    score
                            );
                        }
                    }
                }
            }
        }

        return best;
    }

    private static boolean isKnownClimbable(
            ShirokoEntity student,
            BlockPos pos
    ) {

        short flags =
                student.getSpatialMemory().getFlags(pos);

        return StudentBlockFlags.isKnown(flags)

                && StudentBlockFlags.has(
                flags,
                StudentBlockFlags.CLIMBABLE
        )

                && !StudentBlockFlags.isDangerous(flags)

                && !StudentBlockFlags.has(
                flags,
                StudentBlockFlags.FLUID
        );
    }

    private static double distanceScore(
            Vec3 position,
            Vec3 target
    ) {

        return Math.hypot(

                position.x - target.x,

                position.z - target.z

        ) + Math.abs(position.y - target.y) * 1.5D;
    }
}