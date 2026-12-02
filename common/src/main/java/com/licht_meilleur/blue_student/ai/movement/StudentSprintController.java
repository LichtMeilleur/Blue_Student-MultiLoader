package com.licht_meilleur.blue_student.ai.movement;

public final class StudentSprintController {

    /*
     * 通常戦闘時の走行速度。
     */
    public static final double RUN_SPEED = 1.35D;

    /*
     * 全力走行速度。
     */
    public static final double SPRINT_SPEED = 2.50D;

    private StudentSprintController() {
    }

    public static boolean shouldSprint(

            StudentStamina stamina,

            boolean sprintRequested
    ) {

        return sprintRequested

                && stamina.canSprint();
    }

    public static double getMovementSpeed(

            StudentStamina stamina,

            boolean sprintRequested
    ) {

        return shouldSprint(
                stamina,
                sprintRequested
        )

                ? SPRINT_SPEED

                : RUN_SPEED;
    }
}