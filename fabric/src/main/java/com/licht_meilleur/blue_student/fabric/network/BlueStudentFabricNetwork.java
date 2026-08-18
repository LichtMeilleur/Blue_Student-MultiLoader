package com.licht_meilleur.blue_student.fabric.network;

import com.licht_meilleur.blue_student.network.BlueStudentNetwork;
import com.licht_meilleur.blue_student.network.BlueStudentServerNetworkHandler;
import com.licht_meilleur.blue_student.network.CallBackStudentPayload;
import com.licht_meilleur.blue_student.network.CallStudentPayload;
import com.licht_meilleur.blue_student.network.CraftChamberCraftPayload;
import com.licht_meilleur.blue_student.network.SetAiModePayload;
import com.licht_meilleur.blue_student.network.ShotFxPayload;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.util.HashSet;
import java.util.Set;

public final class BlueStudentFabricNetwork {

    private static boolean initialized;

    private BlueStudentFabricNetwork() {
    }

    public static void init() {
        if (initialized) {
            return;
        }

        initialized = true;

        /*
         * サーバー → クライアント
         */
        PayloadTypeRegistry.clientboundPlay()
                .register(
                        ShotFxPayload.TYPE,
                        ShotFxPayload.STREAM_CODEC
                );

        /*
         * クライアント → サーバー
         */
        PayloadTypeRegistry.serverboundPlay()
                .register(
                        SetAiModePayload.TYPE,
                        SetAiModePayload.STREAM_CODEC
                );

        PayloadTypeRegistry.serverboundPlay()
                .register(
                        CallStudentPayload.TYPE,
                        CallStudentPayload.STREAM_CODEC
                );

        PayloadTypeRegistry.serverboundPlay()
                .register(
                        CallBackStudentPayload.TYPE,
                        CallBackStudentPayload.STREAM_CODEC
                );

        PayloadTypeRegistry.serverboundPlay()
                .register(
                        CraftChamberCraftPayload.TYPE,
                        CraftChamberCraftPayload.STREAM_CODEC
                );

        /*
         * common側からFabricのS2C送信処理を
         * 使用できるようにする。
         */
        BlueStudentNetwork.bindShotFxSender(
                (
                        Entity shooter,
                        ShotFxPayload payload
                ) -> {
                    Set<ServerPlayer> recipients =
                            new HashSet<>(
                                    PlayerLookup.tracking(
                                            shooter
                                    )
                            );

                    /*
                     * 発射者がプレイヤーの場合は
                     * 発射者自身にも送信する。
                     */
                    if (shooter
                            instanceof ServerPlayer serverPlayer) {
                        recipients.add(
                                serverPlayer
                        );
                    }

                    for (ServerPlayer recipient
                            : recipients) {
                        ServerPlayNetworking.send(
                                recipient,
                                payload
                        );
                    }
                }
        );

        registerReceivers();
    }

    private static void registerReceivers() {

        /*
         * AIモード変更。
         */
        ServerPlayNetworking.registerGlobalReceiver(
                SetAiModePayload.TYPE,
                (payload, context) ->
                        context.server().execute(
                                () ->
                                        BlueStudentServerNetworkHandler
                                                .handleSetAiMode(
                                                        context.player(),
                                                        payload
                                                )
                        )
        );

        /*
         * 生徒召喚。
         */
        ServerPlayNetworking.registerGlobalReceiver(
                CallStudentPayload.TYPE,
                (payload, context) ->
                        context.server().execute(
                                () ->
                                        BlueStudentServerNetworkHandler
                                                .handleCallStudent(
                                                        context.player(),
                                                        payload
                                                )
                        )
        );

        /*
         * 生徒呼び戻し。
         */
        ServerPlayNetworking.registerGlobalReceiver(
                CallBackStudentPayload.TYPE,
                (payload, context) ->
                        context.server().execute(
                                () ->
                                        BlueStudentServerNetworkHandler
                                                .handleCallBackStudent(
                                                        context.player(),
                                                        payload
                                                )
                        )
        );

        /*
         * クラフトチャンバー。
         */
        ServerPlayNetworking.registerGlobalReceiver(
                CraftChamberCraftPayload.TYPE,
                (payload, context) ->
                        context.server().execute(
                                () ->
                                        BlueStudentServerNetworkHandler
                                                .handleCraftChamber(
                                                        context.player(),
                                                        payload
                                                )
                        )
        );
    }
}