package com.licht_meilleur.blue_student.network;

import com.licht_meilleur.blue_student.BlueStudentMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record SaveTransceiverSelectionPayload(
        long selectedMask,
        int handId,
        int durationTicks
) implements CustomPacketPayload {

    public static final Type<
            SaveTransceiverSelectionPayload
            > TYPE =
            new Type<>(
                    BlueStudentMod.id(
                            "save_transceiver_selection"
                    )
            );

    public static final StreamCodec<
            RegistryFriendlyByteBuf,
            SaveTransceiverSelectionPayload
            > STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.LONG,
                    SaveTransceiverSelectionPayload::selectedMask,

                    ByteBufCodecs.INT,
                    SaveTransceiverSelectionPayload::handId,

                    ByteBufCodecs.INT,
                    SaveTransceiverSelectionPayload::durationTicks,

                    SaveTransceiverSelectionPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}