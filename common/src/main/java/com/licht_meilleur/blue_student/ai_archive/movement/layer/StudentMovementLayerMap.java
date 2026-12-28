package com.licht_meilleur.blue_student.ai_archive.movement.layer;

import com.licht_meilleur.blue_student.ai.movement.layer.StudentLayerCell;
import com.licht_meilleur.blue_student.ai.movement.layer.StudentMovementLayer;
import com.licht_meilleur.blue_student.ai.vision.spatial.StudentBlockFlags;
import net.minecraft.core.BlockPos;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public final class StudentMovementLayerMap {

    private final BlockPos originFloor;

    /*
     * 絶対Y座標をキーとして保存。
     */
    private final Map<Integer, StudentMovementLayer> layers =
            new HashMap<>();

    public StudentMovementLayerMap(
            BlockPos originFloor
    ) {

        this.originFloor = originFloor.immutable();
    }

    public void addLayer(
            StudentMovementLayer layer
    ) {

        layers.put(

                layer.floorY(),

                layer
        );
    }

    public StudentMovementLayer getAbsoluteLayer(
            int floorY
    ) {

        return layers.get(floorY);
    }

    public StudentMovementLayer getRelativeLayer(
            int offsetY
    ) {

        return getAbsoluteLayer(

                originFloor.getY() + offsetY
        );
    }

    public StudentLayerCell getCell(
            BlockPos floor
    ) {

        StudentMovementLayer layer =
                getAbsoluteLayer(floor.getY());

        if (layer == null) {

            return StudentLayerCell.UNKNOWN;
        }

        return layer.get(

                floor.getX(),

                floor.getZ()
        );
    }

    public boolean isWalkable(
            BlockPos floor
    ) {

        return getCell(floor).isWalkable();
    }

    public int getRelativeY(
            BlockPos floor
    ) {

        return floor.getY() - originFloor.getY();
    }

    public BlockPos originFloor() {

        return originFloor;
    }

    public Collection<StudentMovementLayer> layers() {

        return Collections.unmodifiableCollection(

                layers.values()
        );
    }

    public int layerCount() {

        return layers.size();
    }

    public int totalWalkableCount() {

        int count = 0;

        for (StudentMovementLayer layer : layers.values()) {

            count += layer.walkableCount();
        }

        return count;
    }

    public boolean hasFilter(

            BlockPos floor,

            StudentBlockFlags.Filter filter

    ) {

        StudentMovementLayer layer =
                getAbsoluteLayer(floor.getY());

        if (layer == null) {

            return false;
        }

        return layer.hasFilter(

                floor.getX(),

                floor.getZ(),

                filter
        );
    }

    public int countFilter(

            StudentBlockFlags.Filter filter

    ) {

        int count = 0;

        for (StudentMovementLayer layer : layers.values()) {

            count += layer.countFilter(filter);
        }

        return count;
    }
}