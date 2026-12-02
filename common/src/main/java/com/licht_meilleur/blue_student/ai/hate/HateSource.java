package com.licht_meilleur.blue_student.ai.hate;

import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;
import com.licht_meilleur.blue_student.student.StudentId;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public record HateSource(

        HateSourceType type,

        String id

) {

    public static HateSource student(
            StudentId studentId
    ) {

        return new HateSource(

                HateSourceType.STUDENT,

                studentId.name()
        );
    }

    public static HateSource player(
            UUID uuid
    ) {

        return new HateSource(

                HateSourceType.PLAYER,

                uuid.toString()
        );
    }

    @Nullable
    public static HateSource from(
            @Nullable Entity entity
    ) {

        if (entity instanceof AbstractStudentEntity se) {

            return student(
                    se.getStudentId()
            );
        }

        if (entity instanceof Player player) {

            return player(
                    player.getUUID()
            );
        }

        return null;
    }

    public boolean isStudent() {

        return type == HateSourceType.STUDENT;
    }

    public boolean isPlayer() {

        return type == HateSourceType.PLAYER;
    }
}