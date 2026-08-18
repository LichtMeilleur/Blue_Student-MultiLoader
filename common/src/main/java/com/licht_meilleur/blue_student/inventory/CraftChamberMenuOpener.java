package com.licht_meilleur.blue_student.inventory;

import com.licht_meilleur.blue_student.block.entity.CraftChamberBlockEntity;
import net.minecraft.server.level.ServerPlayer;

import java.util.Objects;

public final class CraftChamberMenuOpener {

    @FunctionalInterface
    public interface Opener {

        void open(
                ServerPlayer player,
                CraftChamberBlockEntity chamber
        );
    }

    private static Opener opener;

    private CraftChamberMenuOpener() {
    }

    public static void bind(
            Opener newOpener
    ) {
        opener =
                Objects.requireNonNull(
                        newOpener,
                        "Blue Student craft chamber menu opener"
                );
    }

    public static void open(
            ServerPlayer player,
            CraftChamberBlockEntity chamber
    ) {
        if (player == null
                || chamber == null) {
            return;
        }

        if (opener == null) {
            throw new IllegalStateException(
                    "CraftChamberMenuOpener is not bound"
            );
        }

        opener.open(
                player,
                chamber
        );
    }
}