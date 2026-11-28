package com.licht_meilleur.blue_student.client.transceiver;

import com.licht_meilleur.blue_student.network.TransceiverTargetSyncPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

public final class TransceiverClientState {

    private static boolean active = false;

    private static String dimension = "";

    private static BlockPos position = BlockPos.ZERO;

    private TransceiverClientState() {
    }

    public static void apply(
            TransceiverTargetSyncPayload payload
    ) {
        if (!payload.active()) {

            clear();

            return;
        }

        active = true;

        dimension = payload.dimension();

        position = payload.position().immutable();
    }

    public static void clear() {

        active = false;

        dimension = "";

        position = BlockPos.ZERO;
    }

    public static boolean hasTarget() {

        return getTargetPosition() != null;
    }

    @Nullable
    public static BlockPos getTargetPosition() {

        if (!active) {
            return null;
        }

        Minecraft mc =
                Minecraft.getInstance();

        if (mc.level == null
                || mc.player == null) {
            return null;
        }

        String currentDimension =
                mc.level.dimension()
                        .identifier()
                        .toString();

        if (!dimension.equals(currentDimension)) {
            return null;
        }

        return position;
    }
}