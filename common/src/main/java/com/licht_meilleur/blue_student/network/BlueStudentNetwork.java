package com.licht_meilleur.blue_student.network;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

public final class BlueStudentNetwork {


    private static Consumer<RequestOpenTransceiverPayload>
            requestOpenTransceiverSender;

    private static Consumer<ClearTransceiverTargetPayload>
            clearTransceiverTargetSender;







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


    @FunctionalInterface
    public interface OpenTransceiverSender {

        void send(
                ServerPlayer player,
                OpenTransceiverPayload payload
        );
    }


    @FunctionalInterface
    public interface TransceiverTargetSyncSender {

        void send(
                ServerPlayer player,
                TransceiverTargetSyncPayload payload
        );
    }

    private static TransceiverTargetSyncSender
            transceiverTargetSyncSender =
            (player, payload) -> {
            };

    private static OpenTransceiverSender
            openTransceiverSender =
            (player, payload) -> {
            };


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

    public static void bindOpenTransceiverSender(
            OpenTransceiverSender sender
    ) {
        openTransceiverSender =
                Objects.requireNonNull(
                        sender,
                        "Blue Student open transceiver sender"
                );
    }

    public static void sendOpenTransceiver(
            ServerPlayer player,
            OpenTransceiverPayload payload
    ) {
        if (player == null || payload == null) {
            return;
        }

        openTransceiverSender.send(
                player,
                payload
        );
    }

    /*
     * クライアント → サーバー
     */

    private static Consumer<
            SaveTransceiverSelectionPayload
            > saveTransceiverSelectionSender;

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

    public static void bindSaveTransceiverSelectionSender(
            Consumer<
                    SaveTransceiverSelectionPayload
                    > sender
    ) {
        saveTransceiverSelectionSender =
                Objects.requireNonNull(
                        sender,
                        "Blue Student transceiver selection sender"
                );
    }

    public static void sendSaveTransceiverSelection(
            SaveTransceiverSelectionPayload payload
    ) {
        if (payload == null
                || saveTransceiverSelectionSender == null) {
            return;
        }

        saveTransceiverSelectionSender.accept(
                payload
        );
    }


    public static void bindRequestOpenTransceiverSender(
            Consumer<RequestOpenTransceiverPayload> sender
    ) {
        requestOpenTransceiverSender =
                Objects.requireNonNull(sender);
    }

    public static void sendRequestOpenTransceiver() {

        if (requestOpenTransceiverSender == null) {
            return;
        }

        requestOpenTransceiverSender.accept(
                new RequestOpenTransceiverPayload()
        );
    }

    public static void bindClearTransceiverTargetSender(
            Consumer<ClearTransceiverTargetPayload> sender
    ) {
        clearTransceiverTargetSender =
                Objects.requireNonNull(sender);
    }

    public static void sendClearTransceiverTarget() {

        if (clearTransceiverTargetSender == null) {
            return;
        }

        clearTransceiverTargetSender.accept(
                new ClearTransceiverTargetPayload()
        );
    }

    public static void bindTransceiverTargetSyncSender(
            TransceiverTargetSyncSender sender
    ) {
        transceiverTargetSyncSender =
                Objects.requireNonNull(sender);
    }

    public static void sendTransceiverTargetSync(
            ServerPlayer player,
            TransceiverTargetSyncPayload payload
    ) {
        if (player == null || payload == null) {
            return;
        }

        transceiverTargetSyncSender.send(
                player,
                payload
        );
    }
}