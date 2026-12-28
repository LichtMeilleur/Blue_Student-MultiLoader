package com.licht_meilleur.blue_student.command;

import com.licht_meilleur.blue_student.ai_archive.debug.StudentMemoryDebugExporter;
import com.licht_meilleur.blue_student.ai.vision.StudentVisionProfile;
import com.licht_meilleur.blue_student.ai_archive.vision.StudentVisionSensor;
import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.nio.file.Path;
import java.util.Comparator;

public final class StudentMemoryDebugCommand {

    private StudentMemoryDebugCommand() {
    }

    public static LiteralArgumentBuilder<CommandSourceStack>
    createCommand() {

        return Commands.literal("memory")

                /*
                 * 記憶状態を表示。
                 */
                .executes(context -> execute(

                        context.getSource(),

                        "status"
                ))

                /*
                 * 自動認識開始。
                 */
                .then(

                        Commands.literal("start")

                                .executes(context -> execute(

                                        context.getSource(),

                                        "normal"
                                ))

                                .then(

                                        Commands.literal("low")

                                                .executes(context -> execute(

                                                        context.getSource(),

                                                        "low"
                                                ))
                                )

                                .then(

                                        Commands.literal("normal")

                                                .executes(context -> execute(

                                                        context.getSource(),

                                                        "normal"
                                                ))
                                )

                                .then(

                                        Commands.literal("detail")

                                                .executes(context -> execute(

                                                        context.getSource(),

                                                        "detail"
                                                ))
                                )
                )

                /*
                 * 自動認識停止。
                 */
                .then(

                        Commands.literal("stop")

                                .executes(context -> execute(

                                        context.getSource(),

                                        "stop"
                                ))
                )

                /*
                 * 記憶の初期化。
                 */
                .then(

                        Commands.literal("clear")

                                .executes(context -> execute(

                                        context.getSource(),

                                        "clear"
                                ))
                )

                /*
                 * 画像・CSV出力。
                 */
                .then(

                        Commands.literal("export")

                                .executes(context -> execute(

                                        context.getSource(),

                                        "export"
                                ))
                )

                .then(

                Commands.literal("terrain")

                        .executes(context -> execute(

                                context.getSource(),

                                "terrain"
                        ))
        );
    }

    private static int execute(

            CommandSourceStack source,

            String action

    ) {

        AbstractStudentEntity student =
                findNearestShiroko(source);

        if (student == null) {

            source.sendFailure(

                    Component.literal(
                            "No Shiroko found within 32 blocks."
                    )
            );

            return 0;
        }

        StudentVisionSensor sensor =
                StudentVisionSensor.of(student);

        switch (action) {

            case "status" -> {

                send(

                        source,

                        sensor.createStatusMessage(
                                student
                        )
                );
            }

            case "low" -> {

                sensor.setProfile(

                        StudentVisionProfile.lowResolution()
                );

                sensor.start(student);

                send(

                        source,

                        "Vision started: LOW (16x16)"
                );
            }

            case "normal" -> {

                sensor.setProfile(

                        StudentVisionProfile.normal()
                );

                sensor.start(student);

                send(

                        source,

                        "Vision started: NORMAL (32x24)"
                );
            }

            case "detail" -> {

                sensor.setProfile(

                        StudentVisionProfile.detailed()
                );

                sensor.start(student);

                send(

                        source,

                        "Vision started: DETAIL (64x48)"
                );
            }

            case "stop" -> {

                sensor.stop(student);

                send(

                        source,

                        "Automatic vision stopped."
                );
            }

            case "clear" -> {

                sensor.clearMemory();

                send(

                        source,

                        "Spatial memory cleared."
                );
            }

            case "export" -> {

                if (sensor.getMemory()

                        .getChunkMap()

                        .knownBlockCount() == 0) {

                    source.sendFailure(

                            Component.literal(
                                    "Spatial memory is empty."
                            )
                    );

                    return 0;
                }

                /*
                 * 現在の次元と記憶の次元を確認する。
                 */
                String currentDimension =
                        student.level()
                                .dimension()
                                .identifier()
                                .toString();

                if (!currentDimension.equals(

                        sensor.getMemory()
                                .getDimensionId()

                )) {

                    source.sendFailure(

                            Component.literal(
                                    "Memory belongs to another dimension."
                            )
                    );

                    return 0;
                }

                try {

                    Path output =
                            StudentMemoryDebugExporter.export(

                                    student,

                                    sensor
                            );

                    send(

                            source,

                            "Saved spatial memory: "
                                    + output
                    );

                } catch (Exception exception) {

                    exception.printStackTrace();

                    source.sendFailure(

                            Component.literal(

                                    "Memory export failed: "

                                            + exception.getMessage()
                            )
                    );

                    return 0;
                }
            }

            case "terrain" -> {

                send(

                        source,

                        sensor.getTerrainIndex()
                                .createStatusMessage(

                                        student.getStudentId()
                                                .asString()
                                )
                );
            }

            default -> {

                return 0;
            }
        }

        return 1;
    }

    private static void send(

            CommandSourceStack source,

            String message

    ) {

        System.out.println(message);

        source.sendSuccess(

                () -> Component.literal(message),

                false
        );
    }

    /*
     * テスト対象のシロコを探す。
     */
    private static AbstractStudentEntity findNearestShiroko(

            CommandSourceStack source

    ) {

        Vec3 pos =
                source.getPosition();

        double radius = 32.0D;

        AABB area = new AABB(

                pos.x - radius,

                pos.y - radius,

                pos.z - radius,

                pos.x + radius,

                pos.y + radius,

                pos.z + radius
        );

        return source.getLevel()

                .getEntitiesOfClass(

                        AbstractStudentEntity.class,

                        area,

                        student ->

                                student.isAlive()

                                        && !student.isRemoved()

                                        && "shiroko".equals(

                                        student.getStudentId()
                                                .asString()
                                )

                                        && student.position()
                                        .distanceToSqr(pos)

                                        <= radius * radius
                )

                .stream()

                .min(

                        Comparator.comparingDouble(

                                student -> student.position()

                                        .distanceToSqr(pos)
                        )
                )

                .orElse(null);
    }
}