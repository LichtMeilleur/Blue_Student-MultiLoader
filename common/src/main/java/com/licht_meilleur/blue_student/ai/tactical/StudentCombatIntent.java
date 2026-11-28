package com.licht_meilleur.blue_student.ai.tactical;

public enum StudentCombatIntent {

    /*
     * 射程外、または射線が通らない。
     */
    APPROACH,

    /*
     * 現在位置から射撃を継続。
     */
    HOLD_AND_FIRE,

    /*
     * 敵に対して横方向へ移動しながら射撃。
     */
    STRAFE,

    /*
     * 危険な接近に対する後退。
     */
    RETREAT,

    /*
     * 遮蔽物へ移動。
     */
    MOVE_TO_COVER,

    /*
     * 遮蔽物を利用した射撃。
     */
    COVER_FIRE,

    /*
     * リロード。
     */
    RELOAD_IN_COVER,

    /*
     * 有効な移動先が存在しない場合の迎撃。
     */
    LAST_STAND
}