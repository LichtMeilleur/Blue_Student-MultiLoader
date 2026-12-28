package com.licht_meilleur.blue_student.ai.core;

import net.minecraft.world.phys.Vec3;

public record StudentBrainPlan(

        Domain domain,

        Objective objective,

        Vec3 destination,

        double speed,

        String reason

) {

    /*
     * 思考分野。
     */
    public enum Domain {

        NON_COMBAT,

        COMBAT,

        ESCAPE,

        REST,

        FACILITY
    }

    /*
     * 行動の目的。
     */
    public enum Objective {

        FOLLOW_OWNER,

        GUARD_POSITION,

        RALLY_TO_POSITION
    }
}