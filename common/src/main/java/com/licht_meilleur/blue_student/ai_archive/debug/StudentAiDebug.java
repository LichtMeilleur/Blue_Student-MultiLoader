package com.licht_meilleur.blue_student.ai_archive.debug;

public final class StudentAiDebug {

    public static final boolean ENABLED = true;

    /*
     * 新Brain関連。
     */
    public static final boolean BRAIN = true;
    public static final boolean BRAIN_STATUS = true;
    public static final boolean BRAIN_START = true;
    public static final boolean ESCAPE = true;

    /*
     * 旧戦闘・移動AI。
     */
    public static final boolean COMBAT = false;
    public static final boolean LEGACY_ESCAPE = false;
    public static final boolean PATH = false;
    public static final boolean EVADE = false;

    /*
     * 認識・味方との連携。
     */
    public static final boolean PERCEPTION = false;
    public static final boolean FIRE_LANE = false;

    /*
     * ヘイト管理。
     */
    public static final boolean HATE = false;
    public static final boolean HATE_SWITCH = true;

    /*
     * 射撃。
     */
    public static final boolean WEAPON = false;
    public static final boolean BULLET = false;

    /*
     * 特殊形態・固有能力。
     */
    public static final boolean BR_ACTION = false;
    public static final boolean BR_ANIMATION = false;
    public static final boolean FLIGHT = false;


    /*
     * 地形認識・特殊移動。
     */
    public static final boolean TERRAIN = true;

    public static final boolean TERRAIN_JUMP = true;

    public static final boolean TERRAIN_CLIMB = true;

    /*
     * ジャンプの予測軌道と実測軌道を表示する。
     */
    public static final boolean TERRAIN_JUMP_PARTICLES = true;

    /*
     * 通常経路と特殊地形移動の統合。
     */
    public static final boolean ROUTE = true;

    /*
     * 共通移動思考の判断。
     */
    public static final boolean MOVEMENT_BRAIN = true;

    private StudentAiDebug() {
    }

    public static void log(

            boolean category,

            String message
    ) {

        if (!ENABLED || !category) {

            return;
        }

        System.out.println(message);
    }
}