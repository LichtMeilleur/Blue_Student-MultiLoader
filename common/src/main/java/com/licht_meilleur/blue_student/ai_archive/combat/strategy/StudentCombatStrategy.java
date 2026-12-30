package com.licht_meilleur.blue_student.ai_archive.combat.strategy;

import com.licht_meilleur.blue_student.ai_archive.core.StudentDecision;
import com.licht_meilleur.blue_student.ai_archive.core.StudentMemory;
import com.licht_meilleur.blue_student.ai_archive.core.StudentPerception;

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