package com.licht_meilleur.blue_student.neoforge.network;

import com.licht_meilleur.blue_student.network.BlueStudentClientPacketBridge;
import com.licht_meilleur.blue_student.network.BlueStudentNetwork;
import com.licht_meilleur.blue_student.network.BlueStudentServerNetworkHandler;
import com.licht_meilleur.blue_student.network.CallBackStudentPayload;
import com.licht_meilleur.blue_student.network.CallStudentPayload;
import com.licht_meilleur.blue_student.network.CraftChamberCraftPayload;
import com.licht_meilleur.blue_student.network.SetAiModePayload;
import com.licht_meilleur.blue_student.network.ShotFxPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class NeoForgeModPackets {

    private static final double FX_RANGE_SQUARED =
            192.0D * 192.0D;

    private NeoForgeModPackets() {
    }

    public static void register(
            RegisterPayloadHandlersEvent event
    ) {
        PayloadRegistrar registrar =
                event.registrar(
                        "1"
                );

        /*
         * サーバー → クライアント
         */
        registrar.playToClient(
                ShotFxPayload.TYPE,
                ShotFxPayload.STREAM_CODEC,
                (payload, context) ->
                        BlueStudentClientPacketBridge
                                .handleShotFx(
                                        payload
                                )
        );

        /*
         * クライアント → サーバー
         */
        registrar.playToServer(
                SetAiModePayload.TYPE,
                SetAiModePayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player()
                            instanceof ServerPlayer player) {
                        BlueStudentServerNetworkHandler
                                .handleSetAiMode(
                                        player,
                                        payload
                                );
                    }
                }
        );

        registrar.playToServer(
                CallStudentPayload.TYPE,
                CallStudentPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player()
                            instanceof ServerPlayer player) {
                        BlueStudentServerNetworkHandler
                                .handleCallStudent(
                                        player,
                                        payload
                                );
                    }
                }
        );

        registrar.playToServer(
                CallBackStudentPayload.TYPE,
                CallBackStudentPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player()
                            instanceof ServerPlayer player) {
                        BlueStudentServerNetworkHandler
                                .handleCallBackStudent(
                                        player,
                                        payload
                                );
                    }
                }
        );

        registrar.playToServer(
                CraftChamberCraftPayload.TYPE,
                CraftChamberCraftPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player()
                            instanceof ServerPlayer player) {
                        BlueStudentServerNetworkHandler
                                .handleCraftChamber(
                                        player,
                                        payload
                                );
                    }
                }
        );

        /*
         * commonからNeoForgeのS2C送信を使用する。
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
                                shooter
                        ) > FX_RANGE_SQUARED) {
                            continue;
                        }

                        PacketDistributor.sendToPlayer(
                                player,
                                payload
                        );
                    }
                }
        );
    }
}