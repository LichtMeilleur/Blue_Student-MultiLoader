package com.licht_meilleur.blue_student.ai_archive.movement.layer;

import com.licht_meilleur.blue_student.ai.movement.layer.StudentLayerCell;
import com.licht_meilleur.blue_student.ai.movement.layer.StudentMovementLayer;
import com.licht_meilleur.blue_student.ai.vision.spatial.StudentBlockClassifier;
import com.licht_meilleur.blue_student.ai.vision.spatial.StudentBlockFlags;
import com.licht_meilleur.blue_student.ai.vision.spatial.StudentSpatialChunkMap;
import com.licht_meilleur.blue_student.ai_archive.vision.terrain.StudentTerrainIndex;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.Vec3;

public final class StudentMovementLayerBuilder {

    /*
     * 初期設定。
     */
    public static final int DEFAULT_RADIUS = 12;

    public static final int DEFAULT_UP_LAYERS = 6;

    public static final int DEFAULT_DOWN_LAYERS = 4;

    public StudentMovementLayerMap build(

            StudentSpatialChunkMap memory,

            StudentTerrainIndex terrain,

            BlockPos originFloor,

            int radius,

            int upLayers,

            int downLayers

    ) {

        radius = Math.max(1, Math.min(24, radius));

        upLayers = Math.max(0, Math.min(16, upLayers));

        downLayers = Math.max(0, Math.min(16, downLayers));

        StudentMovementLayerMap map =
                new StudentMovementLayerMap(originFloor);

        /*
         * 必要なレイヤーだけを作成する。
         */
        for (int offset = -downLayers;

             offset <= upLayers;

             offset++) {

            map.addLayer(

                    buildLayer(

                            memory,

                            terrain,

                            originFloor,

                            offset,

                            radius
                    )
            );
        }

        return map;
    }

    /*
     * レイヤー単体の構築。
     *
     * 通常時は0のみ、
     * 必要に応じて上下を追加できる。
     */
    public StudentMovementLayer buildLayer(

            StudentSpatialChunkMap memory,

            StudentTerrainIndex terrain,

            BlockPos originFloor,

            int relativeY,

            int radius

    ) {

        radius = Math.max(1, Math.min(24, radius));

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

                updateFilteredCell(

                        memory,

                        terrain,

                        layer,

                        cursor
                );
            }
        }

        return layer;
    }




    public void updateNearFooting(

            PathfinderMob mob,

            StudentMovementLayer layer,

            BlockPos originFloor,

            int radius

    ) {

        radius = Math.max(

                0,

                Math.min(2, radius)
        );

        var level = mob.level();

        /*
         * 壁の向こう側を無条件に検索しないよう、
         * 現在の足場から接続する範囲を順番に調べる。
         */
        java.util.ArrayDeque<BlockPos> queue =
                new java.util.ArrayDeque<>();

        java.util.Set<BlockPos> visited =
                new java.util.HashSet<>();

        queue.add(originFloor);

        visited.add(originFloor);

        Direction[] directions = {

                Direction.NORTH,

                Direction.SOUTH,

                Direction.WEST,

                Direction.EAST
        };

        while (!queue.isEmpty()) {

            BlockPos floor =
                    queue.removeFirst();

            StudentLayerCell cell =
                    classifyLocalFooting(mob, floor);

            layer.set(

                    floor.getX(),

                    floor.getZ(),

                    cell
            );

            /*
             * 局所再認識に伴い、
             * フィルター情報も更新する。
             */
            short floorFlags =
                    StudentBlockClassifier.classify(
                            level, floor
                    );

            short feetFlags =
                    StudentBlockClassifier.classify(
                            level, floor.above()
                    );

            short headFlags =
                    StudentBlockClassifier.classify(
                            level, floor.above(2)
                    );

            layer.clearFilters(

                    floor.getX(),

                    floor.getZ()
            );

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

                        floor.getX(),

                        floor.getZ(),

                        filter,

                        matched
                );
            }

            /*
             * 安全な足場が確認できた方向だけ、
             * さらに隣接地点を確認する。
             */
            if (cell != StudentLayerCell.FOOTING) {

                continue;
            }

            for (Direction direction : directions) {

                BlockPos next =
                        floor.relative(direction);

                if (Math.abs(

                        next.getX()
                                - originFloor.getX()

                ) > radius

                        || Math.abs(

                        next.getZ()
                                - originFloor.getZ()

                ) > radius) {

                    continue;
                }

                if (!layer.contains(

                        next.getX(),

                        next.getZ()

                )) {

                    continue;
                }

                if (!level.hasChunkAt(next)) {

                    continue;
                }

                if (visited.add(next)) {

                    queue.addLast(next);
                }
            }
        }
    }

    private StudentLayerCell classifyLocalFooting(

            PathfinderMob mob,

            BlockPos floor

    ) {

        var level = mob.level();

        BlockPos feet =
                floor.above();

        BlockPos head =
                floor.above(2);

        if (!level.hasChunkAt(floor)

                || !level.hasChunkAt(feet)

                || !level.hasChunkAt(head)) {

            return StudentLayerCell.UNKNOWN;
        }

        short floorFlags =
                StudentBlockClassifier.classify(
                        level,
                        floor
                );

        short feetFlags =
                StudentBlockClassifier.classify(
                        level,
                        feet
                );

        short headFlags =
                StudentBlockClassifier.classify(
                        level,
                        head
                );

        if (StudentBlockFlags.isDangerous(floorFlags)

                || StudentBlockFlags.isDangerous(feetFlags)

                || StudentBlockFlags.isDangerous(headFlags)) {

            return StudentLayerCell.DANGEROUS;
        }

        var floorState =
                level.getBlockState(floor);

        if (!floorState.isFaceSturdy(

                level,

                floor,

                Direction.UP

        )) {

            return StudentLayerCell.NO_FOOTING;
        }

        /*
         * 精密歩行の初期版は、
         * フルブロックの支持面だけに対応。
         */
        if (!floorState.isCollisionShapeFullBlock(

                level,

                floor

        )) {

            return StudentLayerCell.UNKNOWN;
        }

        if (!level.getFluidState(feet).isEmpty()

                || !level.getFluidState(head).isEmpty()) {

            return StudentLayerCell.BLOCKED;
        }

        if (StudentBlockFlags.has(

                feetFlags,

                StudentBlockFlags.SLOWING

        ) || StudentBlockFlags.has(

                headFlags,

                StudentBlockFlags.SLOWING

        )) {

            return StudentLayerCell.BLOCKED;
        }

        /*
         * 実際の身体サイズが収まるか確認する。
         */
        Vec3 standingPosition = new Vec3(

                floor.getX() + 0.5D,

                floor.getY() + 1.0D,

                floor.getZ() + 0.5D
        );

        var box = mob.getBoundingBox().move(

                standingPosition.subtract(

                        mob.position()
                )
        );

        if (!level.noCollision(mob, box)) {

            return StudentLayerCell.BLOCKED;
        }

        return StudentLayerCell.FOOTING;
    }


    private void updateFilteredCell(

            StudentSpatialChunkMap memory,

            StudentTerrainIndex terrain,

            StudentMovementLayer layer,

            BlockPos floor

    ) {

        int x = floor.getX();

        int z = floor.getZ();

        var analysis =
                terrain.analyzeFilteredTerrain(

                        memory,

                        floor
                );

        layer.clearFilters(x, z);

        /*
         * L5：登攀設備。
         */
        layer.setFilter(

                x,

                z,

                StudentBlockFlags.Filter.CLIMBING,

                analysis.climbing()
        );

        /*
         * L4：遊泳可能液体。
         */
        layer.setFilter(

                x,

                z,

                StudentBlockFlags.Filter.SWIMMABLE_FLUID,

                analysis.swimmableFluid()
        );

        /*
         * L3：危険液体。
         */
        layer.setFilter(

                x,

                z,

                StudentBlockFlags.Filter.DANGEROUS_FLUID,

                analysis.dangerousFluid()
        );

        /*
         * L2：危険ブロック。
         */
        layer.setFilter(

                x,

                z,

                StudentBlockFlags.Filter.DANGEROUS_BLOCK,

                analysis.dangerousBlock()
        );

        /*
         * L1：基本地形。
         */
        layer.setFilter(

                x,

                z,

                StudentBlockFlags.Filter.TERRAIN,

                StudentBlockFlags.isKnown(
                        memory.getFlags(floor)
                )
        );

        /*
         * 従来のセル状態も生成する。
         *
         * 既存のPathFinderとの互換性を維持。
         */
        layer.set(

                x,

                z,

                resolveFilteredCell(

                        memory,

                        floor,

                        analysis
                )
        );
    }

    private StudentLayerCell resolveFilteredCell(

            StudentSpatialChunkMap memory,

            BlockPos floor,

            StudentTerrainIndex.FilteredTerrain analysis

    ) {

        /*
         * 危険性は移動判断において最優先。
         */
        if (analysis.isDangerous()) {

            return StudentLayerCell.DANGEROUS;
        }

        if (analysis.canWalk()) {

            return StudentLayerCell.FOOTING;
        }

        /*
         * 登攀可能空間。
         *
         * 階段をはしごとして扱わないよう、
         * ここではCLIMBABLEを直接確認する。
         */
        short feetFlags =
                memory.getFlags(floor.above());

        short headFlags =
                memory.getFlags(floor.above(2));

        if (StudentBlockFlags.has(

                feetFlags,

                StudentBlockFlags.CLIMBABLE

        ) || StudentBlockFlags.has(

                headFlags,

                StudentBlockFlags.CLIMBABLE

        )) {

            return StudentLayerCell.CLIMBABLE;
        }

        return switch (analysis.footing()) {

            case NO_SUPPORT ->

                    StudentLayerCell.NO_FOOTING;

            case BLOCKED ->

                    StudentLayerCell.BLOCKED;

            case DANGEROUS ->

                    StudentLayerCell.DANGEROUS;

            default ->

                    StudentLayerCell.UNKNOWN;
        };
    }


    public void refreshFilteredCell(

            StudentSpatialChunkMap memory,

            StudentTerrainIndex terrain,

            StudentMovementLayerMap map,

            BlockPos floor

    ) {

        StudentMovementLayer layer =
                map.getAbsoluteLayer(floor.getY());

        if (layer == null

                || !layer.contains(

                floor.getX(),

                floor.getZ()
        )) {

            return;
        }

        updateFilteredCell(

                memory,

                terrain,

                layer,

                floor
        );
    }
}