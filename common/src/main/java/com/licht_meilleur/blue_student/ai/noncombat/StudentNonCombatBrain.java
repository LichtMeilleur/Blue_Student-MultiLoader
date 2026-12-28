package com.licht_meilleur.blue_student.ai.noncombat;

import com.licht_meilleur.blue_student.ai.core.StudentBrainPlan;
import com.licht_meilleur.blue_student.ai.noncombat.follow.StudentFollowBrain;
import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;
import com.licht_meilleur.blue_student.student.StudentAiMode;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** 非戦闘分野の専門思考を選択する。移動の実行はMovementBrainに任せる。 */
public final class StudentNonCombatBrain {
    private final StudentFollowBrain followBrain = new StudentFollowBrain();

    private static final double GUARD_START_DISTANCE = 3.0D;
    private static final double GUARD_STOP_DISTANCE = 1.0D;
    private static final double GUARD_SPEED = 1.35D;
    private static final double RALLY_START_DISTANCE = 2.0D;
    private static final double RALLY_STOP_DISTANCE = 1.0D;
    private static final double RALLY_SPEED = 1.35D;

    @Nullable
    public StudentBrainPlan think(AbstractStudentEntity student,
                                  @Nullable StudentBrainPlan current) {
        // トランシーバーは既存と同様に優先する。
        if (student.hasTransceiverCommand()) {
            return thinkPosition(student, current, student.getTransceiverTargetPos(),
                    StudentBrainPlan.Objective.RALLY_TO_POSITION,
                    RALLY_START_DISTANCE, RALLY_STOP_DISTANCE, RALLY_SPEED,
                    "transceiver_command");
        }
        StudentAiMode mode = student.getEffectiveAiMode();
        if (mode == StudentAiMode.FOLLOW) {
            return followBrain.think(student, current);
        }
        if (mode == StudentAiMode.SECURITY) {
            return thinkPosition(student, current, student.getEffectiveSecurityPos(),
                    StudentBrainPlan.Objective.GUARD_POSITION,
                    GUARD_START_DISTANCE, GUARD_STOP_DISTANCE, GUARD_SPEED,
                    "guard_position");
        }
        return null;
    }

    /** 警備・指定地点の既存処理を維持。専門思考化は次段階。 */
    @Nullable
    private StudentBrainPlan thinkPosition(AbstractStudentEntity student,
                                          @Nullable StudentBrainPlan current,
                                          @Nullable BlockPos target,
                                          StudentBrainPlan.Objective objective,
                                          double startDistance,
                                          double stopDistance,
                                          double speed,
                                          String reason) {
        if (target == null) return null;
        Vec3 destination = new Vec3(target.getX() + 0.5D, target.getY(), target.getZ() + 0.5D);
        boolean continuing = current != null
                && current.objective() == objective
                && current.destination().equals(destination);
        double limit = continuing ? stopDistance : startDistance;
        if (student.position().distanceToSqr(destination) <= limit * limit) return null;
        return new StudentBrainPlan(StudentBrainPlan.Domain.NON_COMBAT,
                objective, destination, speed, reason);
    }
}
