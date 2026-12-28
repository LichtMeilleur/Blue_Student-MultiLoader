package com.licht_meilleur.blue_student.ai_archive.vision.terrain;

public enum StudentTerrainFeature {

    /*
     * 足場関係。
     */
    FOOTING,

    NARROW_FOOTING,

    OPEN_FOOTING,

    /*
     * 高低差。
     */
    STEP_UP,

    STEP_DOWN,

    UPPER_FOOTING,

    LOWER_FOOTING,

    /*
     * 特殊移動に利用できる特徴。
     */
    CLIMBABLE,

    GAP,

    DROP_EDGE,

    /*
     * 危険・情報不足。
     */
    DANGEROUS,

    UNCONFIRMED
}