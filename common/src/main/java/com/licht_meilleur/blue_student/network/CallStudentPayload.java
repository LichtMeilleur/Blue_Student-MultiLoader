package com.licht_meilleur.blue_student.network;

import com.licht_meilleur.blue_student.BlueStudentMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record CallStudentPayload(
        String studentId,
        BlockPos tabletPosition
) implements CustomPacketPayload {

    public static final Type<CallStudentPayload> TYPE =
            new Type<>(
                    BlueStudentMod.id("call_student")
            );

    public static final StreamCodec<
            RegistryFriendlyByteBuf,
            CallStudentPayload
            > STREAM_CODEC =
            StreamCodec.of(
                    CallStudentPayload::write,
                    CallStudentPayload::read
            );

    private static void write(
            RegistryFriendlyByteBuf buffer,
            CallStudentPayload payload
    ) {
        buffer.writeUtf(
                payload.studentId(),
                64
        );

        buffer.writeBlockPos(
                payload.tabletPosition()
        );
    }

    private static CallStudentPayload read(
            RegistryFriendlyByteBuf buffer
    ) {
        return new CallStudentPayload(
                buffer.readUtf(64),
                buffer.readBlockPos()
        );
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}