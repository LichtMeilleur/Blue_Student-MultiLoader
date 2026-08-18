package com.licht_meilleur.blue_student.network;

import com.licht_meilleur.blue_student.BlueStudentMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record CraftChamberCraftPayload(
        BlockPos chamberPosition,
        int pageIndex
) implements CustomPacketPayload {

    public static final Type<CraftChamberCraftPayload> TYPE =
            new Type<>(
                    BlueStudentMod.id("craft_chamber_craft")
            );

    public static final StreamCodec<
            RegistryFriendlyByteBuf,
            CraftChamberCraftPayload
            > STREAM_CODEC =
            StreamCodec.of(
                    CraftChamberCraftPayload::write,
                    CraftChamberCraftPayload::read
            );

    private static void write(
            RegistryFriendlyByteBuf buffer,
            CraftChamberCraftPayload payload
    ) {
        buffer.writeBlockPos(
                payload.chamberPosition()
        );

        buffer.writeVarInt(
                payload.pageIndex()
        );
    }

    private static CraftChamberCraftPayload read(
            RegistryFriendlyByteBuf buffer
    ) {
        return new CraftChamberCraftPayload(
                buffer.readBlockPos(),
                buffer.readVarInt()
        );
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}