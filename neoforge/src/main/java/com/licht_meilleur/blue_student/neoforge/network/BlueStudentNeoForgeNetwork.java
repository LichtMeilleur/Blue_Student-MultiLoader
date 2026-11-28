package com.licht_meilleur.blue_student.neoforge.network;

import com.licht_meilleur.blue_student.network.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class BlueStudentNeoForgeNetwork {

    private static final double
            SHOT_FX_RANGE_SQUARED =
            192.0D * 192.0D;

    private BlueStudentNeoForgeNetwork() {
    }

    public static void registerPayloads(
            RegisterPayloadHandlersEvent event
    ) {
        PayloadRegistrar registrar =
                event.registrar(
                        "1"
                );

        /*
         * =====================================================
         * サーバー → クライアント
         * =====================================================
         *
         * クライアント側の処理は
         * RegisterClientPayloadHandlersEventで登録する。
         */
        registrar.playToClient(
                ShotFxPayload.TYPE,
                ShotFxPayload.STREAM_CODEC
        );

        registrar.playToClient(
                OpenTransceiverPayload.TYPE,
                OpenTransceiverPayload.STREAM_CODEC
        );

        registrar.playToClient(
                TransceiverTargetSyncPayload.TYPE,
                TransceiverTargetSyncPayload.STREAM_CODEC
        );

        /*
         * =====================================================
         * クライアント → サーバー
         * =====================================================
         */

        registrar.playToServer(
                SetAiModePayload.TYPE,
                SetAiModePayload.STREAM_CODEC,
                (payload, context) -> {
                    if (!(context.player()
                            instanceof ServerPlayer player)) {
                        return;
                    }

                    BlueStudentServerNetworkHandler
                            .handleSetAiMode(
                                    player,
                                    payload
                            );
                }
        );

        registrar.playToServer(
                CallStudentPayload.TYPE,
                CallStudentPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (!(context.player()
                            instanceof ServerPlayer player)) {
                        return;
                    }

                    BlueStudentServerNetworkHandler
                            .handleCallStudent(
                                    player,
                                    payload
                            );
                }
        );

        registrar.playToServer(
                CallBackStudentPayload.TYPE,
                CallBackStudentPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (!(context.player()
                            instanceof ServerPlayer player)) {
                        return;
                    }

                    BlueStudentServerNetworkHandler
                            .handleCallBackStudent(
                                    player,
                                    payload
                            );
                }
        );

        registrar.playToServer(
                CraftChamberCraftPayload.TYPE,
                CraftChamberCraftPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (!(context.player()
                            instanceof ServerPlayer player)) {
                        return;
                    }

                    BlueStudentServerNetworkHandler
                            .handleCraftChamber(
                                    player,
                                    payload
                            );
                }
        );

        registrar.playToServer(
                SaveTransceiverSelectionPayload.TYPE,
                SaveTransceiverSelectionPayload.STREAM_CODEC,

                (payload, context) -> {

                    if (!(context.player()
                            instanceof ServerPlayer player)) {
                        return;
                    }

                    BlueStudentServerNetworkHandler
                            .handleSaveTransceiverSelection(
                                    player,
                                    payload
                            );
                }
        );

        registrar.playToServer(
                RequestOpenTransceiverPayload.TYPE,
                RequestOpenTransceiverPayload.STREAM_CODEC,

                (payload, context) -> {

                    if (!(context.player()
                            instanceof ServerPlayer player)) {
                        return;
                    }

                    BlueStudentServerNetworkHandler
                            .handleRequestOpenTransceiver(
                                    player,
                                    payload
                            );
                }
        );

        registrar.playToServer(
                ClearTransceiverTargetPayload.TYPE,
                ClearTransceiverTargetPayload.STREAM_CODEC,

                (payload, context) -> {

                    if (!(context.player()
                            instanceof ServerPlayer player)) {
                        return;
                    }

                    BlueStudentServerNetworkHandler
                            .handleClearTransceiverTarget(
                                    player,
                                    payload
                            );
                }
        );

        /*
         * =====================================================
         * commonからNeoForgeのS2C送信を利用するためのbind
         * =====================================================
         */

        BlueStudentNetwork.bindShotFxSender(
                (shooter, payload) -> {
                    if (!(shooter.level()
                            instanceof ServerLevel level)) {
                        return;
                    }

                    for (ServerPlayer player
                            : level.players()) {

                        if (player.distanceToSqr(
                                payload.start()
                        ) > SHOT_FX_RANGE_SQUARED) {
                            continue;
                        }

                        PacketDistributor.sendToPlayer(
                                player,
                                payload
                        );
                    }
                }
        );
        BlueStudentNetwork.bindOpenTransceiverSender(
                (player, payload) ->
                        PacketDistributor.sendToPlayer(
                                player,
                                payload
                        )
        );

        BlueStudentNetwork.bindTransceiverTargetSyncSender(
                (player, payload) ->
                        PacketDistributor.sendToPlayer(
                                player,
                                payload
                        )
        );

    }
}