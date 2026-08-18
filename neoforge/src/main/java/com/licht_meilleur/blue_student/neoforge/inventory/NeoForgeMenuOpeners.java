package com.licht_meilleur.blue_student.neoforge.inventory;

import com.licht_meilleur.blue_student.inventory.CraftChamberMenuData;
import com.licht_meilleur.blue_student.inventory.CraftChamberMenuOpener;
import com.licht_meilleur.blue_student.inventory.StudentMenuData;
import com.licht_meilleur.blue_student.inventory.StudentMenuOpener;
import net.minecraft.world.SimpleMenuProvider;

public final class NeoForgeMenuOpeners {

    private NeoForgeMenuOpeners() {
    }

    public static void bind() {

        /*
         * 生徒インベントリ。
         */
        StudentMenuOpener.bind(
                (player, student) ->
                        player.openMenu(
                                new SimpleMenuProvider(
                                        (
                                                syncId,
                                                inventory,
                                                menuPlayer
                                        ) ->
                                                new StudentScreenHandler(
                                                        syncId,
                                                        inventory,
                                                        student
                                                ),
                                        student.getDisplayName()
                                ),
                                buffer ->
                                        StudentMenuData
                                                .STREAM_CODEC
                                                .encode(
                                                        buffer,
                                                        new StudentMenuData(
                                                                student.getId()
                                                        )
                                                )
                        )
        );

        /*
         * クラフトチャンバー。
         *
         * CraftChamberBlockEntityはMenuProviderを
         * 実装しているため、そのまま渡せる。
         */
        CraftChamberMenuOpener.bind(
                (player, chamber) ->
                        player.openMenu(
                                chamber,
                                buffer ->
                                        CraftChamberMenuData
                                                .STREAM_CODEC
                                                .encode(
                                                        buffer,
                                                        new CraftChamberMenuData(
                                                                chamber.getBlockPos()
                                                        )
                                                )
                        )
        );
    }
}