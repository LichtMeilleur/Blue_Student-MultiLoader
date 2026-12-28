package com.licht_meilleur.blue_student.command;

import com.licht_meilleur.blue_student.BlueStudentMod;

import com.licht_meilleur.blue_student.ai_archive.debug.StudentVisionDebugExporter;

import com.licht_meilleur.blue_student.ai.vision.StudentVisionProfile;
import com.licht_meilleur.blue_student.ai.vision.StudentVisionLayerScanner;
import com.licht_meilleur.blue_student.ai.vision.StudentVisionSnapshot;

import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;

import net.minecraft.network.chat.Component;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;

import java.util.Comparator;
import java.util.Locale;

public final class StudentVisionDebugCommand {

    private StudentVisionDebugCommand() {
    }

    public static LiteralArgumentBuilder<CommandSourceStack> createCommand() {

        return Commands.literal("vision")

                /*
                 * 通常解像度。
                 */
                .executes(context -> execute(
                        context.getSource(),
                        null,
                        StudentVisionProfile.normal()
                ))

                /*
                 * 低解像度。
                 */
                .then(
                        Commands.literal("low")

                                .executes(context -> execute(
                                        context.getSource(),
                                        null,
                                        StudentVisionProfile.lowResolution()
                                ))
                )

                /*
                 * 高解像度。
                 */
                .then(
                        Commands.literal("detail")

                                .executes(context -> execute(
                                        context.getSource(),
                                        null,
                                        StudentVisionProfile.detailed()
                                ))
                )

                /*
                 * 特定の生徒を指定。
                 */
                .then(
                        Commands.literal("target")

                                .then(
                                        Commands.argument(
                                                        "student",
                                                        EntityArgument.entity()
                                                )

                                                .executes(context -> execute(
                                                        context.getSource(),

                                                        EntityArgument.getEntity(
                                                                context,
                                                                "student"
                                                        ),

                                                        StudentVisionProfile.normal()
                                                ))

                                                .then(
                                                        Commands.literal("low")

                                                                .executes(context -> execute(
                                                                        context.getSource(),

                                                                        EntityArgument.getEntity(
                                                                                context,
                                                                                "student"
                                                                        ),

                                                                        StudentVisionProfile.lowResolution()
                                                                ))
                                                )

                                                .then(
                                                        Commands.literal("detail")

                                                                .executes(context -> execute(
                                                                        context.getSource(),

                                                                        EntityArgument.getEntity(
                                                                                context,
                                                                                "student"
                                                                        ),

                                                                        StudentVisionProfile.detailed()
                                                                ))
                                                )
                                )
                );
    }

    private static int execute(

            CommandSourceStack source,

            @Nullable Entity selected,

            StudentVisionProfile profile

    ) {

        AbstractStudentEntity student;

        if (selected != null) {

            if (!(selected instanceof
                    AbstractStudentEntity entity)) {

                source.sendFailure(

                        Component.literal(
                                "Target is not a student."
                        )
                );

                return 0;
            }

            student = entity;

        } else {

            student = findNearestStudent(source);
        }

        if (student == null

                || !student.isAlive()

                || student.isRemoved()) {

            source.sendFailure(

                    Component.literal(
                            "No living student found."
                    )
            );

            return 0;
        }

        try {

            /*
             * 視覚認識。
             */
            StudentVisionLayerScanner scanner =
                    new StudentVisionLayerScanner();

            StudentVisionSnapshot snapshot =
                    scanner.scan(

                            student,

                            profile
                    );

            /*
             * 画像・テキスト出力。
             */
            Path output =
                    StudentVisionDebugExporter.export(

                            snapshot,

                            student.getStudentId()
                                    .asString()
                    );

            String message =
                    String.format(

                            Locale.ROOT,

                            "[VISION] Student=%s "
                                    + "Resolution=%dx%d "
                                    + "Layers=%d "
                                    + "Rays=%d "
                                    + "Checks=%d "
                                    + "Observed=%d "
                                    + "ScanTime=%.3f ms",

                            student.getStudentId()
                                    .asString(),

                            profile.horizontalResolution(),

                            profile.verticalResolution(),

                            profile.depth(),

                            snapshot.rayCount(),

                            snapshot.voxelChecks(),

                            snapshot.observedBlockCount(),

                            snapshot.elapsedMillis()
                    );

            BlueStudentMod.LOGGER.info(message);

            BlueStudentMod.LOGGER.info(

                    "[VISION] Output={}",

                    output
            );

            source.sendSuccess(

                    () -> Component.literal(message),

                    false
            );

            source.sendSuccess(

                    () -> Component.literal(

                            "Saved vision data: "
                                    + output
                    ),

                    false
            );

            return 1;

        } catch (Exception exception) {

            BlueStudentMod.LOGGER.error(

                    "[VISION] Export failed",

                    exception
            );

            source.sendFailure(

                    Component.literal(
                            "Vision export failed. See log."
                    )
            );

            return 0;
        }
    }

    @Nullable
    private static AbstractStudentEntity findNearestStudent(

            CommandSourceStack source

    ) {

        Vec3 position =
                source.getPosition();

        double radius = 32.0D;

        AABB searchArea =
                new AABB(

                        position.x - radius,

                        position.y - radius,

                        position.z - radius,

                        position.x + radius,

                        position.y + radius,

                        position.z + radius
                );

        return source.getLevel()

                .getEntitiesOfClass(

                        AbstractStudentEntity.class,

                        searchArea,

                        entity ->

                                entity.isAlive()

                                        && !entity.isRemoved()

                                        && entity.position()
                                        .distanceToSqr(position)

                                        <= radius * radius
                )

                .stream()

                .min(

                        Comparator.comparingDouble(

                                entity -> entity.position()
                                        .distanceToSqr(position)
                        )
                )

                .orElse(null);
    }
}