package com.licht_meilleur.blue_student.ai.vision;

import com.licht_meilleur.blue_student.ai.vision.spatial.StudentBlockFlags;

import java.util.BitSet;

public final class StudentVisionLayer {

    private final int depth;

    private final int width;

    private final int height;

    /*
     * 各方向区画の代表ブロック属性。
     */
    private final short[] cells;

    /*
     * 手前の遮蔽物によって
     * 調査対象外になった場所。
     */
    private final BitSet occluded;

    /*
     * 次レイヤーへ引き継ぐ認識マスク。
     */
    private BitSet outgoingMask;

    public StudentVisionLayer(

            int depth,

            int width,

            int height

    ) {

        this.depth = depth;

        this.width = width;

        this.height = height;

        this.cells = new short[
                width * height
                ];

        this.occluded = new BitSet(
                width * height
        );

        this.outgoingMask = new BitSet(
                width * height
        );
    }

    public int index(int x, int y) {

        return y * width + x;
    }

    public void setCell(
            int index,
            short flags
    ) {

        cells[index] = flags;
    }

    public short getCell(
            int x,
            int y
    ) {

        return cells[index(x, y)];
    }

    public short getCell(int index) {

        return cells[index];
    }

    public void markOccluded(int index) {

        occluded.set(index);

        cells[index] =
                StudentBlockFlags.UNKNOWN;
    }

    public boolean isOccluded(
            int x,
            int y
    ) {

        return occluded.get(
                index(x, y)
        );
    }

    public boolean isOccluded(int index) {

        return occluded.get(index);
    }

    public void setOutgoingMask(
            BitSet mask
    ) {

        outgoingMask =
                (BitSet) mask.clone();
    }

    public boolean canSeeFurther(
            int x,
            int y
    ) {

        return outgoingMask.get(
                index(x, y)
        );
    }

    public int outgoingCount() {

        return outgoingMask.cardinality();
    }

    public int knownCount() {

        int count = 0;

        for (short flags : cells) {

            if (StudentBlockFlags.isKnown(flags)) {

                count++;
            }
        }

        return count;
    }

    public int depth() {

        return depth;
    }

    public int width() {

        return width;
    }

    public int height() {

        return height;
    }
}