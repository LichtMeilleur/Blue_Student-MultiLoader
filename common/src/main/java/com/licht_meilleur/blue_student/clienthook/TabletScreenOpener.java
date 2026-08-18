package com.licht_meilleur.blue_student.clienthook;

import net.minecraft.core.BlockPos;

import java.util.function.Consumer;

public final class TabletScreenOpener {

    private static Consumer<BlockPos> opener;

    private TabletScreenOpener() {
    }

    public static void bind(
            Consumer<BlockPos> newOpener
    ) {
        opener = newOpener;
    }

    public static void open(
            BlockPos pos
    ) {
        if (opener != null) {
            opener.accept(pos);
        }
    }
}