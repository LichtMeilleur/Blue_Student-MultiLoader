package com.licht_meilleur.blue_student.ai.strategy;

import com.licht_meilleur.blue_student.ai.brain.StudentDecision;
import com.licht_meilleur.blue_student.ai.brain.StudentMemory;
import com.licht_meilleur.blue_student.ai.brain.StudentPerception;

import java.util.List;

public interface StudentCombatStrategy {

    StudentCombatProfile getProfile(
            StudentPerception perception
    );

    List<StudentDecision> evaluate(
            StudentPerception perception,
            StudentMemory memory
    );
}