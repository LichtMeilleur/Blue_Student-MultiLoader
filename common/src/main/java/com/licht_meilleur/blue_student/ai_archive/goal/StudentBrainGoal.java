package com.licht_meilleur.blue_student.ai_archive.goal;

import com.licht_meilleur.blue_student.ai.goal.StudentCombatGoal;
import com.licht_meilleur.blue_student.student.IStudentEntity;
import net.minecraft.world.entity.PathfinderMob;

public final class StudentBrainGoal
        extends StudentCombatGoal {

    public StudentBrainGoal(

            PathfinderMob mob,

            IStudentEntity student
    ) {

        super(

                mob,

                student,

                true
        );
    }
}