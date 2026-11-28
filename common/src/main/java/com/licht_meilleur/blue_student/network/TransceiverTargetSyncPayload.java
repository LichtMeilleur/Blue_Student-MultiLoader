package com.licht_meilleur.blue_student.network;

import com.licht_meilleur.blue_student.BlueStudentMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record TransceiverTargetSyncPayload(
        boolean active,
        String dimension,
        BlockPos position
) implements CustomPacketPayload {

    public static final Type<TransceiverTargetSyncPayload> TYPE =
            new Type<>(
                    BlueStudentMod.id("transceiver_target_sync")
            );

    public static final StreamCodec<
            RegistryFriendlyByteBuf,
            TransceiverTargetSyncPayload
            > STREAM_CODEC =
            StreamCodec.composite(

                    ByteBufCodecs.BOOL,
                    TransceiverTargetSyncPayload::active,

                    ByteBufCodecs.STRING_UTF8,
                    TransceiverTargetSyncPayload::dimension,

                    BlockPos.STREAM_CODEC,
                    TransceiverTargetSyncPayload::position,

                    TransceiverTargetSyncPayload::new
            );

    public static TransceiverTargetSyncPayload empty() {

        return new TransceiverTargetSyncPayload(
                false,
                "",
                BlockPos.ZERO
        );
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}