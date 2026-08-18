package com.licht_meilleur.blue_student.network;

import java.util.Objects;
import java.util.function.Consumer;

public final class BlueStudentClientPacketBridge {

    private static Consumer<ShotFxPayload>
            shotFxHandler =
            payload -> {
            };

    private BlueStudentClientPacketBridge() {
    }

    public static void bindShotFxHandler(
            Consumer<ShotFxPayload> handler
    ) {
        shotFxHandler =
                Objects.requireNonNull(
                        handler,
                        "Blue Student client shot FX handler"
                );
    }

    public static void handleShotFx(
            ShotFxPayload payload
    ) {
        if (payload == null) {
            return;
        }

        shotFxHandler.accept(
                payload
        );
    }
}