package com.licht_meilleur.blue_student.ai_archive.core;

public interface StudentThoughtModule {

    /*
     * 担当する思考分野。
     */
    StudentThoughtDomain getDomain();

    /*
     * この思考を実行する条件。
     */
    boolean canThink(

            StudentBrainContext context,

            StudentBrainPlan current
    );

    /*
     * 実行する行動を提案する。
     */
    StudentBrainPlan think(

            StudentBrainContext context,

            StudentMemory memory,

            StudentBrainPlan current
    );

    /*
     * 思考分野へ切り替わった時。
     */
    default void onEnter(

            StudentBrainContext context,

            StudentMemory memory
    ) {
    }

    /*
     * 別の思考分野へ切り替わった時。
     */
    default void onExit(

            StudentMemory memory
    ) {
    }
}