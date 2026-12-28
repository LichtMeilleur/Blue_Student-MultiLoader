package com.licht_meilleur.blue_student.ai.goal;

import com.licht_meilleur.blue_student.ai.core.StudentBrain;
import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;

import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;

public final class StudentBrainGoal extends Goal {

    private final StudentBrain brain;

    public StudentBrainGoal(AbstractStudentEntity student) {

        this.brain = new StudentBrain(student);

        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {

        return brain.wantsMovement();
    }

    @Override
    public boolean canContinueToUse() {

        return brain.wantsMovement();
    }

    @Override
    public boolean requiresUpdateEveryTick() {

        return true;
    }

    @Override
    public void tick() {

        brain.tick();
    }

    @Override
    public void stop() {

        brain.stop();
    }
}