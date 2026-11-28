package com.licht_meilleur.blue_student.ai;

import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;
import com.licht_meilleur.blue_student.entity.HinaEntity;
import com.licht_meilleur.blue_student.student.IStudentEntity;
import com.licht_meilleur.blue_student.student.StudentAiMode;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

public class StudentSecurityGoal extends Goal {

    private final PathfinderMob mob;
    private final ISecurityPosProvider security;
    private final IStudentEntity student;
    private final double speed;

    private int repathCooldown = 0;

    private BlockPos lastDestination;

    private static final int REPATH_INTERVAL = 10;

    private static final double RETURN_DIST = 3.0D;

    private static final double COMMAND_RETURN_DIST = 1.0D;

    public interface ISecurityPosProvider {

        BlockPos getSecurityPos();

        void setSecurityPos(BlockPos pos);
    }

    public StudentSecurityGoal(
            AbstractStudentEntity entity,
            double speed
    ) {
        this(
                entity,
                entity,
                new ISecurityPosProvider() {

                    @Override
                    public BlockPos getSecurityPos() {
                        return entity.getSecurityPos();
                    }

                    @Override
                    public void setSecurityPos(BlockPos pos) {
                        entity.setSecurityPos(pos);
                    }
                },
                speed
        );
    }

    public StudentSecurityGoal(
            PathfinderMob mob,
            IStudentEntity student,
            ISecurityPosProvider security,
            double speed
    ) {
        this.mob = mob;
        this.student = student;
        this.security = security;
        this.speed = speed;

        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    private boolean isCommanded() {
        return mob instanceof AbstractStudentEntity se
                && se.hasTransceiverCommand();
    }

    private StudentAiMode getEffectiveMode() {
        if (mob instanceof AbstractStudentEntity se) {
            return se.getEffectiveAiMode();
        }

        return student.getAiMode();
    }

    private BlockPos getDestination() {
        if (mob instanceof AbstractStudentEntity se
                && se.hasTransceiverCommand()) {

            return se.getTransceiverTargetPos();
        }

        return security.getSecurityPos();
    }

    private double getReturnDistance() {
        return isCommanded()
                ? COMMAND_RETURN_DIST
                : RETURN_DIST;
    }

    @Override
    public boolean canUse() {

        if (mob instanceof AbstractStudentEntity se
                && se.isLifeLockedForGoal()) {
            return false;
        }

        if (getEffectiveMode() != StudentAiMode.SECURITY) {
            return false;
        }

        LivingEntity target = mob.getTarget();

        if (target != null && target.isAlive()) {
            return false;
        }

        BlockPos pos = getDestination();

        if (pos == null) {
            return !isCommanded();
        }

        double distance = getReturnDistance();

        Vec3 destination =
                StudentFlightMovement.getDestination(
                        mob,
                        pos
                );

        return mob.distanceToSqr(destination)
                > distance * distance;
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public void start() {
        repathCooldown = 0;
        lastDestination = null;
    }

    @Override
    public void stop() {

        StudentFlightMovement.stop(mob);

        repathCooldown = 0;

        lastDestination = null;
    }

    @Override
    public void tick() {

        BlockPos pos = getDestination();

        if (pos == null) {

            /*
             * 通常警備の場合のみ、
             * 現在位置を警備地点として登録する。
             */
            if (!isCommanded()) {
                security.setSecurityPos(
                        mob.blockPosition()
                );
            }

            return;
        }

        /*
         * 指定地点が更新された場合は
         * クールダウンを待たずに再探索する。
         */
        if (!pos.equals(lastDestination)) {

            lastDestination = pos.immutable();
            repathCooldown = 0;

            mob.getNavigation().stop();
        }


        double distance = getReturnDistance();

        Vec3 destination =
                StudentFlightMovement.getDestination(
                        mob,
                        pos
                );

        double dist2 =
                mob.distanceToSqr(destination);

        /*
         * ヒナが着地処理中の場合は
         * 飛行移動を上書きしない。
         */
        if (mob instanceof HinaEntity hina
                && hina.isFlyLanding()) {

            mob.getNavigation().stop();

            return;
        }

        if (dist2 <= distance * distance) {

            StudentFlightMovement.stop(mob);

            return;
        }

        /*
         * 飛行中は直接移動。
         */
        if (StudentFlightMovement.isFlying(mob)) {

            StudentFlightMovement.moveToward(
                    mob,
                    destination
            );

            return;
        }

        /*
         * 地上移動。
         */
        if (repathCooldown > 0) {

            repathCooldown--;

            return;
        }

        repathCooldown = REPATH_INTERVAL;

        mob.getNavigation().moveTo(
                destination.x,
                destination.y,
                destination.z,
                speed
        );
    }
}