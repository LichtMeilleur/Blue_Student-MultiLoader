package com.licht_meilleur.blue_student.command;

import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;
import com.licht_meilleur.blue_student.state.StudentWorldState;
import com.licht_meilleur.blue_student.student.StudentId;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class BlueStudentDebugCommands {

    private BlueStudentDebugCommands() {
    }

    public static void register(
            CommandDispatcher<CommandSourceStack> dispatcher
    ) {

        dispatcher.register(

                Commands.literal("blue_student_debug")

                        .requires(
                                source -> source.permissions()
                                        .hasPermission(
                                                Permissions.COMMANDS_GAMEMASTER
                                        )
                        )

                        .then(
                                Commands.literal("list")
                                        .executes(context ->
                                                listStudents(
                                                        context.getSource()
                                                )
                                        )
                        )

                        .then(
                                Commands.literal("cores")
                                        .executes(context ->
                                                listCores(
                                                        context.getSource()
                                                )
                                        )
                        )

                        .then(
                                StudentVisionDebugCommand.createCommand()
                        )

                        .then(
                                StudentMemoryDebugCommand.createCommand()
                        )

                        .then(
                                Commands.literal("reset_core")

                                        .then(
                                                Commands.argument(
                                                                "student",
                                                                StringArgumentType.word()
                                                        )

                                                        .suggests(
                                                                (context, builder) -> {

                                                                    for (StudentId id
                                                                            : StudentId.values()) {

                                                                        builder.suggest(
                                                                                id.asString()
                                                                        );
                                                                    }

                                                                    return builder.buildFuture();
                                                                }
                                                        )

                                                        .then(
                                                                Commands.literal("confirm")

                                                                        .executes(
                                                                                context -> resetCore(

                                                                                        context.getSource(),

                                                                                        StringArgumentType.getString(
                                                                                                context,
                                                                                                "student"
                                                                                        )
                                                                                )
                                                                        )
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

    private static int listCores(
            CommandSourceStack source
    ) {

        StudentWorldState state =
                StudentWorldState.get(
                        source.getServer()
                );

        var cores =
                state.getAllCoresView();

        String playerMessage =
                "[CORE-CHECK] CurrentPlayer="
                        + source.getEntity();

        if (source.getEntity() != null) {

            playerMessage +=
                    " UUID=" + source.getEntity().getUUID();
        }

        System.out.println(playerMessage);

        for (var entry : cores.entrySet()) {

            StudentWorldState.StudentData data =
                    entry.getValue();

            String message =

                    "[CORE-CHECK]"

                            + " Key=" + entry.getKey()

                            + " Student=" + data.studentId

                            + " Owner=" + data.owner

                            + " EntityUUID=" + data.uuid

                            + " Presence=" + data.presence

                            + " Generation=" + data.generation

                            + " Dimension=" + data.dimension

                            + " Position=" + data.pos

                            + " Health=" + data.health

                            + " Bed=" + data.bed

                            + " HasSnapshot="
                            + (data.coreNbt != null);

            System.out.println(message);

            source.sendSuccess(
                    () -> Component.literal(message),
                    false
            );
        }

        source.sendSuccess(
                () -> Component.literal(
                        "Total cores: " + cores.size()
                ),
                false
        );

        return cores.size();
    }

    private static int resetCore(
            CommandSourceStack source,
            String studentName
    ) {

        StudentId studentId = null;

        for (StudentId id : StudentId.values()) {

            if (id.asString().equalsIgnoreCase(studentName)

                    || id.name().equalsIgnoreCase(studentName)) {

                studentId = id;

                break;
            }
        }

        if (studentId == null) {

            source.sendFailure(
                    Component.literal(
                            "Unknown student: " + studentName
                    )
            );

            return 0;
        }

        MinecraftServer server =
                source.getServer();

        StudentWorldState state =
                StudentWorldState.get(server);

        List<AbstractStudentEntity> targets =
                new ArrayList<>();

        /*
         * 全次元から対象生徒を探す。
         *
         * 所有者は問わない。
         */
        for (ServerLevel level : server.getAllLevels()) {

            for (Entity entity : level.getAllEntities()) {

                if (!(entity instanceof
                        AbstractStudentEntity student)) {

                    continue;
                }

                if (student.getStudentId() != studentId

                        || student.isRemoved()) {

                    continue;
                }

                targets.add(student);
            }
        }

        /*
         * 通常死亡・ベッド復活を発生させずに除去。
         */
        for (AbstractStudentEntity student : targets) {

            student.setPackedForDimTransfer(true);

            student.stopRiding();

            student.ejectPassengers();

            student.getNavigation().stop();

            student.discard();
        }

        /*
         * 指定した生徒のコアをすべて初期化する。
         */
        int removedCores =
                state.resetStudentCores(studentId);

        String message =

                "[CORE-RESET] Student="
                        + studentId.asString()

                        + " RemovedEntities="
                        + targets.size()

                        + " RemovedCores="
                        + removedCores;

        System.out.println(message);

        source.sendSuccess(
                () -> Component.literal(message),
                true
        );

        return 1;
    }
}