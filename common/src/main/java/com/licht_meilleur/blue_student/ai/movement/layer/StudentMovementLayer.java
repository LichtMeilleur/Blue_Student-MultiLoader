package com.licht_meilleur.blue_student.ai.movement.layer;

import com.licht_meilleur.blue_student.ai.vision.spatial.StudentBlockFlags;
import net.minecraft.core.BlockPos;

public final class StudentMovementLayer {

    private static final StudentLayerCell[] STATES =
            StudentLayerCell.values();

    private final int floorY;

    private final int minX;

    private final int minZ;

    private final int width;

    private final int depth;

    /*
     * 1セルにつき1バイト。
     */
    private final byte[] cells;

    /*
     * 機能別フィルターの所属情報。
     *
     * 1セルにつき1バイト。
     * 複数フィルターへの所属が可能。
     */
    private final byte[] filterMasks;

    public StudentMovementLayer(

            int floorY,

            int minX,

            int minZ,

            int width,

            int depth

    ) {

        this.floorY = floorY;

        this.minX = minX;

        this.minZ = minZ;

        this.width = width;

        this.depth = depth;

        this.cells = new byte[width * depth];


        this.filterMasks = new byte[width * depth];
    }

    public boolean contains(
            int x,
            int z
    ) {

        return x >= minX

                && x < minX + width

                && z >= minZ

                && z < minZ + depth;
    }

    public StudentLayerCell get(

            int x,

            int z

    ) {

        if (!contains(x, z)) {

            return StudentLayerCell.UNKNOWN;
        }

        int index =

                (z - minZ) * width

                        + (x - minX);

        return STATES[

                Byte.toUnsignedInt(cells[index])
                ];
    }

    public void set(

            int x,

            int z,

            StudentLayerCell state

    ) {

        if (!contains(x, z)) {

            return;
        }

        int index =

                (z - minZ) * width

                        + (x - minX);

        cells[index] = (byte) state.ordinal();
    }

    public boolean isWalkable(
            int x,
            int z
    ) {

        return get(x, z).isWalkable();
    }

    public BlockPos toFloorPosition(

            int x,

            int z

    ) {

        return new BlockPos(x, floorY, z);
    }

    public int floorY() {

        return floorY;
    }

    public int minX() {

        return minX;
    }

    public int minZ() {

        return minZ;
    }

    public int width() {

        return width;
    }

    public int depth() {

        return depth;
    }

    public int walkableCount() {

        int count = 0;

        for (byte cell : cells) {

            if (cell == StudentLayerCell.FOOTING.ordinal()) {

                count++;
            }
        }

        return count;
    }

    public void setFilter(

            int x,

            int z,

            StudentBlockFlags.Filter filter,

            boolean enabled

    ) {

        if (!contains(x, z)) {

            return;
        }

        int index =

                (z - minZ) * width

                        + (x - minX);

        int mask = 1 << filter.ordinal();

        int current =
                Byte.toUnsignedInt(filterMasks[index]);

        if (enabled) {

            current |= mask;

        } else {

            current &= ~mask;
        }

        filterMasks[index] = (byte) current;
    }

    public boolean hasFilter(

            int x,

            int z,

            StudentBlockFlags.Filter filter

    ) {

        if (!contains(x, z)) {

            return false;
        }

        int index =

                (z - minZ) * width

                        + (x - minX);

        int mask = 1 << filter.ordinal();

        return (

                Byte.toUnsignedInt(filterMasks[index])

                        & mask

        ) != 0;
    }

    public void clearFilters(int x, int z) {

        if (!contains(x, z)) {

            return;
        }

        int index =

                (z - minZ) * width

                        + (x - minX);

        filterMasks[index] = 0;
    }

    public int countFilter(

            StudentBlockFlags.Filter filter

    ) {

        int mask = 1 << filter.ordinal();

        int count = 0;

        for (byte filters : filterMasks) {

            if ((Byte.toUnsignedInt(filters) & mask) != 0) {

                count++;
            }
        }

        return count;
    }
}