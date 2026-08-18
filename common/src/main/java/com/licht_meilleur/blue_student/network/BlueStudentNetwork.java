package com.licht_meilleur.blue_student.network;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

public final class BlueStudentNetwork {

    /*
     * サーバー → クライアント
     */

    @FunctionalInterface
    public interface ShotFxSender {

        void send(
                Entity shooter,
                ShotFxPayload payload
        );
    }

    private static ShotFxSender shotFxSender =
            (shooter, payload) -> {
            };

    /*
     * クライアント → サーバー
     */

    private static Consumer<SetAiModePayload>
            setAiModeSender;

    private static Consumer<CallStudentPayload>
            callStudentSender;

    private static Consumer<CallBackStudentPayload>
            callBackStudentSender;

    private static Consumer<CraftChamberCraftPayload>
            craftChamberCraftSender;

    private BlueStudentNetwork() {
    }

    /*
     * サーバー → クライアント
     */

    public static void bindShotFxSender(
            ShotFxSender sender
    ) {
        shotFxSender =
                Objects.requireNonNull(
                        sender,
                        "Blue Student shot FX sender"
                );
    }

    public static void sendShotFx(
            Entity shooter,
            Vec3 start,
            int fxTypeOrdinal,
            float fxWidth,
            float travelDist,
            List<Vec3> directions
    ) {
        if (shooter == null
                || start == null) {
            return;
        }

        if (!(shooter.level()
                instanceof ServerLevel)) {
            return;
        }

        Vec3[] directionArray =
                directions == null
                        ? new Vec3[0]
                        : directions.toArray(
                        Vec3[]::new
                );

        ShotFxPayload payload =
                new ShotFxPayload(
                        shooter.getId(),
                        start,
                        fxTypeOrdinal,
                        fxWidth,
                        travelDist,
                        directionArray
                );

        shotFxSender.send(
                shooter,
                payload
        );
    }

    public static void sendShotFx(
            Entity shooter,
            Vec3 start,
            int fxTypeOrdinal,
            float fxWidth,
            float travelDist,
            Vec3 direction
    ) {
        sendShotFx(
                shooter,
                start,
                fxTypeOrdinal,
                fxWidth,
                travelDist,
                direction == null
                        ? List.of()
                        : List.of(direction)
        );
    }

    /*
     * クライアント → サーバー
     */

    public static void bindSetAiModeSender(
            Consumer<SetAiModePayload> sender
    ) {
        setAiModeSender =
                Objects.requireNonNull(
                        sender,
                        "Blue Student AI mode sender"
                );
    }

    public static void sendSetAiMode(
            SetAiModePayload payload
    ) {
        if (payload == null
                || setAiModeSender == null) {
            return;
        }

        setAiModeSender.accept(
                payload
        );
    }

    public static void bindCallStudentSender(
            Consumer<CallStudentPayload> sender
    ) {
        callStudentSender =
                Objects.requireNonNull(
                        sender,
                        "Blue Student call student sender"
                );
    }

    public static void sendCallStudent(
            CallStudentPayload payload
    ) {
        if (payload == null
                || callStudentSender == null) {
            return;
        }

        callStudentSender.accept(
                payload
        );
    }

    public static void bindCallBackStudentSender(
            Consumer<CallBackStudentPayload> sender
    ) {
        callBackStudentSender =
                Objects.requireNonNull(
                        sender,
                        "Blue Student callback student sender"
                );
    }

    public static void sendCallBackStudent(
            CallBackStudentPayload payload
    ) {
        if (payload == null
                || callBackStudentSender == null) {
            return;
        }

        callBackStudentSender.accept(
                payload
        );
    }

    public static void bindCraftChamberCraftSender(
            Consumer<CraftChamberCraftPayload> sender
    ) {
        craftChamberCraftSender =
                Objects.requireNonNull(
                        sender,
                        "Blue Student craft chamber sender"
                );
    }

    public static void sendCraftChamberCraft(
            CraftChamberCraftPayload payload
    ) {
        if (payload == null
                || craftChamberCraftSender == null) {
            return;
        }

        craftChamberCraftSender.accept(
                payload
        );
    }
}