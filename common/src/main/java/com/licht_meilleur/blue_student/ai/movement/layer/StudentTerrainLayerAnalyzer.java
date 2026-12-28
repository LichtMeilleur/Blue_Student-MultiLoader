package com.licht_meilleur.blue_student.ai.movement.layer;

import com.licht_meilleur.blue_student.ai.vision.memory.StudentSpatialMemory;
import com.licht_meilleur.blue_student.ai.vision.spatial.StudentBlockFlags;
import com.licht_meilleur.blue_student.ai.vision.spatial.StudentSpatialChunkMap;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.*;

public final class StudentTerrainLayerAnalyzer {

    /*
     * 地形認識の初期範囲。
     *
     * 半径12マス = 25 × 25セル。
     */
    public static final int DEFAULT_RADIUS = 24;





    /*
     * 塗りつぶし用の隣接方向。
     */
    private static final int[][] DIRECTIONS = {

            { 0, -1 },

            { 1,  0 },

            { 0,  1 },

            {-1,  0}
    };

    /*
     * 上下方向の地形分析範囲。
     */
    private static final int VERTICAL_RANGE = 8;

    /*
     * 地形分析結果。
     */
    public record Analysis(

            BlockPos originFloor,

            StudentMovementLayer below,

            StudentMovementLayer current,

            StudentMovementLayer above,

            Set<BlockPos> connectedArea,

            List<StudentMovementLayer> layers

    ) {

        public Analysis {

            connectedArea = Set.copyOf(connectedArea);

            layers = List.copyOf(layers);
        }

        /*
         * 既存の呼び出しとの互換性。
         */
        public Analysis(
                BlockPos originFloor,
                StudentMovementLayer below,
                StudentMovementLayer current,
                StudentMovementLayer above,
                Set<BlockPos> connectedArea
        ) {

            this(
                    originFloor,
                    below,
                    current,
                    above,
                    connectedArea,
                    List.of(below, current, above)
            );
        }

        /*
         * 指定された高さのレイヤーを取得する。
         */
        @org.jetbrains.annotations.Nullable
        public StudentMovementLayer layerAt(int floorY) {

            for (StudentMovementLayer layer : layers) {

                if (layer.floorY() == floorY) {

                    return layer;
                }
            }

            return null;
        }
    }

    /*
     * ========================================
     * 地形分析。
     * ========================================
     */

    public Analysis analyze(
            StudentSpatialChunkMap memory,
            BlockPos originFloor
    ) {

        List<StudentMovementLayer> layers =
                new ArrayList<>();

        /*
         * 下層8段から上層8段まで生成する。
         */
        for (int relativeY = -VERTICAL_RANGE;

             relativeY <= VERTICAL_RANGE;

             relativeY++) {

            layers.add(

                    buildLayer(

                            memory,

                            originFloor,

                            relativeY,

                            DEFAULT_RADIUS
                    )
            );
        }

        StudentMovementLayer below =
                layers.get(VERTICAL_RANGE - 1);

        StudentMovementLayer current =
                layers.get(VERTICAL_RANGE);

        StudentMovementLayer above =
                layers.get(VERTICAL_RANGE + 1);

        Set<BlockPos> connectedArea =
                findConnectedArea(

                        current,

                        originFloor
                );

        return new Analysis(

                originFloor.immutable(),

                below,

                current,

                above,

                connectedArea,

                layers
        );
    }

    /*
     * ========================================
     * XZレイヤーの生成。
     * ========================================
     */

    public StudentMovementLayer buildLayer(

            StudentSpatialChunkMap memory,

            BlockPos originFloor,

            int relativeY,

            int radius

    ) {

        radius = Math.max(

                1,

                Math.min(24, radius)
        );

        int floorY =

                originFloor.getY() + relativeY;

        int minX =

                originFloor.getX() - radius;

        int minZ =

                originFloor.getZ() - radius;

        int size = radius * 2 + 1;

        StudentMovementLayer layer =

                new StudentMovementLayer(

                        floorY,

                        minX,

                        minZ,

                        size,

                        size
                );

        BlockPos.MutableBlockPos cursor =

                new BlockPos.MutableBlockPos();

        for (int z = minZ;

             z < minZ + size;

             z++) {

            for (int x = minX;

                 x < minX + size;

                 x++) {

                cursor.set(x, floorY, z);

                updateCell(

                        memory,

                        layer,

                        cursor
                );
            }
        }

        return layer;
    }

    /*
     * ========================================
     * セルの分類。
     * ========================================
     */

    private void updateCell(

            StudentSpatialChunkMap memory,

            StudentMovementLayer layer,

            BlockPos floor

    ) {

        int x = floor.getX();

        int z = floor.getZ();

        /*
         * 支持面・足元・頭上の属性。
         */
        short floorFlags =

                memory.getFlags(floor);

        short feetFlags =

                memory.getFlags(floor.above());

        short headFlags =

                memory.getFlags(floor.above(2));

        /*
         * 機能別フィルター。
         *
         * 一つのセルが複数のフィルターに
         * 所属することを許可する。
         */
        layer.clearFilters(x, z);

        for (StudentBlockFlags.Filter filter :

                StudentBlockFlags.Filter.values()) {

            boolean matched =

                    StudentBlockFlags.matchesFilter(

                            floorFlags, filter

                    ) || StudentBlockFlags.matchesFilter(

                            feetFlags, filter

                    ) || StudentBlockFlags.matchesFilter(

                            headFlags, filter
                    );

            layer.setFilter(

                    x,

                    z,

                    filter,

                    matched
            );
        }

        StudentLayerCell state = classify(

                floorFlags,

                feetFlags,

                headFlags
        );

        layer.set(x, z, state);
    }

    /*
     * ========================================
     * 足場候補としての分類。
     * ========================================
     */

    private StudentLayerCell classify(

            short floor,

            short feet,

            short head

    ) {

        /*
         * 危険性を最優先。
         */
        if (StudentBlockFlags.isDangerous(floor)

                || StudentBlockFlags.isDangerous(feet)

                || StudentBlockFlags.isDangerous(head)) {

            return StudentLayerCell.DANGEROUS;
        }

        /*
         * 情報不足。
         *
         * 未確認の空間を安全とは判断しない。
         */
        if (!StudentBlockFlags.isKnown(floor)

                || !StudentBlockFlags.isKnown(feet)

                || !StudentBlockFlags.isKnown(head)) {

            return StudentLayerCell.UNKNOWN;
        }

        /*
         * 身体が入る空間に
         * 完全な障害物がある。
         */
        if (isFullObstacle(feet)

                || isFullObstacle(head)) {

            return StudentLayerCell.BLOCKED;
        }

        /*
         * 梯子・ツタの候補。
         *
         * 階段とは区別する。
         */
        if (StudentBlockFlags.has(

                feet,

                StudentBlockFlags.CLIMBABLE

        ) || StudentBlockFlags.has(

                head,

                StudentBlockFlags.CLIMBABLE
        )) {

            return StudentLayerCell.CLIMBABLE;
        }

        /*
         * 水中などは通常の歩行対象外。
         *
         * 液体フィルターには残る。
         */
        if (StudentBlockFlags.has(

                feet,

                StudentBlockFlags.FLUID

        ) || StudentBlockFlags.has(

                head,

                StudentBlockFlags.FLUID
        )) {

            return StudentLayerCell.BLOCKED;
        }

        /*
         * 移動を妨げるブロック。
         */
        if (StudentBlockFlags.has(

                feet,

                StudentBlockFlags.SLOWING

        ) || StudentBlockFlags.has(

                head,

                StudentBlockFlags.SLOWING
        )) {

            return StudentLayerCell.BLOCKED;
        }

        /*
         * 身体空間に部分的な衝突形状がある場合。
         *
         * 現在の記憶属性だけでは、
         * 身体が通過できるか確定できない。
         */
        if (StudentBlockFlags.has(

                feet,

                StudentBlockFlags.COLLIDABLE

        ) || StudentBlockFlags.has(

                head,

                StudentBlockFlags.COLLIDABLE
        )) {

            return StudentLayerCell.UNKNOWN;
        }

        /*
         * 支持面の衝突形状。
         */
        if (StudentBlockFlags.has(

                floor,

                StudentBlockFlags.PARTIAL_SHAPE
        )) {

            return StudentLayerCell.UNKNOWN;
        }

        if (!StudentBlockFlags.has(

                floor,

                StudentBlockFlags.SUPPORT

        ) || !StudentBlockFlags.has(

                floor,

                StudentBlockFlags.COLLIDABLE
        )) {

            return StudentLayerCell.NO_FOOTING;
        }

        return StudentLayerCell.FOOTING;
    }

    private boolean isFullObstacle(short flags) {

        return StudentBlockFlags.has(

                flags,

                StudentBlockFlags.COLLIDABLE

        ) && !StudentBlockFlags.has(

                flags,

                StudentBlockFlags.PARTIAL_SHAPE
        );
    }

    /*
     * ========================================
     * 塗りつぶしによる接続領域の取得。
     * ========================================
     */

    public Set<BlockPos> findConnectedArea(

            StudentMovementLayer layer,

            BlockPos start

    ) {

        if (start.getY() != layer.floorY()

                || !layer.isWalkable(

                start.getX(),

                start.getZ()
        )) {

            return Set.of();
        }

        Set<BlockPos> visited =

                new HashSet<>();

        ArrayDeque<BlockPos> queue =

                new ArrayDeque<>();

        BlockPos origin = start.immutable();

        visited.add(origin);

        queue.addLast(origin);

        while (!queue.isEmpty()) {

            BlockPos position = queue.removeFirst();

            for (int[] direction : DIRECTIONS) {

                int dx = direction[0];

                int dz = direction[1];

                BlockPos next = position.offset(

                        dx,

                        0,

                        dz
                );

                /*
                 * 足場として確認されている
                 * 隣接セルのみ展開する。
                 */
                if (!layer.isWalkable(

                        next.getX(),

                        next.getZ()
                )) {

                    continue;
                }

                if (visited.add(next)) {

                    queue.addLast(next);
                }
            }
        }

        return Set.copyOf(visited);
    }

    /*
     * ========================================
     * 高さを含めた3次元的な塗りつぶし。
     * ========================================
     *
     * 現在の足場を起点として、
     * 同一高度・1段上・1段下の足場を接続する。
     *
     * ワールドを直接参照せず、
     * 認識済みの空間記憶だけを使用する。
     */
    public static Set<BlockPos> findConnectedVolume(
            Analysis analysis,
            StudentSpatialMemory memory
    ) {

        Set<BlockPos> visited = new HashSet<>();

        ArrayDeque<BlockPos> queue = new ArrayDeque<>();

        BlockPos origin = analysis.originFloor();

        if (!isWalkableAt(analysis, origin)) {
            return Set.of();
        }

        visited.add(origin.immutable());
        queue.add(origin.immutable());

        while (!queue.isEmpty()) {

            BlockPos current = queue.pollFirst();

            for (Direction direction :
                    Direction.Plane.HORIZONTAL) {

                BlockPos neighbor =
                        current.relative(direction);

                /*
                 * 同じ高さ。
                 */
                tryConnect(
                        analysis,
                        memory,
                        current,
                        neighbor,
                        visited,
                        queue
                );

                /*
                 * 一段上。
                 */
                tryConnect(
                        analysis,
                        memory,
                        current,
                        neighbor.above(),
                        visited,
                        queue
                );

                /*
                 * 一段下。
                 */
                tryConnect(
                        analysis,
                        memory,
                        current,
                        neighbor.below(),
                        visited,
                        queue
                );
            }
        }

        return Set.copyOf(visited);
    }




    /*
     * 隣接する足場との接続確認。
     */
    private static void tryConnect(
            Analysis analysis,
            StudentSpatialMemory memory,
            BlockPos current,
            BlockPos next,
            Set<BlockPos> visited,
            ArrayDeque<BlockPos> queue
    ) {

        if (visited.contains(next)) {
            return;
        }

        if (!isWalkableAt(analysis, next)) {
            return;
        }

        int deltaY = next.getY() - current.getY();

        /*
         * 高低差のある足場では、
         * 上下移動に必要な追加の身体空間を確認する。
         */
        if (deltaY != 0) {

            BlockPos lower = deltaY > 0
                    ? current
                    : next;

            if (!hasTransitionClearance(
                    memory,
                    lower
            )) {
                return;
            }
        }

        BlockPos position = next.immutable();

        visited.add(position);
        queue.addLast(position);
    }


    /*
     * 指定されたY座標に対応するレイヤーを取得する。
     */
    @org.jetbrains.annotations.Nullable
    private static StudentMovementLayer getLayerAt(
            Analysis analysis,
            int floorY
    ) {

        return analysis.layerAt(floorY);
    }


    /*
     * 指定された足場が利用候補か確認する。
     */
    private static boolean isWalkableAt(
            Analysis analysis,
            BlockPos floor
    ) {

        StudentMovementLayer layer =
                getLayerAt(
                        analysis,
                        floor.getY()
                );

        return layer != null
                && layer.isWalkable(
                floor.getX(),
                floor.getZ()
        );
    }


    /*
     * 段差移動に必要な追加空間。
     *
     * 低い側の足場から3ブロック上まで確認する。
     */
    private static boolean hasTransitionClearance(
            StudentSpatialMemory memory,
            BlockPos lowerFloor
    ) {

        short flags = memory.getFlags(
                lowerFloor.above(3)
        );

        if (!StudentBlockFlags.isKnown(flags)) {
            return false;
        }

        if (StudentBlockFlags.isDangerous(flags)) {
            return false;
        }

        if (StudentBlockFlags.has(
                flags,
                StudentBlockFlags.COLLIDABLE
        )) {
            return false;
        }

        if (StudentBlockFlags.has(
                flags,
                StudentBlockFlags.FLUID
        )) {
            return false;
        }

        return !StudentBlockFlags.has(
                flags,
                StudentBlockFlags.SLOWING
        );
    }
}