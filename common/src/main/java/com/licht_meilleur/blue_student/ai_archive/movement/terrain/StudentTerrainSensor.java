package com.licht_meilleur.blue_student.ai_archive.movement.terrain;

import com.licht_meilleur.blue_student.ai.terrain.jump.StudentJumpProfile;

import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public final class StudentTerrainSensor {

    private static final int MAX_GAP_SEARCH = 8;
    private static final int MAX_HEIGHT_SEARCH = 5;
    private static final int MAX_DROP_SEARCH = 8;
    private static final int MAX_CLIMB_SEARCH = 8;

    /*
     * 生徒が覚えている地形攻略パターン。
     */
    private final List<StudentTerrainPattern> patterns =
            List.of(
                    new StudentFlatTerrainPattern(),
                    new StudentGapJumpPattern(),
                    new StudentClimbablePattern(),
                    new StudentDropDownPattern()
            );

    /*
     * 既存のTerrainMonitorとの互換性を維持。
     */
    @Nullable
    public StudentTerrainDecision analyze(
            PathfinderMob mob,
            Vec3 desiredDirection
    ) {

        if (desiredDirection.lengthSqr() < 1.0E-8D) {
            return null;
        }

        List<StudentTerrainDecision> candidates =
                analyzeCandidates(
                        mob,
                        desiredDirection
                );

        /*
         * 通常移動中の地形監視では、
         * 普通に歩ける場合を優先する。
         */
        StudentTerrainAction[] priority = {
                StudentTerrainAction.WALK,
                StudentTerrainAction.JUMP,
                StudentTerrainAction.CLIMB,
                StudentTerrainAction.DROP
        };

        for (StudentTerrainAction action : priority) {

            for (StudentTerrainDecision candidate
                    : candidates) {

                if (candidate.action() == action) {
                    return candidate;
                }
            }
        }

        /*
         * 全パターンが成立しなかった場合のみ、
         * 移動不能と判断する。
         */
        for (StudentTerrainDecision candidate
                : candidates) {

            if (candidate.action()
                    == StudentTerrainAction.BLOCKED) {

                return candidate;
            }
        }

        return StudentTerrainDecision.blocked(
                mob.position(),
                "no_known_pattern"
        );
    }

    /*
     * 実際の現在位置から、
     * 使用可能な移動パターンをすべて取得する。
     */
    public List<StudentTerrainDecision> analyzeCandidates(
            PathfinderMob mob,
            Vec3 desiredDirection
    ) {

        return analyzeCandidates(
                mob,
                mob.position(),
                desiredDirection
        );
    }

    /*
     * 仮想位置からの地形分析にも対応。
     * 実際の生徒は移動させない。
     */
    public List<StudentTerrainDecision> analyzeCandidates(
            PathfinderMob mob,
            Vec3 virtualPosition,
            Vec3 desiredDirection
    ) {

        if (desiredDirection.horizontalDistanceSqr()
                < 1.0E-8D) {

            return List.of();
        }

        StudentJumpProfile profile =
                StudentJumpProfile.capture(mob);

        int jumpHeight = Math.min(
                MAX_HEIGHT_SEARCH,
                Math.max(
                        0,
                        (int) Math.floor(
                                profile.getMaximumJumpHeight()
                        )
                )
        );

        int dropHeight = Math.min(
                MAX_DROP_SEARCH,
                Math.max(
                        0,
                        (int) Math.floor(
                                profile.safeFallDistance()
                        )
                )
        );

        StudentTerrainContext context =
                new StudentTerrainContext(
                        mob,
                        mob.level(),
                        virtualPosition,
                        desiredDirection.normalize(),
                        MAX_GAP_SEARCH,
                        jumpHeight,
                        dropHeight,
                        MAX_CLIMB_SEARCH
                );

        List<StudentTerrainDecision> candidates =
                new ArrayList<>();

        /*
         * 一つのパターンが成立しても終了しない。
         *
         * BLOCKEDが返されても、
         * 他の解法の分析を継続する。
         */
        for (StudentTerrainPattern pattern : patterns) {

            StudentTerrainDecision result =
                    pattern.analyze(context);

            if (result != null) {
                candidates.add(result);
            }
        }

        return List.copyOf(candidates);
    }
}