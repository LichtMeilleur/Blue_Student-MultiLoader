package com.licht_meilleur.blue_student.neoforge.network;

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
    }
}