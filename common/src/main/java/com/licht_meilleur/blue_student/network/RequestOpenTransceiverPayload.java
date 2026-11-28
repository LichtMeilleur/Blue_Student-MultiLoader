package com.licht_meilleur.blue_student.network;

import com.licht_meilleur.blue_student.BlueStudentMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.codec.StreamCodec;

public record RequestOpenTransceiverPayload()
        implements CustomPacketPayload {

    public static final Type<RequestOpenTransceiverPayload> TYPE =
            new Type<>(
                    BlueStudentMod.id("request_open_transceiver")
            );

    public static final StreamCodec<
            RegistryFriendlyByteBuf,
            RequestOpenTransceiverPayload
            > STREAM_CODEC =
            StreamCodec.unit(
                    new RequestOpenTransceiverPayload()
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}