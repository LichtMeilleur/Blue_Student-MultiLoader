package com.licht_meilleur.blue_student.ai.goal;

import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;
import com.licht_meilleur.blue_student.student.IStudentEntity;
import com.licht_meilleur.blue_student.student.StudentAiMode;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.goal.Goal;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.vehicle.boat.Boat;
import net.minecraft.world.entity.vehicle.boat.ChestBoat;

import java.util.EnumSet;

public class StudentRideWithOwnerGoal extends Goal {
    private final PathfinderMob mob;
    private final IStudentEntity student;

    private Player owner;
    private Entity ownerVehicle;

    public StudentRideWithOwnerGoal(PathfinderMob mob, IStudentEntity student) {
        this.mob = mob;
        this.student = student;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {

        if (!(mob.level() instanceof ServerLevel)) {
            return false;
        }

        if (!canRideWithOwner()) {
            return false;
        }

        owner = resolveOwner();

        if (owner == null
                || !owner.isAlive()
                || owner.level() != mob.level()) {
            return false;
        }

        ownerVehicle = owner.getVehicle();

        if (!isBoatLike(ownerVehicle)) {
            return false;
        }

        if (mob.getVehicle() == ownerVehicle) {
            return false;
        }

        return mob.distanceToSqr(owner)
                < 5.0D * 5.0D;
    }

    @Override
    public boolean canContinueToUse() {

        if (!(mob.level() instanceof ServerLevel)) {
            return false;
        }

        if (!canRideWithOwner()) {
            return false;
        }

        if (owner == null
                || !owner.isAlive()
                || owner.level() != mob.level()) {
            return false;
        }

        ownerVehicle = owner.getVehicle();

        if (!isBoatLike(ownerVehicle)) {
            return false;
        }

        return mob.getVehicle() != ownerVehicle;
    }

    @Override
    public void start() {
        mob.getNavigation().stop();
    }

    @Override
    public void stop() {

        mob.getNavigation().stop();

        owner = null;
        ownerVehicle = null;
    }

    @Override
    public void tick() {
        if (owner == null || ownerVehicle == null) return;

        mob.getNavigation().moveTo(owner, 1.4);

        if (mob.distanceToSqr(owner) < (2.2 * 2.2)) {
            if (ownerVehicle.getPassengers().size() < 2) {
                mob.startRiding(ownerVehicle);
                mob.getNavigation().stop();
            }
        }
    }

    private Player resolveOwner() {

        if (student instanceof AbstractStudentEntity se) {
            return se.getOwnerPlayer();
        }

        if (student.getOwnerUuid() == null) {
            return null;
        }

        return mob.level().getPlayerByUUID(
                student.getOwnerUuid()
        );
    }

    private boolean isBoatLike(Entity e) {
        return (e instanceof Boat) || (e instanceof ChestBoat);
    }

    private boolean canRideWithOwner() {

        if (mob instanceof AbstractStudentEntity se) {

            if (se.isLifeLockedForGoal()
                    || se.hasTransceiverCommand()) {
                return false;
            }
        }

        StudentAiMode mode =
                student.getAiMode();

        return mode == StudentAiMode.FOLLOW
                || mode == StudentAiMode.SECURITY;
    }
}