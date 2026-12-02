package com.licht_meilleur.blue_student.ai.movement.terrain;

import com.licht_meilleur.blue_student.ai.movement.terrain.jump.StudentJumpProfile;

import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class StudentTerrainSensor {

    private static final int MAX_GAP_SEARCH = 8;

    private static final int MAX_HEIGHT_SEARCH = 5;

    private static final int MAX_DROP_SEARCH = 8;

    private static final int MAX_CLIMB_SEARCH = 8;

    private final List<StudentTerrainPattern> patterns =
            List.of(

                    new StudentClimbablePattern(),

                    new StudentFlatTerrainPattern(),

                    new StudentGapJumpPattern(),

                    new StudentDropDownPattern()
            );

    @Nullable
    public StudentTerrainDecision analyze(

            PathfinderMob mob,

            Vec3 desiredDirection

    ) {

        if (desiredDirection.lengthSqr() < 1.0E-8D) {

            return null;
        }

        /*
         * 生徒自身の身体能力を取得。
         */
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

                        mob.position(),

                        desiredDirection.normalize(),

                        MAX_GAP_SEARCH,

                        jumpHeight,

                        dropHeight,

                        MAX_CLIMB_SEARCH
                );

        for (StudentTerrainPattern pattern : patterns) {

            StudentTerrainDecision result =
                    pattern.analyze(context);

            if (result != null) {

                return result;
            }
        }

        return StudentTerrainDecision.blocked(

                mob.position(),

                "no_known_pattern"
        );
    }
}