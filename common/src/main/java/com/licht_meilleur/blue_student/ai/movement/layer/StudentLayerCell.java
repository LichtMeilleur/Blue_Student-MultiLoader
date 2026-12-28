package com.licht_meilleur.blue_student.ai.movement.layer;

public enum StudentLayerCell {

    /*
     * 情報不足・未分析。
     */
    UNKNOWN,

    /*
     * 支持面が存在しない。
     */
    NO_FOOTING,

    /*
     * 身体が入る空間が塞がっている。
     */
    BLOCKED,

    /*
     * 危険な地形。
     */
    DANGEROUS,

    /*
     * 移動に利用できる足場候補。
     */
    FOOTING,

    /*
     * はしごなどの登攀可能空間。
     */
    CLIMBABLE;

    public boolean isWalkable() {

        return this == FOOTING;
    }

    public boolean isUnknown() {

        return this == UNKNOWN;
    }
}