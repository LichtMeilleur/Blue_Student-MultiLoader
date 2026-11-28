package com.licht_meilleur.blue_student.network;

import com.licht_meilleur.blue_student.BlueStudentMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record OpenTransceiverPayload(
        long ownedMask,
        long selectedMask,
        int handId,
        int durationTicks
) implements CustomPacketPayload {

    public static final Type<OpenTransceiverPayload> TYPE =
            new Type<>(BlueStudentMod.id("open_transceiver"));

    public static final StreamCodec<
            RegistryFriendlyByteBuf,
            OpenTransceiverPayload
            > STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.LONG,
            OpenTransceiverPayload::ownedMask,
            ByteBufCodecs.LONG,
            OpenTransceiverPayload::selectedMask,
            ByteBufCodecs.INT,
            OpenTransceiverPayload::handId,
            ByteBufCodecs.INT,
            OpenTransceiverPayload::durationTicks,
            OpenTransceiverPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
