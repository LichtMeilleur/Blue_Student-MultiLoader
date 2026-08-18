package com.licht_meilleur.blue_student.neoforge.client.network;

import com.licht_meilleur.blue_student.client.network.ClientPackets;
import com.licht_meilleur.blue_student.network.BlueStudentNetwork;
import com.licht_meilleur.blue_student.network.ShotFxPayload;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

public final class BlueStudentNeoForgeClientNetwork {

    private BlueStudentNeoForgeClientNetwork() {
    }

    public static void registerClientPayloads(
            RegisterClientPayloadHandlersEvent event
    ) {
        /*
         * =====================================================
         * サーバー → クライアント
         * =====================================================
         */

        event.register(
                ShotFxPayload.TYPE,
                (payload, context) ->
                        ClientPackets.handleShotFx(
                                payload.shooterEntityId(),
                                payload.start(),
                                payload.directionList(),
                                payload.fxTypeOrdinal(),
                                payload.fxWidth(),
                                payload.travelDist()
                        )
        );

        /*
         * =====================================================
         * クライアント → サーバー
         * =====================================================
         */

        BlueStudentNetwork.bindSetAiModeSender(
                payload ->
                        ClientPacketDistributor
                                .sendToServer(
                                        payload
                                )
        );

        BlueStudentNetwork.bindCallStudentSender(
                payload ->
                        ClientPacketDistributor
                                .sendToServer(
                                        payload
                                )
        );

        BlueStudentNetwork.bindCallBackStudentSender(
                payload ->
                        ClientPacketDistributor
                                .sendToServer(
                                        payload
                                )
        );

        BlueStudentNetwork.bindCraftChamberCraftSender(
                payload ->
                        ClientPacketDistributor
                                .sendToServer(
                                        payload
                                )
        );
    }
}