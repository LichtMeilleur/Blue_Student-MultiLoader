package com.licht_meilleur.blue_student.ai_archive.debug;

import com.licht_meilleur.blue_student.ai.vision.spatial.StudentBlockFlags;
import com.licht_meilleur.blue_student.ai.vision.spatial.StudentSpatialChunk;
import com.licht_meilleur.blue_student.ai.vision.spatial.StudentSpatialChunkPos;
import com.licht_meilleur.blue_student.ai.vision.spatial.StudentSpatialChunkMap;
import com.licht_meilleur.blue_student.ai_archive.vision.StudentVisionSensor;
import com.licht_meilleur.blue_student.ai.vision.StudentVisionSnapshot;
import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;

import net.minecraft.core.BlockPos;

import javax.imageio.ImageIO;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

import java.io.BufferedWriter;
import java.io.IOException;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

public final class StudentMemoryDebugExporter {

    private static final int TILE_SIZE = 64;

    private static final int CELL_SIZE = 8;

    private static final Color UNKNOWN =
            new Color(32, 37, 43);

    private static final Color AIR =
            new Color(142, 184, 232);

    private static final Color SOLID =
            new Color(138, 104, 83);

    private static final Color CLIMBABLE =
            new Color(232, 192, 84);

    private static final Color DANGEROUS =
            new Color(216, 75, 64);

    private static final Color FLUID =
            new Color(45, 100, 200);

    private static final Color COLLIDABLE =
            new Color(70, 190, 170);

    private static final Color OTHER =
            new Color(150, 150, 150);

    private static final Color STUDENT =
            new Color(255, 230, 80);

    private StudentMemoryDebugExporter() {
    }

    /*
     * ========================================
     * 記憶全体を出力。
     * ========================================
     */

    public static Path export(

            AbstractStudentEntity student,

            StudentVisionSensor sensor

    ) throws IOException {

        StudentSpatialChunkMap chunkMap =
                sensor.getMemory()
                        .getChunkMap();

        long now =
                student.level().getGameTime();

        Path root =
                Path.of("memory_debug");

        Files.createDirectories(root);

        Path directory =
                Files.createTempDirectory(

                        root,

                        student.getStudentId().asString()

                                + "_"
                                + now
                                + "_"
                );

        Map<TilePos, MemoryTile> tiles =
                new HashMap<>();

        StudentVisionSnapshot latest =
                sensor.getLatestSnapshot();

        Map<BlockPos, Short> lastObserved =

                latest == null

                        ? Map.of()

                        : latest.observedBlocks();

        /*
         * 全記憶セルをCSVに出力しながら、
         * 地図用の情報も集計する。
         */
        try (BufferedWriter writer =
                     Files.newBufferedWriter(

                             directory.resolve(
                                     "memory_blocks.csv"
                             ),

                             StandardCharsets.UTF_8
                     )) {

            writer.write(

                    "x,y,z,flags,age_ticks,"
                            + "in_last_scan,chunk_x,"
                            + "chunk_y,chunk_z\n"
            );

            for (StudentSpatialChunk chunk

                    : chunkMap.getChunksView().values()) {

                StudentSpatialChunkPos chunkPos =
                        chunk.position();

                for (int index = 0;

                     index < StudentSpatialChunkPos.CELL_COUNT;

                     index++) {

                    if (!chunk.isKnown(index)) {

                        continue;
                    }

                    BlockPos pos =
                            chunkPos.worldPosition(index);

                    short flags =
                            chunk.getFlags(index);

                    long age =
                            chunk.getAgeTicks(
                                    index,
                                    now
                            );

                    boolean inLastScan =
                            lastObserved.containsKey(pos);

                    writer.write(

                            pos.getX() + ","

                                    + pos.getY() + ","

                                    + pos.getZ() + ","

                                    + Short.toUnsignedInt(flags) + ","

                                    + age + ","

                                    + (inLastScan ? 1 : 0) + ","

                                    + chunkPos.x() + ","

                                    + chunkPos.y() + ","

                                    + chunkPos.z()
                    );

                    writer.newLine();

                    /*
                     * XZ座標による地図分割。
                     */
                    TilePos tilePos =
                            TilePos.from(pos);

                    MemoryTile tile =
                            tiles.computeIfAbsent(

                                    tilePos,

                                    ignored ->
                                            new MemoryTile()
                            );

                    int localX =
                            Math.floorMod(
                                    pos.getX(),
                                    TILE_SIZE
                            );

                    int localZ =
                            Math.floorMod(
                                    pos.getZ(),
                                    TILE_SIZE
                            );

                    tile.accept(

                            localX,

                            localZ,

                            pos.getY(),

                            flags,

                            age,

                            inLastScan
                    );
                }
            }
        }

        /*
         * 記憶チャンクの一覧。
         */
        exportChunkList(

                chunkMap,

                now,

                directory.resolve(
                        "memory_chunks.csv"
                )
        );

        /*
         * 地図の出力。
         */
        Path mapDirectory =
                directory.resolve("maps");

        Files.createDirectories(mapDirectory);

        BlockPos studentPos =
                student.blockPosition();

        for (var entry : tiles.entrySet()) {

            TilePos tilePos = entry.getKey();

            MemoryTile tile = entry.getValue();

            String suffix =

                    "_x" + tilePos.x()

                            + "_z" + tilePos.z()

                            + ".png";

            writePng(

                    createImage(

                            tile,

                            tilePos,

                            studentPos,

                            false
                    ),

                    mapDirectory.resolve(

                            "terrain" + suffix
                    )
            );

            writePng(

                    createImage(

                            tile,

                            tilePos,

                            studentPos,

                            true
                    ),

                    mapDirectory.resolve(

                            "age" + suffix
                    )
            );
        }

        /*
         * 最後の視覚認識画像も一緒に出力する。
         *
         * 過去の記憶と最後の視界を比較できる。
         */
        if (latest != null) {

            Path latestDirectory =
                    directory.resolve(
                            "latest_vision"
                    );

            Files.createDirectories(
                    latestDirectory
            );

            StudentSpatialDebugExporter.export(

                    latest,

                    latestDirectory
            );
        }

        exportInfo(

                student,

                sensor,

                tiles.size(),

                directory.resolve(
                        "memory_info.txt"
                )
        );

        /*
         * 地形分析結果を同じフォルダへ保存する。
         */
        StudentTerrainDebugExporter.export(

                sensor,

                directory,

                student.blockPosition().below()
        );

        return directory.toAbsolutePath();

    }

    /*
     * ========================================
     * 記憶チャンク一覧。
     * ========================================
     */

    private static void exportChunkList(

            StudentSpatialChunkMap chunkMap,

            long now,

            Path output

    ) throws IOException {

        try (BufferedWriter writer =
                     Files.newBufferedWriter(

                             output,

                             StandardCharsets.UTF_8
                     )) {

            writer.write(

                    "chunk_x,chunk_y,chunk_z,"
                            + "min_x,min_y,min_z,"
                            + "known_blocks,"
                            + "last_observed_tick,"
                            + "age_ticks\n"
            );

            for (StudentSpatialChunk chunk

                    : chunkMap.getChunksView().values()) {

                StudentSpatialChunkPos pos =
                        chunk.position();

                writer.write(

                        pos.x() + ","

                                + pos.y() + ","

                                + pos.z() + ","

                                + pos.minX() + ","

                                + pos.minY() + ","

                                + pos.minZ() + ","

                                + chunk.knownCount() + ","

                                + chunk.lastObservedTime() + ","

                                + Math.max(

                                0L,

                                now - chunk.lastObservedTime()
                        )
                );

                writer.newLine();
            }
        }
    }

    /*
     * ========================================
     * 地図の画像生成。
     * ========================================
     */

    private static BufferedImage createImage(

            MemoryTile tile,

            TilePos tilePos,

            BlockPos studentPos,

            boolean ageMap

    ) {

        int imageSize =
                TILE_SIZE * CELL_SIZE;

        BufferedImage image =
                new BufferedImage(

                        imageSize,

                        imageSize,

                        BufferedImage.TYPE_INT_RGB
                );

        Graphics2D graphics =
                image.createGraphics();

        try {

            graphics.setColor(UNKNOWN);

            graphics.fillRect(

                    0,

                    0,

                    imageSize,

                    imageSize
            );

            for (int z = 0;
                 z < TILE_SIZE;
                 z++) {

                for (int x = 0;
                     x < TILE_SIZE;
                     x++) {

                    int index =
                            z * TILE_SIZE + x;

                    short flags =
                            tile.flags[index];

                    if (!StudentBlockFlags.isKnown(flags)) {

                        continue;
                    }

                    Color color =

                            ageMap

                                    ? getAgeColor(
                                    tile.ages[index]
                            )

                                    : getBlockColor(flags);

                    int px = x * CELL_SIZE;

                    int py = z * CELL_SIZE;

                    graphics.setColor(color);

                    graphics.fillRect(

                            px,

                            py,

                            CELL_SIZE,

                            CELL_SIZE
                    );

                    /*
                     * 最後の認識時に見えていたセル。
                     */
                    if (!ageMap
                            && tile.inLastScan[index]) {

                        graphics.setColor(

                                new Color(
                                        255,
                                        255,
                                        255,
                                        140
                                )
                        );

                        graphics.drawRect(

                                px,

                                py,

                                CELL_SIZE - 1,

                                CELL_SIZE - 1
                        );
                    }
                }
            }

            /*
             * 8マスごとに記憶チャンクの境界を表示。
             */
            graphics.setColor(

                    new Color(
                            255,
                            255,
                            255,
                            45
                    )
            );

            for (int i = 8;
                 i < TILE_SIZE;
                 i += 8) {

                int p = i * CELL_SIZE;

                graphics.drawLine(

                        p,
                        0,
                        p,
                        imageSize
                );

                graphics.drawLine(

                        0,
                        p,
                        imageSize,
                        p
                );
            }

            /*
             * 現在の生徒の位置。
             */
            if (TilePos.from(studentPos)
                    .equals(tilePos)) {

                int px =

                        Math.floorMod(

                                studentPos.getX(),

                                TILE_SIZE

                        ) * CELL_SIZE

                                + CELL_SIZE / 2;

                int py =

                        Math.floorMod(

                                studentPos.getZ(),

                                TILE_SIZE

                        ) * CELL_SIZE

                                + CELL_SIZE / 2;

                graphics.setColor(Color.BLACK);

                graphics.fillOval(

                        px - 6,

                        py - 6,

                        12,

                        12
                );

                graphics.setColor(STUDENT);

                graphics.fillOval(

                        px - 4,

                        py - 4,

                        8,

                        8
                );
            }

        } finally {

            graphics.dispose();
        }

        return image;
    }

    private static Color getBlockColor(short flags) {

        if (!StudentBlockFlags.isKnown(flags)) {

            return UNKNOWN;
        }

        if (StudentBlockFlags.isDangerous(flags)) {

            return DANGEROUS;
        }

        if (StudentBlockFlags.has(

                flags,

                StudentBlockFlags.CLIMBABLE

        )) {

            return CLIMBABLE;
        }

        if (StudentBlockFlags.has(

                flags,

                StudentBlockFlags.FLUID

        )) {

            return FLUID;
        }

        if (StudentBlockFlags.isOccluder(flags)) {

            return SOLID;
        }

        if (StudentBlockFlags.has(

                flags,

                StudentBlockFlags.COLLIDABLE

        )) {

            return COLLIDABLE;
        }

        if (StudentBlockFlags.isAir(flags)) {

            return AIR;
        }

        return OTHER;
    }

    /*
     * 記憶の鮮度。
     */
    private static Color getAgeColor(long age) {

        if (age <= 20L) {

            return new Color(65, 190, 115);
        }

        if (age <= 100L) {

            return new Color(120, 200, 80);
        }

        if (age <= 400L) {

            return new Color(230, 195, 65);
        }

        if (age <= 1200L) {

            return new Color(220, 125, 65);
        }

        return new Color(130, 95, 155);
    }

    /*
     * ========================================
     * 地図の情報。
     * ========================================
     */

    private static void exportInfo(

            AbstractStudentEntity student,

            StudentVisionSensor sensor,

            int tileCount,

            Path output

    ) throws IOException {

        String text =

                "========== STUDENT MEMORY ==========\n"

                        + sensor.createStatusMessage(student)

                        + "\n\nStudent Position: "

                        + student.position()

                        + "\nTile Count: "

                        + tileCount

                        + "\nTile Size: 64 x 64 blocks"

                        + "\nPixels Per Block: 8"

                        + "\nImage Axes: +X right, +Z down"

                        + "\nTile Origin: tile coordinate * 64"

                        + "\n"

                        + "\nWHITE BORDER = Cell in last scan"

                        + "\nYELLOW DOT = Current student position"

                        + "\n"

                        + "\nAGE LEGEND"

                        + "\nGREEN = 0-20 ticks"

                        + "\nLIGHT GREEN = 21-100 ticks"

                        + "\nYELLOW = 101-400 ticks"

                        + "\nORANGE = 401-1200 ticks"

                        + "\nPURPLE = Over 1200 ticks"

                        + "\nDARK GRAY = Unknown"

                        + "\n"

                        + "\nTop maps show the highest remembered"

                        + "\nnon-air block in each XZ column."

                        + "\nThey are not validated walking maps."

                        + "\nNo terrain queries were performed."

                        + "\n";

        Files.writeString(

                output,

                text,

                StandardCharsets.UTF_8
        );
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

    /*
     * ========================================
     * 地図区画座標。
     * ========================================
     */

    private record TilePos(
            int x,
            int z
    ) {

        public static TilePos from(BlockPos pos) {

            return new TilePos(

                    Math.floorDiv(

                            pos.getX(),

                            TILE_SIZE
                    ),

                    Math.floorDiv(

                            pos.getZ(),

                            TILE_SIZE
                    )
            );
        }
    }

    /*
     * ========================================
     * 地図1枚分の集計情報。
     * ========================================
     */

    private static final class MemoryTile {

        private final short[] flags =
                new short[TILE_SIZE * TILE_SIZE];

        private final int[] heights =
                new int[TILE_SIZE * TILE_SIZE];

        private final long[] ages =
                new long[TILE_SIZE * TILE_SIZE];

        private final boolean[] inLastScan =
                new boolean[TILE_SIZE * TILE_SIZE];

        private MemoryTile() {

            Arrays.fill(

                    heights,

                    Integer.MIN_VALUE
            );
        }

        private void accept(

                int x,

                int z,

                int y,

                short newFlags,

                long age,

                boolean latest

        ) {

            int index =
                    z * TILE_SIZE + x;

            short current =
                    flags[index];

            boolean replace;

            if (!StudentBlockFlags.isKnown(current)) {

                replace = true;

            } else if (
                    StudentBlockFlags.isAir(current)

                            && !StudentBlockFlags.isAir(
                            newFlags
                    )
            ) {

                replace = true;

            } else if (
                    !StudentBlockFlags.isAir(current)

                            && StudentBlockFlags.isAir(
                            newFlags
                    )
            ) {

                replace = false;

            } else {

                replace = y > heights[index];
            }

            if (!replace) {

                return;
            }

            flags[index] = newFlags;

            heights[index] = y;

            ages[index] = age;

            inLastScan[index] = latest;
        }
    }
}