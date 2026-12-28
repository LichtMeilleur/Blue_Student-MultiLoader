package com.licht_meilleur.blue_student.ai_archive.vision.terrain;

import com.licht_meilleur.blue_student.ai.vision.spatial.StudentBlockFlags;
import com.licht_meilleur.blue_student.ai.vision.spatial.StudentSpatialChunkMap;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

public final class StudentTerrainFeatureExtractor {

    private static final Direction[] CARDINAL_DIRECTIONS = {

            Direction.NORTH,

            Direction.SOUTH,

            Direction.WEST,

            Direction.EAST
    };

    /*
     * 歩行候補の8方向。
     */
    private static final int[][] DIRECTIONS = {

            { 0, -1 },

            { 1, -1 },

            { 1,  0 },

            { 1,  1 },

            { 0,  1 },

            {-1,  1 },

            {-1,  0 },

            {-1, -1}
    };

    /*
     * 局所的な特徴検索。
     *
     * originFloorは現在の支持面の座標。
     */
    public List<StudentTerrainFeaturePoint> extract(

            StudentSpatialChunkMap memory,

            StudentTerrainIndex terrain,

            BlockPos originFloor,

            int horizontalRadius,

            int verticalRadius

    ) {

        int radius = Math.max(

                1,

                Math.min(16, horizontalRadius)
        );

        int height = Math.max(

                1,

                Math.min(8, verticalRadius)
        );

        List<StudentTerrainFeaturePoint> result =
                new ArrayList<>();

        BlockPos.MutableBlockPos cursor =
                new BlockPos.MutableBlockPos();

        for (int dy = -height; dy <= height; dy++) {

            for (int dz = -radius; dz <= radius; dz++) {

                for (int dx = -radius; dx <= radius; dx++) {

                    /*
                     * 円形の探索範囲。
                     */
                    if (dx * dx + dz * dz
                            > radius * radius) {

                        continue;
                    }

                    cursor.set(

                            originFloor.getX() + dx,

                            originFloor.getY() + dy,

                            originFloor.getZ() + dz
                    );

                    short flags =
                            memory.getFlags(cursor);

                    if (!StudentBlockFlags.isKnown(flags)) {

                        continue;
                    }

                    boolean support =
                            StudentBlockFlags.has(

                                    flags,

                                    StudentBlockFlags.SUPPORT
                            );

                    boolean climbable =
                            StudentBlockFlags.has(

                                    flags,

                                    StudentBlockFlags.CLIMBABLE
                            );

                    boolean dangerous =
                            StudentBlockFlags.isDangerous(
                                    flags
                            );

                    /*
                     * 特徴にならない空間は省略。
                     */
                    if (!support

                            && !climbable

                            && !dangerous) {

                        continue;
                    }

                    EnumSet<StudentTerrainFeature> features =
                            inspect(

                                    memory,

                                    terrain,

                                    cursor.immutable(),

                                    originFloor.getY()
                            );

                    if (features.isEmpty()) {

                        continue;
                    }

                    result.add(

                            new StudentTerrainFeaturePoint(

                                    cursor.immutable(),

                                    features
                            )
                    );
                }
            }
        }

        return List.copyOf(result);
    }

    /*
     * ========================================
     * 1地点の特徴分析。
     * ========================================
     */

    public EnumSet<StudentTerrainFeature> inspect(

            StudentSpatialChunkMap memory,

            StudentTerrainIndex terrain,

            BlockPos position,

            int referenceFloorY

    ) {

        EnumSet<StudentTerrainFeature> result =
                EnumSet.noneOf(

                        StudentTerrainFeature.class
                );

        short flags =
                memory.getFlags(position);

        if (!StudentBlockFlags.isKnown(flags)) {

            result.add(
                    StudentTerrainFeature.UNCONFIRMED
            );

            return result;
        }

        /*
         * 危険属性。
         */
        if (StudentBlockFlags.isDangerous(flags)) {

            result.add(
                    StudentTerrainFeature.DANGEROUS
            );
        }

        /*
         * はしご・ツタなど。
         */
        if (StudentBlockFlags.has(

                flags,

                StudentBlockFlags.CLIMBABLE

        )) {

            result.add(
                    StudentTerrainFeature.CLIMBABLE
            );
        }

        StudentFootingState footing =
                terrain.getFooting(position);

        if (footing == StudentFootingState.DANGEROUS) {

            result.add(
                    StudentTerrainFeature.DANGEROUS
            );

            return result;
        }

        if (footing == StudentFootingState.UNCONFIRMED

                || footing == StudentFootingState.PENDING

                || footing == StudentFootingState.UNKNOWN) {

            result.add(
                    StudentTerrainFeature.UNCONFIRMED
            );

            return result;
        }

        if (footing != StudentFootingState.CLEAR) {

            return result;
        }

        /*
         * 足場候補。
         */
        result.add(
                StudentTerrainFeature.FOOTING
        );

        int heightDifference =

                position.getY()

                        - referenceFloorY;

        if (heightDifference > 0) {

            result.add(
                    StudentTerrainFeature.UPPER_FOOTING
            );

        } else if (heightDifference < 0) {

            result.add(
                    StudentTerrainFeature.LOWER_FOOTING
            );
        }

        analyzeFootingWidth(

                terrain,

                position,

                result
        );

        analyzeTransitions(

                memory,

                terrain,

                position,

                result
        );

        return result;
    }

    /*
     * ========================================
     * 足場の広さ。
     * ========================================
     */

    private void analyzeFootingWidth(

            StudentTerrainIndex terrain,

            BlockPos position,

            EnumSet<StudentTerrainFeature> result

    ) {

        int knownFootings = 0;

        int uncertain = 0;

        for (int[] direction : DIRECTIONS) {

            BlockPos neighbor =
                    position.offset(

                            direction[0],

                            0,

                            direction[1]
                    );

            StudentFootingState state =
                    terrain.getFooting(neighbor);

            if (state == StudentFootingState.CLEAR) {

                knownFootings++;

            } else if (

                    state == StudentFootingState.UNKNOWN

                            || state == StudentFootingState.PENDING

                            || state == StudentFootingState.UNCONFIRMED

            ) {

                uncertain++;
            }
        }

        /*
         * 周囲すべてに足場がある。
         */
        if (knownFootings == 8) {

            result.add(
                    StudentTerrainFeature.OPEN_FOOTING
            );

            return;
        }

        /*
         * 十分な広さを確認できない場合は、
         * 保守的に精密移動の候補とする。
         */
        result.add(
                StudentTerrainFeature.NARROW_FOOTING
        );

        /*
         * 本当に狭いのか、情報不足なのかを区別する。
         */
        if (uncertain > 0) {

            result.add(
                    StudentTerrainFeature.UNCONFIRMED
            );
        }
    }

    /*
     * ========================================
     * 隣接地形の特徴。
     * ========================================
     */

    private void analyzeTransitions(

            StudentSpatialChunkMap memory,

            StudentTerrainIndex terrain,

            BlockPos position,

            EnumSet<StudentTerrainFeature> result

    ) {

        for (Direction direction : CARDINAL_DIRECTIONS) {

            StudentTerrainTransition transition =
                    terrain.inspectTransition(

                            memory,

                            position,

                            direction
                    );

            switch (transition.type()) {

                case STEP_UP ->

                        result.add(
                                StudentTerrainFeature.STEP_UP
                        );

                case STEP_DOWN ->

                        result.add(
                                StudentTerrainFeature.STEP_DOWN
                        );

                case DROP_CANDIDATE ->

                        result.add(
                                StudentTerrainFeature.DROP_EDGE
                        );

                case GAP_CANDIDATE -> {

                    result.add(
                            StudentTerrainFeature.GAP
                    );

                    result.add(
                            StudentTerrainFeature.DROP_EDGE
                    );
                }

                case CLIMB_CANDIDATE ->

                        result.add(
                                StudentTerrainFeature.CLIMBABLE
                        );

                case UNKNOWN ->

                        result.add(
                                StudentTerrainFeature.UNCONFIRMED
                        );

                default -> {
                }
            }
        }
    }

    /*
     * 支持面座標から移動先座標へ変換。
     *
     * フルブロックを前提とした候補位置。
     */
    public static Vec3 toStandingPosition(
            BlockPos floor
    ) {

        return new Vec3(

                floor.getX() + 0.5D,

                floor.getY() + 1.0D,

                floor.getZ() + 0.5D
        );
    }
}