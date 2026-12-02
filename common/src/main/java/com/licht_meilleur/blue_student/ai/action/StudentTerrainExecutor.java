package com.licht_meilleur.blue_student.ai.action;

import com.licht_meilleur.blue_student.ai.action.terrain.StudentClimbAction;
import com.licht_meilleur.blue_student.ai.action.terrain.StudentJumpAction;
import com.licht_meilleur.blue_student.ai.debug.StudentAiDebug;

import com.licht_meilleur.blue_student.ai.movement.terrain.StudentTerrainAction;
import com.licht_meilleur.blue_student.ai.movement.terrain.StudentTerrainDecision;

import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

public final class StudentTerrainExecutor {

    private static final int MAX_ACTION_TICKS = 40;

    private static final double ARRIVAL_DISTANCE = 0.45D;

    private final PathfinderMob mob;

    private final StudentJumpAction jumpAction;

    private final StudentClimbAction climbAction;

    /*
     * 飛び降り処理用。
     */
    @Nullable
    private StudentTerrainDecision activeDecision;

    private int actionTicks;

    private boolean leftGround;

    public StudentTerrainExecutor(PathfinderMob mob) {

        this.mob = mob;

        this.jumpAction =
                new StudentJumpAction(mob);

        this.climbAction =
                new StudentClimbAction(mob);
    }

    public boolean isActive() {

        return activeDecision != null

                || jumpAction.isActive()

                || climbAction.isActive();
    }

    public boolean isJumping() {

        return jumpAction.isActive();
    }

    public boolean start(

            StudentTerrainDecision decision,

            double speed

    ) {

        if (isActive() || !mob.onGround()) {

            return false;
        }

        switch (decision.action()) {

            case JUMP -> {

                return jumpAction.start(decision);
            }

            case CLIMB -> {

                return climbAction.start(decision);
            }

            case DROP -> {

                return startDrop(decision);
            }

            default -> {

                return false;
            }
        }
    }

    private boolean startDrop(
            StudentTerrainDecision decision
    ) {

        mob.getNavigation().stop();

        activeDecision = decision;

        actionTicks = 0;

        leftGround = false;

        log(

                "START " + decision.reason()

                        + " Origin=" + mob.position()

                        + " Target=" + decision.target()
        );

        return true;
    }

    public void tick(double speed) {

        if (jumpAction.isActive()) {

            jumpAction.tick();

            return;
        }

        if (climbAction.isActive()) {

            climbAction.tick();

            return;
        }

        if (activeDecision != null) {

            tickDrop(speed);
        }
    }

    /*
     * 既存の飛び降り処理を維持。
     */
    private void tickDrop(double speed) {

        if (activeDecision == null) {

            return;
        }

        actionTicks++;

        Vec3 target = activeDecision.target();

        if (!mob.onGround()) {

            leftGround = true;
        }

        double horizontalDistance =
                Math.hypot(
                        target.x - mob.getX(),
                        target.z - mob.getZ()
                );

        double verticalDistance =
                Math.abs(
                        target.y - mob.getY()
                );

        if (mob.onGround()

                && horizontalDistance <= ARRIVAL_DISTANCE

                && verticalDistance <= 0.35D) {

            finishDrop(true, "arrived");

            return;
        }

        if (leftGround
                && mob.onGround()
                && verticalDistance > 0.5D) {

            finishDrop(
                    false,
                    "unexpected_landing"
            );

            return;
        }

        if (actionTicks >= MAX_ACTION_TICKS) {

            finishDrop(false, "timeout");

            return;
        }

        mob.getMoveControl().setWantedPosition(

                target.x,

                target.y,

                target.z,

                speed
        );
    }

    private void finishDrop(

            boolean success,

            String reason

    ) {

        log(

                (success ? "SUCCESS " : "FAILED ")

                        + reason

                        + " Position=" + mob.position()

                        + " Ticks=" + actionTicks
        );

        stop();
    }

    public void stop() {

        if (jumpAction.isActive()) {

            jumpAction.stop();
        }

        if (climbAction.isActive()) {

            climbAction.stop();
        }

        activeDecision = null;

        actionTicks = 0;

        leftGround = false;

        mob.getNavigation().stop();

        mob.getMoveControl().setWait();

        mob.setSpeed(0.0F);

        mob.xxa = 0.0F;

        mob.yya = 0.0F;

        mob.zza = 0.0F;
    }

    private void log(String message) {

        StudentAiDebug.log(

                StudentAiDebug.TERRAIN_JUMP,

                "[TERRAIN-ACTION] "

                        + mob.getName().getString()

                        + " "

                        + message
        );
    }
}