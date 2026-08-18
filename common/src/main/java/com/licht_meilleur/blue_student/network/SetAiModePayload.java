package com.licht_meilleur.blue_student.network;

import com.licht_meilleur.blue_student.BlueStudentMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record SetAiModePayload(
        int entityId,
        int modeId
) implements CustomPacketPayload {

    public static final Type<SetAiModePayload> TYPE =
            new Type<>(
                    BlueStudentMod.id("set_ai_mode")
            );

    public static final StreamCodec<
            RegistryFriendlyByteBuf,
            SetAiModePayload
            > STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.INT,
                    SetAiModePayload::entityId,
                    ByteBufCodecs.INT,
                    SetAiModePayload::modeId,
                    SetAiModePayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}