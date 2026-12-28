package com.licht_meilleur.blue_student.ai_archive.debug;

import com.licht_meilleur.blue_student.ai.vision.spatial.StudentBlockFlags;

import com.licht_meilleur.blue_student.ai.vision.StudentVisionLayer;
import com.licht_meilleur.blue_student.ai.vision.StudentVisionSnapshot;

import net.minecraft.core.BlockPos;

import javax.imageio.ImageIO;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

import java.io.IOException;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import java.util.Locale;
import java.util.Map;

public final class StudentVisionDebugExporter {

    private static final int CELL_SIZE = 8;

    private static final Color COLOR_UNKNOWN =
            new Color(32, 37, 43);

    private static final Color COLOR_OCCLUDED =
            new Color(65, 65, 70);

    private static final Color COLOR_AIR =
            new Color(142, 184, 232);

    private static final Color COLOR_SOLID =
            new Color(138, 104, 83);

    private static final Color COLOR_CLIMBABLE =
            new Color(232, 192, 84);

    private static final Color COLOR_DANGEROUS =
            new Color(216, 75, 64);

    private static final Color COLOR_FLUID =
            new Color(45, 100, 200);

    private static final Color COLOR_TRANSPARENT =
            new Color(70, 190, 170);

    private static final Color COLOR_OTHER =
            new Color(150, 150, 150);

    private StudentVisionDebugExporter() {
    }

    /*
     * ========================================
     * 全認識データを出力する。
     * ========================================
     */
    public static Path export(

            StudentVisionSnapshot snapshot,

            String studentName

    ) throws IOException {

        Path root =
                Path.of("vision_debug");

        Files.createDirectories(root);

        /*
         * 前回の結果を上書きしない。
         */
        String safeName =
                studentName.replaceAll(

                        "[^a-zA-Z0-9_-]",

                        "_"
                );

        Path directory =
                Files.createTempDirectory(

                        root,

                        safeName + "_"
                                + snapshot.gameTime()
                                + "_"
                );

        /*
         * 各レイヤーを画像化する。
         */
        for (StudentVisionLayer layer :
                snapshot.layers()) {

            BufferedImage image =
                    createLayerImage(layer);

            String fileName =
                    String.format(

                            Locale.ROOT,

                            "layer_%02d.png",

                            layer.depth()
                    );

            writePng(

                    image,

                    directory.resolve(fileName)
            );
        }

        /*
         * 全レイヤー比較画像。
         */
        writePng(

                createOverviewImage(snapshot),

                directory.resolve("overview.png")
        );

        /*
         * テキストログ。
         */
        Files.writeString(

                directory.resolve("vision.txt"),

                createText(snapshot),

                StandardCharsets.UTF_8
        );

        /*
         * 実際に認識した座標。
         */
        exportObservedBlocks(

                snapshot,

                directory.resolve(
                        "observed_blocks.csv"
                )
        );

        /*
         * ワールド座標に基づく空間認識画像。
         */
        StudentSpatialDebugExporter.export(

                snapshot,

                directory
        );

        return directory.toAbsolutePath();
    }

    /*
     * 1レイヤー分の画像。
     */
    private static BufferedImage createLayerImage(

            StudentVisionLayer layer

    ) {

        int width =
                layer.width() * CELL_SIZE;

        int height =
                layer.height() * CELL_SIZE;

        BufferedImage image =
                new BufferedImage(

                        width,

                        height,

                        BufferedImage.TYPE_INT_RGB
                );

        Graphics2D graphics =
                image.createGraphics();

        try {

            for (int y = 0;
                 y < layer.height();
                 y++) {

                for (int x = 0;
                     x < layer.width();
                     x++) {

                    graphics.setColor(

                            getCellColor(

                                    layer,

                                    x,

                                    y
                            )
                    );

                    graphics.fillRect(

                            x * CELL_SIZE,

                            y * CELL_SIZE,

                            CELL_SIZE,

                            CELL_SIZE
                    );
                }
            }

        } finally {

            graphics.dispose();
        }

        return image;
    }

    /*
     * 全レイヤーを4列に並べた画像。
     */
    private static BufferedImage createOverviewImage(

            StudentVisionSnapshot snapshot

    ) {

        int columns = 4;

        int rows =
                (snapshot.layers().size()
                        + columns - 1)
                        / columns;

        int imageWidth =
                snapshot.profile()
                        .horizontalResolution()
                        * CELL_SIZE;

        int imageHeight =
                snapshot.profile()
                        .verticalResolution()
                        * CELL_SIZE;

        int padding = 12;

        int headerHeight = 30;

        int tileWidth =
                imageWidth + padding * 2;

        int tileHeight =

                imageHeight

                        + padding * 2

                        + headerHeight;

        BufferedImage overview =
                new BufferedImage(

                        tileWidth * columns,

                        tileHeight * rows,

                        BufferedImage.TYPE_INT_RGB
                );

        Graphics2D graphics =
                overview.createGraphics();

        try {

            graphics.setColor(
                    new Color(20, 24, 30)
            );

            graphics.fillRect(

                    0,

                    0,

                    overview.getWidth(),

                    overview.getHeight()
            );

            graphics.setFont(

                    new Font(

                            Font.MONOSPACED,

                            Font.PLAIN,

                            12
                    )
            );

            for (int i = 0;
                 i < snapshot.layers().size();
                 i++) {

                StudentVisionLayer layer =
                        snapshot.layers().get(i);

                int column = i % columns;

                int row = i / columns;

                int x =

                        column * tileWidth
                                + padding;

                int y =

                        row * tileHeight
                                + padding;

                graphics.setColor(Color.WHITE);

                graphics.drawString(

                        String.format(

                                Locale.ROOT,

                                "Layer %02d | Active: %d",

                                layer.depth(),

                                layer.outgoingCount()
                        ),

                        x,

                        y + 14
                );

                graphics.drawImage(

                        createLayerImage(layer),

                        x,

                        y + headerHeight,

                        null
                );
            }

        } finally {

            graphics.dispose();
        }

        return overview;
    }

    /*
     * ブロック属性を表示色に変換する。
     */
    private static Color getCellColor(

            StudentVisionLayer layer,

            int x,

            int y

    ) {

        if (layer.isOccluded(x, y)) {

            return COLOR_OCCLUDED;
        }

        short flags =
                layer.getCell(x, y);

        if (!StudentBlockFlags.isKnown(flags)) {

            return COLOR_UNKNOWN;
        }

        if (StudentBlockFlags.has(

                flags,

                StudentBlockFlags.DANGEROUS

        )) {

            return COLOR_DANGEROUS;
        }

        if (StudentBlockFlags.has(

                flags,

                StudentBlockFlags.CLIMBABLE

        )) {

            return COLOR_CLIMBABLE;
        }

        if (StudentBlockFlags.has(

                flags,

                StudentBlockFlags.FLUID

        )) {

            return COLOR_FLUID;
        }

        if (StudentBlockFlags.isOccluder(flags)) {

            return COLOR_SOLID;
        }

        if (StudentBlockFlags.has(

                flags,

                StudentBlockFlags.COLLIDABLE

        )) {

            return COLOR_TRANSPARENT;
        }

        if (StudentBlockFlags.isAir(flags)) {

            return COLOR_AIR;
        }

        return COLOR_OTHER;
    }

    /*
     * テキスト形式の認識結果。
     */
    private static String createText(

            StudentVisionSnapshot snapshot

    ) {

        StringBuilder text =
                new StringBuilder();

        text.append(
                "========== STUDENT VISION ==========\n"
        );

        text.append("Eye Position: ")
                .append(snapshot.eyePosition())
                .append('\n');

        text.append("Forward: ")
                .append(snapshot.forward())
                .append('\n');

        text.append("Game Time: ")
                .append(snapshot.gameTime())
                .append('\n');

        text.append("Resolution: ")
                .append(
                        snapshot.profile()
                                .horizontalResolution()
                )
                .append(" x ")
                .append(
                        snapshot.profile()
                                .verticalResolution()
                )
                .append('\n');

        text.append("Depth: ")
                .append(snapshot.profile().depth())
                .append('\n');

        text.append("Horizontal FOV: ")
                .append(
                        snapshot.profile().horizontalFov()
                )
                .append('\n');

        text.append("Vertical FOV: ")
                .append(
                        snapshot.profile().verticalFov()
                )
                .append('\n');

        text.append("Ray Count: ")
                .append(snapshot.rayCount())
                .append('\n');

        text.append("Voxel Checks: ")
                .append(snapshot.voxelChecks())
                .append('\n');

        text.append("Observed Blocks: ")
                .append(snapshot.observedBlockCount())
                .append('\n');

        text.append("Scan Time: ")
                .append(

                        String.format(

                                Locale.ROOT,

                                "%.3f ms",

                                snapshot.elapsedMillis()
                        )
                )
                .append('\n');

        text.append("\nLEGEND\n");

        text.append(". = AIR\n");
        text.append("# = SOLID OCCLUDER\n");
        text.append("X = OCCLUDED\n");
        text.append("? = UNKNOWN\n");
        text.append("L = CLIMBABLE\n");
        text.append("D = DANGEROUS\n");
        text.append("W = FLUID\n");
        text.append("G = NON-OCCLUDING COLLISION\n");
        text.append("+ = OTHER BLOCK\n");

        for (StudentVisionLayer layer :
                snapshot.layers()) {

            text.append("\n========== LAYER ")
                    .append(layer.depth())
                    .append(" ==========\n");

            text.append("Known Pixels: ")
                    .append(layer.knownCount())
                    .append('\n');

            text.append("Outgoing Directions: ")
                    .append(layer.outgoingCount())
                    .append('\n');

            /*
             * 文字によるブロック属性表示。
             */
            text.append("\nBLOCK MAP\n");

            for (int y = 0;
                 y < layer.height();
                 y++) {

                for (int x = 0;
                     x < layer.width();
                     x++) {

                    text.append(

                            getCellSymbol(

                                    layer,

                                    x,

                                    y
                            )
                    );
                }

                text.append('\n');
            }

            /*
             * 2進数による認識伝播マスク。
             */
            text.append("\nOUTGOING MASK\n");

            for (int y = 0;
                 y < layer.height();
                 y++) {

                for (int x = 0;
                     x < layer.width();
                     x++) {

                    text.append(

                            layer.canSeeFurther(x, y)

                                    ? '1'

                                    : '0'
                    );
                }

                text.append('\n');
            }
        }

        return text.toString();
    }

    private static char getCellSymbol(

            StudentVisionLayer layer,

            int x,

            int y

    ) {

        if (layer.isOccluded(x, y)) {

            return 'X';
        }

        short flags =
                layer.getCell(x, y);

        if (!StudentBlockFlags.isKnown(flags)) {

            return '?';
        }

        if (StudentBlockFlags.has(

                flags,

                StudentBlockFlags.DANGEROUS

        )) {

            return 'D';
        }

        if (StudentBlockFlags.has(

                flags,

                StudentBlockFlags.CLIMBABLE

        )) {

            return 'L';
        }

        if (StudentBlockFlags.has(

                flags,

                StudentBlockFlags.FLUID

        )) {

            return 'W';
        }

        if (StudentBlockFlags.isOccluder(flags)) {

            return '#';
        }

        if (StudentBlockFlags.has(

                flags,

                StudentBlockFlags.COLLIDABLE

        )) {

            return 'G';
        }

        if (StudentBlockFlags.isAir(flags)) {

            return '.';
        }

        return '+';
    }

    /*
     * 実際に認識したブロックをCSV形式にする。
     */
    private static void exportObservedBlocks(

            StudentVisionSnapshot snapshot,

            Path output

    ) throws IOException {

        StringBuilder csv =
                new StringBuilder();

        csv.append(

                "x,y,z,flags,binary,air,collision,"
                        + "support,occluder,climbable,"
                        + "fluid,dangerous\n"
        );

        for (Map.Entry<BlockPos, Short> entry :
                snapshot.observedBlocks().entrySet()) {

            BlockPos pos =
                    entry.getKey();

            short flags =
                    entry.getValue();

            csv.append(pos.getX()).append(',');

            csv.append(pos.getY()).append(',');

            csv.append(pos.getZ()).append(',');

            csv.append(
                    Short.toUnsignedInt(flags)
            ).append(',');

            String binary =

                    String.format(

                            "%16s",

                            Integer.toBinaryString(

                                    Short.toUnsignedInt(flags)
                            )
                    ).replace(' ', '0');

            csv.append(binary).append(',');

            csv.append(bit(flags, StudentBlockFlags.AIR))
                    .append(',');

            csv.append(bit(flags, StudentBlockFlags.COLLIDABLE))
                    .append(',');

            csv.append(bit(flags, StudentBlockFlags.SUPPORT))
                    .append(',');

            csv.append(bit(flags, StudentBlockFlags.OCCLUDER))
                    .append(',');

            csv.append(bit(flags, StudentBlockFlags.CLIMBABLE))
                    .append(',');

            csv.append(bit(flags, StudentBlockFlags.FLUID))
                    .append(',');

            csv.append(bit(flags, StudentBlockFlags.DANGEROUS))
                    .append('\n');
        }

        Files.writeString(

                output,

                csv.toString(),

                StandardCharsets.UTF_8
        );
    }

    private static int bit(

            short flags,

            int property

    ) {

        return StudentBlockFlags.has(

                flags,

                property

        ) ? 1 : 0;
    }

    private static void writePng(

            BufferedImage image,

            Path output

    ) throws IOException {

        if (!ImageIO.write(

                image,

                "png",

                output.toFile()

        )) {

            throw new IOException(
                    "PNG writer unavailable"
            );
        }
    }
}