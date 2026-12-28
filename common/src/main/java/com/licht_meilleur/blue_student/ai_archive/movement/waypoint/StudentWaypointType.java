package com.licht_meilleur.blue_student.ai_archive.movement.waypoint;

public enum StudentWaypointType {

    /*
     * 水平方向への中継移動。
     */
    HORIZONTAL,

    /*
     * 登攀開始・終了地点。
     */
    CLIMB_ENTRY,
    CLIMB_EXIT,

    /*
     * ジャンプ開始・終了地点。
     */
    JUMP_ENTRY,
    JUMP_LANDING,

    /*
     * 降下開始・終了地点。
     */
    DROP_ENTRY,
    DROP_LANDING,

    /*
     * 障害物を回り込む地点。
     */
    DETOUR,

    /*
     * 未確認の地形を調べる地点。
     */
    EXPLORE,

    /*
     * 最終目的地。
     */
    FINAL_DESTINATION
}