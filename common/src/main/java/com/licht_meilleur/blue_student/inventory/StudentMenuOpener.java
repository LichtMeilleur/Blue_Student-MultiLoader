package com.licht_meilleur.blue_student.inventory;

import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;
import net.minecraft.server.level.ServerPlayer;

import java.util.Objects;

public final class StudentMenuOpener {

    @FunctionalInterface
    public interface Opener {

        void open(
                ServerPlayer player,
                AbstractStudentEntity student
        );
    }

    private static Opener opener;

    private StudentMenuOpener() {
    }

    public static void bind(
            Opener newOpener
    ) {
        opener =
                Objects.requireNonNull(
                        newOpener,
                        "Blue Student student menu opener"
                );
    }

    public static void open(
            ServerPlayer player,
            AbstractStudentEntity student
    ) {
        if (player == null
                || student == null) {
            return;
        }

        if (opener == null) {
            throw new IllegalStateException(
                    "StudentMenuOpener is not bound"
            );
        }

        opener.open(
                player,
                student
        );
    }
}