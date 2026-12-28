package com.licht_meilleur.blue_student.ai_archive.movement.strategy;

import com.licht_meilleur.blue_student.ai_archive.movement.StudentMovementMemory;
import com.licht_meilleur.blue_student.ai_archive.movement.StudentMovementRequest;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.function.Predicate;

public record StudentMovementContext(

        PathfinderMob mob,

        StudentMovementRequest request,

        StudentMovementMemory memory,

        Predicate<Vec3> positionAllowed,

        long gameTime

) {

    public Level level() {

        return mob.level();
    }

    public Vec3 position() {

        return mob.position();
    }

    public LivingEntity reference() {

        return request.referenceEntity();
    }

    public boolean hasValidReference() {

        LivingEntity reference = reference();

        return reference != null

                && reference.isAlive()

                && !reference.isRemoved()

                && reference.level() == level();
    }

    public boolean isPositionAllowed(Vec3 position) {

        return positionAllowed.test(position);
    }

    public double getMemoryPenalty(Vec3 position) {

        return memory.getPositionPenalty(

                position,

                gameTime
        );
    }

    public double getReferenceDistance(Vec3 position) {

        if (!hasValidReference()) {

            return Double.POSITIVE_INFINITY;
        }

        return position.distanceTo(
                reference().position()
        );
    }

    public Vec3 directionAwayFromReference() {

        if (!hasValidReference()) {

            return Vec3.ZERO;
        }

        Vec3 difference = position().subtract(
                reference().position()
        );

        return new Vec3(

                difference.x,

                0.0D,

                difference.z

        ).normalize();
    }
}