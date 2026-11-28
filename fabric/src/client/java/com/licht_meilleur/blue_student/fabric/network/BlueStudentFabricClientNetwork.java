package com.licht_meilleur.blue_student.fabric.network;

import com.licht_meilleur.blue_student.client.network.ClientPackets;
import com.licht_meilleur.blue_student.network.BlueStudentNetwork;
import com.licht_meilleur.blue_student.network.OpenTransceiverPayload;
import com.licht_meilleur.blue_student.network.ShotFxPayload;
import com.licht_meilleur.blue_student.network.TransceiverTargetSyncPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class BlueStudentFabricClientNetwork {

    private static boolean initialized;

    private BlueStudentFabricClientNetwork() {
    }

    public static void init() {
        if (initialized) {
            return;
        }

        initialized = true;

        ClientPlayNetworking.registerGlobalReceiver(
                ShotFxPayload.TYPE,
                (payload, context) ->
                        context.client().execute(
                                () ->
                                        ClientPackets.handleShotFx(
                                                payload.shooterEntityId(),
                                                payload.start(),
                                                payload.directionList(),
                                                payload.fxTypeOrdinal(),
                                                payload.fxWidth(),
                                                payload.travelDist()
                                        )
                        )
        );


        ClientPlayNetworking.registerGlobalReceiver(
                OpenTransceiverPayload.TYPE,
                (payload, context) ->
                        context.client().execute(
                                () ->
                                        ClientPackets
                                                .handleOpenTransceiver(
                                                        payload
                                                )
                        )
        );

        BlueStudentNetwork
                .bindSaveTransceiverSelectionSender(
                        ClientPlayNetworking::send
                );


        ClientPlayNetworking.registerGlobalReceiver(
                TransceiverTargetSyncPayload.TYPE,
                (payload, context) ->
                        context.client().execute(
                                () ->
                                        ClientPackets
                                                .handleTransceiverTargetSync(
                                                        payload
                                                )
                        )
        );

        BlueStudentNetwork.bindRequestOpenTransceiverSender(
                ClientPlayNetworking::send
        );

        BlueStudentNetwork.bindClearTransceiverTargetSender(
                ClientPlayNetworking::send
        );


    }
}