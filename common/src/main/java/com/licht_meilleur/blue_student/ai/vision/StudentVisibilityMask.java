package com.licht_meilleur.blue_student.ai.vision;

import java.util.BitSet;

public final class StudentVisibilityMask {

    private final int width;

    private final int height;

    private final BitSet active;

    public StudentVisibilityMask(

            int width,

            int height

    ) {

        this.width = width;

        this.height = height;

        this.active = new BitSet(
                width * height
        );

        /*
         * 最初は全方向を認識可能とする。
         */
        active.set(
                0,
                width * height
        );
    }

    public int index(int x, int y) {

        return y * width + x;
    }

    public boolean isActive(int x, int y) {

        return active.get(
                index(x, y)
        );
    }

    public boolean isActive(int index) {

        return active.get(index);
    }

    /*
     * 遮蔽物に到達した方向を無効化。
     */
    public void block(int x, int y) {

        active.clear(
                index(x, y)
        );
    }

    public void block(int index) {

        active.clear(index);
    }

    public boolean isEmpty() {

        return active.isEmpty();
    }

    public int activeCount() {

        return active.cardinality();
    }

    public BitSet copyBits() {

        return (BitSet) active.clone();
    }

    public int width() {

        return width;
    }

    public int height() {

        return height;
    }
}