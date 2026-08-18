package com.licht_meilleur.blue_student.client.network;

import com.licht_meilleur.blue_student.network.CraftChamberCraftPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;

public final class CraftChamberNetworking {

    private CraftChamberNetworking() {
    }

    public static void sendCraftRequest(
            BlockPos pos,
            int pageIndex
    ) {
        var connection =
                Minecraft.getInstance().getConnection();

        if (connection == null) {
            return;
        }

        connection.send(
                new ServerboundCustomPayloadPacket(
                        new CraftChamberCraftPayload(
                                pos,
                                pageIndex
                        )
                )
        );
    }
}