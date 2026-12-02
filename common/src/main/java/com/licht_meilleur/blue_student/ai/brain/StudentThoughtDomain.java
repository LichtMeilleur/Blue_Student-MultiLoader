package com.licht_meilleur.blue_student.ai.brain;

public enum StudentThoughtDomain {

    /*
     * 通常戦闘。
     */
    COMBAT,

    /*
     * 生存・退避・反撃。
     */
    ESCAPE,

    /*
     * 追従・警備・日常行動。
     */
    NON_COMBAT,

    /*
     * 休息・睡眠。
     * 将来実装。
     */
    REST,

    /*
     * 固有施設などの利用。
     * 将来実装。
     */
    FACILITY
}