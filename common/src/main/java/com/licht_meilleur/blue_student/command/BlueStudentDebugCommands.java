package com.licht_meilleur.blue_student.command;

import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;
import com.licht_meilleur.blue_student.state.StudentWorldState;
import com.licht_meilleur.blue_student.student.StudentId;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.entity.Entity;

import java.util.LinkedHashMap;
import java.util.Map;

public final class BlueStudentDebugCommands {

    private BlueStudentDebugCommands() {
    }

    public static void register(
            CommandDispatcher<CommandSourceStack> dispatcher
    ) {
        dispatcher.register(
                Commands.literal(
                                "blue_student_debug"
                        )
                        .requires(
                                source ->
                                        source.permissions()
                                                .hasPermission(
                                                        Permissions.COMMANDS_GAMEMASTER
                                                )
                        )
                        .then(
                                Commands.literal(
                                                "list"
                                        )
                                        .executes(
                                                context ->
                                                        listStudents(
                                                                context.getSource()
                                                        )
                                        )
                        )
        );
    }

    private static int listStudents(
            CommandSourceStack source
    ) {
        MinecraftServer server =
                source.getServer();

        Map<String, Integer> dimensionCounts =
                new LinkedHashMap<>();

        /*
         * この順番で必ず表示する。
         */
        dimensionCounts.put(
                "minecraft:overworld",
                0
        );

        dimensionCounts.put(
                "minecraft:the_nether",
                0
        );

        dimensionCounts.put(
                "minecraft:the_end",
                0
        );

        int total = 0;

        for (ServerLevel level
                : server.getAllLevels()) {

            String dimensionId =
                    level.dimension()
                            .identifier()
                            .toString();

            int count = 0;

            for (Entity entity
                    : level.getAllEntities()) {

                if (!(entity
                        instanceof AbstractStudentEntity student)) {
                    continue;
                }

                if (student.isRemoved()) {
                    continue;
                }

                count++;
                total++;

                source.sendSuccess(
                        () -> Component.literal(
                                "[ENTITY] dimension="
                                        + dimensionId
                                        + " student="
                                        + student.getStudentId()
                                        + " uuid="
                                        + student.getUUID()
                                        + " owner="
                                        + student.getOwnerUuid()
                                        + " ai="
                                        + student.getAiMode()
                                        + " pos="
                                        + student.blockPosition()
                        ),
                        false
                );
            }

            dimensionCounts.put(
                    dimensionId,
                    count
            );
        }

        source.sendSuccess(
                () -> Component.literal(
                        "===== Blue Student dimension check ====="
                ),
                false
        );

        for (Map.Entry<String, Integer> entry
                : dimensionCounts.entrySet()) {

            String name =
                    switch (entry.getKey()) {
                        case "minecraft:overworld" ->
                                "オーバーワールド";

                        case "minecraft:the_nether" ->
                                "ネザー";

                        case "minecraft:the_end" ->
                                "エンド";

                        default ->
                                entry.getKey();
                    };

            int count =
                    entry.getValue();

            source.sendSuccess(
                    () -> Component.literal(
                            name + " : " + count
                    ),
                    false
            );
        }

        int finalTotal = total;

        source.sendSuccess(
                () -> Component.literal(
                        "全次元合計 : "
                                + finalTotal
                ),
                false
        );

        return total;
    }
}