package com.licht_meilleur.blue_student.network;

import com.licht_meilleur.blue_student.BlueStudentMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record CallBackStudentPayload(
        String studentId,
        BlockPos tabletPosition
) implements CustomPacketPayload {

    public static final Type<CallBackStudentPayload> TYPE =
            new Type<>(
                    BlueStudentMod.id("call_back_student")
            );

    public static final StreamCodec<
            RegistryFriendlyByteBuf,
            CallBackStudentPayload
            > STREAM_CODEC =
            StreamCodec.of(
                    CallBackStudentPayload::write,
                    CallBackStudentPayload::read
            );

    private static void write(
            RegistryFriendlyByteBuf buffer,
            CallBackStudentPayload payload
    ) {
        buffer.writeUtf(
                payload.studentId(),
                64
        );

        buffer.writeBlockPos(
                payload.tabletPosition()
        );
    }

    private static CallBackStudentPayload read(
            RegistryFriendlyByteBuf buffer
    ) {
        return new CallBackStudentPayload(
                buffer.readUtf(64),
                buffer.readBlockPos()
        );
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}