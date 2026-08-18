package com.licht_meilleur.blue_student.inventory;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;

import java.util.Objects;
import java.util.function.Consumer;

public final class MenuOpeningBridge {

    @FunctionalInterface
    public interface Opener {

        void open(
                ServerPlayer player,
                MenuProvider provider,
                Consumer<
                        RegistryFriendlyByteBuf
                        > extraDataWriter
        );
    }

    private static Opener opener;

    private MenuOpeningBridge() {
    }

    public static void bind(
            Opener newOpener
    ) {
        opener =
                Objects.requireNonNull(
                        newOpener,
                        "Blue Student menu opener"
                );
    }

    public static void open(
            ServerPlayer player,
            MenuProvider provider,
            Consumer<
                    RegistryFriendlyByteBuf
                    > extraDataWriter
    ) {
        if (opener == null) {
            throw new IllegalStateException(
                    "Blue Student menu opener is not bound"
            );
        }

        opener.open(
                player,
                provider,
                extraDataWriter
        );
    }
}