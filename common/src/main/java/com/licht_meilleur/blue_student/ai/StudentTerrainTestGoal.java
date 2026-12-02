package com.licht_meilleur.blue_student.ai;

import com.licht_meilleur.blue_student.ai.action.StudentTerrainExecutor;
import com.licht_meilleur.blue_student.ai.brain.StudentMovementMode;
import com.licht_meilleur.blue_student.ai.debug.StudentAiDebug;
import com.licht_meilleur.blue_student.ai.movement.terrain.StudentTerrainAction;
import com.licht_meilleur.blue_student.ai.movement.terrain.StudentTerrainDecision;
import com.licht_meilleur.blue_student.ai.movement.terrain.StudentTerrainSensor;
import com.licht_meilleur.blue_student.ai.tactical.StudentFacingController;

import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;
import com.licht_meilleur.blue_student.student.StudentAiMode;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

public final class StudentTerrainTestGoal extends Goal {

    /*
     * テスト用移動速度。
     *
     * WALK   = 1.0
     * RUN    = 1.35
     * SPRINT = 2.5
     */
    private static final double MOVE_SPEED = 1.35D;

    private static final double ARRIVAL_DISTANCE = 0.7D;

    private final AbstractStudentEntity student;

    private final StudentTerrainSensor terrainSensor;

    private final StudentTerrainExecutor terrainExecutor;

    @Nullable
    private BlockPos destination;

    private String lastPattern = "";

    public StudentTerrainTestGoal(
            AbstractStudentEntity student
    ) {

        this.student = student;

        this.terrainSensor =
                new StudentTerrainSensor();

        this.terrainExecutor =
                new StudentTerrainExecutor(student);

        setFlags(
                EnumSet.of(
                        Flag.MOVE,
                        Flag.LOOK,
                        Flag.JUMP
                )
        );
    }

    private boolean canRun() {

        return student.level() instanceof ServerLevel

                && student.isAlive()

                && !student.isLifeLockedForGoal()

                && !student.isPassenger()

                && !student.isInWater()

                && student.getEffectiveAiMode()
                == StudentAiMode.SECURITY

                && student.getEffectiveSecurityPos()
                != null;
    }

    @Override
    public boolean canUse() {

        if (!canRun()) {

            return false;
        }

        BlockPos position =
                student.getEffectiveSecurityPos();

        Vec3 goal =
                Vec3.atBottomCenterOf(position);

        return student.position().distanceToSqr(goal)

                > ARRIVAL_DISTANCE
                * ARRIVAL_DISTANCE;
    }

    @Override
    public boolean canContinueToUse() {

        return canRun()
                && (
                terrainExecutor.isActive()
                        || canUse()
        );
    }

    @Override
    public boolean requiresUpdateEveryTick() {

        return true;
    }

    @Override
    public void start() {

        destination =
                student.getEffectiveSecurityPos();

        lastPattern = "";

        student.getNavigation().stop();

        student.clearCombatFireRequests();
    }

    @Override
    public void tick() {

        /*
         * 特殊移動中は別の地形判定を行わない。
         */
        if (terrainExecutor.isActive()) {

            terrainExecutor.tick(MOVE_SPEED);

            StudentFacingController.faceMovement(student);

            return;
        }

        /*
         * 特殊移動中ではない場合でも、
         * 空中で新しい地形を判定しない。
         *
         * 着地してから次の行動を決める。
         */
        if (!student.onGround()) {

            return;
        }

        /*
         * トランシーバーの指定地点更新に対応。
         */
        BlockPos currentDestination =
                student.getEffectiveSecurityPos();

        if (currentDestination == null) {

            stop();

            return;
        }

        if (!currentDestination.equals(destination)) {

            destination = currentDestination;

            lastPattern = "";
        }

        Vec3 goal =
                Vec3.atBottomCenterOf(destination);

        Vec3 difference =
                goal.subtract(student.position());

        Vec3 direction = new Vec3(
                difference.x,
                0.0D,
                difference.z
        );

        if (direction.lengthSqr() < 0.0001D) {

            return;
        }

        /*
         * 前方地形を認識する。
         */
        StudentTerrainDecision decision =
                terrainSensor.analyze(
                        student,
                        direction.normalize()
                );

        if (decision == null) {

            stopMovement();

            return;
        }

        /*
         * 地形パターンが変わった場合だけログ出力。
         */
        if (!decision.reason().equals(lastPattern)) {

            lastPattern = decision.reason();

            StudentAiDebug.log(
                    StudentAiDebug.TERRAIN,

                    "[TERRAIN] "
                            + student.getStudentId()

                            + " Action="
                            + decision.action()

                            + " Pattern="
                            + decision.reason()

                            + " Position="
                            + student.position()

                            + " Target="
                            + decision.target()
            );
        }

        switch (decision.action()) {

            case WALK -> {

                student.getMoveControl().setWantedPosition(
                        decision.target().x,
                        decision.target().y,
                        decision.target().z,
                        MOVE_SPEED
                );

                student.setCombatMovementMode(
                        StudentMovementMode.RUN
                );
            }

            case JUMP, DROP, CLIMB -> {

                student.setCombatMovementMode(
                        StudentMovementMode.RUN
                );

                boolean started =
                        terrainExecutor.start(
                                decision,
                                MOVE_SPEED
                        );

                if (!started) {

                    stopMovement();
                }
            }

            case BLOCKED -> {

                stopMovement();
            }
        }

        StudentFacingController.faceMovement(student);
    }

    private void stopMovement() {

        student.getNavigation().stop();

        student.getMoveControl().setWait();

        student.setSpeed(0.0F);

        student.xxa = 0.0F;

        student.yya = 0.0F;

        student.zza = 0.0F;

        /*
         * 接地中の慣性による転落を防止。
         *
         * 空中の物理演算には干渉しない。
         */
        if (student.onGround()) {

            Vec3 motion =
                    student.getDeltaMovement();

            student.setDeltaMovement(

                    0.0D,

                    Math.min(motion.y, 0.0D),

                    0.0D
            );
        }

        student.setCombatMovementMode(
                StudentMovementMode.IDLE
        );
    }

    @Override
    public void stop() {

        terrainExecutor.stop();

        stopMovement();

        destination = null;

        lastPattern = "";
    }
}