package com.licht_meilleur.blue_student.ai_archive.movement.strategy;

import com.licht_meilleur.blue_student.ai_archive.movement.StudentMovementPurpose;

import java.util.List;

public interface StudentMovementStrategy {

    /*
     * このStrategyが対応する移動目的。
     */
    boolean supports(StudentMovementPurpose purpose);

    /*
     * 移動先候補を探索・評価する。
     *
     * 実際の移動は行わない。
     */
    List<StudentMovementCandidate> findCandidates(
            StudentMovementContext context
    );
}