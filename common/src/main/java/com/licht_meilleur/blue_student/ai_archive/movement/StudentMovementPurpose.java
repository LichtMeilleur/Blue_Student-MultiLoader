package com.licht_meilleur.blue_student.ai_archive.movement;

public enum StudentMovementPurpose {

    /*
     * 指定地点への移動。
     */
    MOVE_TO,

    /*
     * オーナーへの追従。
     */
    FOLLOW,

    /*
     * 警備地点への帰還。
     */
    RETURN,

    /*
     * トランシーバーによる集合。
     */
    RALLY,

    /*
     * 敵への接近。
     */
    APPROACH,

    /*
     * 敵からの退避。
     */
    RETREAT,

    /*
     * 戦闘地点の変更。
     */
    REPOSITION,

    /*
     * 遮蔽物への移動。
     */
    TAKE_COVER,

    /*
     * 高所の確保。
     */
    TAKE_HIGH_GROUND,

    /*
     * 緊急回避。
     */
    EVADE,

    /*
     * 休息・食事地点への移動。
     */
    RECOVER,

    /*
     * ベッドなどの施設への移動。
     */
    FACILITY
}