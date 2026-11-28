package com.licht_meilleur.blue_student.network;

import com.licht_meilleur.blue_student.BlueStudentMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record ClearTransceiverTargetPayload()
        implements CustomPacketPayload {

    public static final Type<ClearTransceiverTargetPayload> TYPE =
            new Type<>(
                    BlueStudentMod.id("clear_transceiver_target")
            );

    public static final StreamCodec<
            RegistryFriendlyByteBuf,
            ClearTransceiverTargetPayload
            > STREAM_CODEC =
            StreamCodec.unit(
                    new ClearTransceiverTargetPayload()
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}