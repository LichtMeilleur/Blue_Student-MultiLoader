package com.licht_meilleur.blue_student.ai_archive.debug;

import com.licht_meilleur.blue_student.ai_archive.movement.graph.StudentTerrainEdge;
import com.licht_meilleur.blue_student.ai_archive.movement.graph.StudentTerrainGraph;
import com.licht_meilleur.blue_student.ai_archive.movement.graph.StudentTerrainGraphBuilder;
import com.licht_meilleur.blue_student.ai_archive.movement.graph.StudentTerrainNode;
import com.licht_meilleur.blue_student.ai.vision.spatial.StudentBlockFlags;
import com.licht_meilleur.blue_student.ai.vision.spatial.StudentSpatialChunk;
import com.licht_meilleur.blue_student.ai.vision.spatial.StudentSpatialChunkMap;
import com.licht_meilleur.blue_student.ai.vision.spatial.StudentSpatialChunkPos;
import com.licht_meilleur.blue_student.ai_archive.vision.terrain.StudentFootingState;
import com.licht_meilleur.blue_student.ai_archive.vision.terrain.StudentTerrainIndex;
import com.licht_meilleur.blue_student.ai_archive.vision.terrain.StudentTerrainTransition;
import com.licht_meilleur.blue_student.ai_archive.vision.StudentVisionSensor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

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

public final class StudentTerrainDebugExporter {

    private static final int TILE_SIZE = 64;

    private static final int CELL_SIZE = 8;

    private static final Direction[] DIRECTIONS = {

            Direction.NORTH,

            Direction.SOUTH,

            Direction.WEST,

            Direction.EAST
    };

    private static final Color COLOR_UNKNOWN =
            new Color(32, 37, 43);

    private static final Color COLOR_CLEAR =
            new Color(65, 180, 115);

    private static final Color COLOR_UNCONFIRMED =
            new Color(215, 174, 65);

    private static final Color COLOR_BLOCKED =
            new Color(165, 80, 65);

    private static final Color COLOR_DANGEROUS =
            new Color(216, 75, 64);

    private static final Color COLOR_PENDING =
            new Color(110, 95, 160);

    private static final Color COLOR_CLIMBABLE =
            new Color(232, 192, 84);

    private StudentTerrainDebugExporter() {
    }

    /*
     * ========================================
     * 地形分析結果の出力。
     * ========================================
     */

    public static void export(

            StudentVisionSensor sensor,

            Path parentDirectory,

            BlockPos originFloor

    ) throws IOException {

        Path directory =
                parentDirectory.resolve(
                        "terrain_analysis"
                );

        Files.createDirectories(directory);

        StudentSpatialChunkMap memory =
                sensor.getMemory().getChunkMap();

        StudentTerrainIndex terrain =
                sensor.getTerrainIndex();

        Map<TilePos, TerrainTile> tiles =
                new HashMap<>();

        int climbableCount = 0;

        /*
         * 足場と接続候補をCSVへ出力する。
         */
        try (

                BufferedWriter writer =
                        Files.newBufferedWriter(

                                directory.resolve(
                                        "footings.csv"
                                ),

                                StandardCharsets.UTF_8
                        );

                BufferedWriter climbWriter =
                        Files.newBufferedWriter(

                                directory.resolve(
                                        "climbable_blocks.csv"
                                ),

                                StandardCharsets.UTF_8
                        )

        ) {

            writer.write(

                    "x,y,z,state,"
                            + "north,south,west,east\n"
            );

            climbWriter.write("x,y,z,flags\n");

            for (StudentSpatialChunk chunk

                    : memory.getChunksView().values()) {

                for (int index = 0;

                     index < StudentSpatialChunkPos.CELL_COUNT;

                     index++) {

                    if (!chunk.isKnown(index)) {

                        continue;
                    }

                    short flags =
                            chunk.getFlags(index);

                    boolean support =
                            StudentBlockFlags.has(

                                    flags,

                                    StudentBlockFlags.SUPPORT
                            );

                    boolean climbable =
                            StudentBlockFlags.has(

                                    flags,

                                    StudentBlockFlags.CLIMBABLE
                            );

                    if (!support && !climbable) {

                        continue;
                    }

                    BlockPos pos =
                            chunk.position()
                                    .worldPosition(index);

                    TilePos tilePos =
                            TilePos.from(pos);

                    TerrainTile tile =
                            tiles.computeIfAbsent(

                                    tilePos,

                                    ignored ->
                                            new TerrainTile()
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

                    /*
                     * 登攀可能ブロック。
                     */
                    if (climbable) {

                        climbableCount++;

                        climbWriter.write(

                                pos.getX() + ","

                                        + pos.getY() + ","

                                        + pos.getZ() + ","

                                        + Short.toUnsignedInt(flags)

                                        + "\n"
                        );

                        tile.markClimbable(

                                localX,

                                localZ
                        );
                    }

                    if (!support) {

                        continue;
                    }

                    StudentFootingState state =
                            terrain.getFooting(pos);

                    writer.write(

                            pos.getX() + ","

                                    + pos.getY() + ","

                                    + pos.getZ() + ","

                                    + state.name()
                    );

                    /*
                     * 四方向の接続候補。
                     */
                    for (Direction direction : DIRECTIONS) {

                        writer.write(",");

                        if (state != StudentFootingState.CLEAR) {

                            writer.write("UNKNOWN");

                            continue;
                        }

                        StudentTerrainTransition transition =
                                terrain.inspectTransition(

                                        memory,

                                        pos,

                                        direction
                                );

                        writer.write(

                                transition.type().name()
                        );
                    }

                    writer.newLine();

                    tile.accept(

                            localX,

                            localZ,

                            pos.getY(),

                            state
                    );
                }
            }
        }

        /*
         * 地形分析マップの出力。
         */
        for (var entry : tiles.entrySet()) {

            TilePos pos = entry.getKey();

            Path output =
                    directory.resolve(

                            "footing_x"

                                    + pos.x()

                                    + "_z"

                                    + pos.z()

                                    + ".png"
                    );

            writeImage(

                    entry.getValue(),

                    output
            );
        }

        /*
         * 分析状態。
         */
        String info =

                "========== TERRAIN ANALYSIS ==========\n"

                        + terrain.createStatusMessage("export")

                        + "\nClimbable Blocks: "

                        + climbableCount

                        + "\nTiles: "

                        + tiles.size()

                        + "\n\n"

                        + "GREEN = Clear footing candidate\n"

                        + "YELLOW = Unconfirmed footing\n"

                        + "BROWN RED = Blocked footing\n"

                        + "RED = Dangerous footing\n"

                        + "PURPLE = Pending analysis\n"

                        + "DARK GRAY = No displayed footing\n"

                        + "GOLD MARKER = Climbable block in column\n"

                        + "\n"

                        + "Coordinates refer to floor blocks.\n"

                        + "Image axes: +X right, +Z down\n"

                        + "Tile size: 64 x 64 blocks\n"

                        + "Tile origin: tile coordinate * 64\n"

                        + "Maps show highest remembered support.\n"

                        + "\n"

                        + "Results are provisional.\n"

                        + "Unknown terrain is not assumed to be air.\n"

                        + "No live terrain queries were performed.\n";

        Files.writeString(

                directory.resolve(
                        "terrain_info.txt"
                ),

                info,

                StandardCharsets.UTF_8
        );

        exportGraph(

                sensor,

                originFloor,

                directory
        );
    }

    /*
     * ========================================
     * PNG出力。
     * ========================================
     */

    private static void writeImage(

            TerrainTile tile,

            Path output

    ) throws IOException {

        int size =
                TILE_SIZE * CELL_SIZE;

        BufferedImage image =
                new BufferedImage(

                        size,

                        size,

                        BufferedImage.TYPE_INT_RGB
                );

        Graphics2D graphics =
                image.createGraphics();

        try {

            graphics.setColor(COLOR_UNKNOWN);

            graphics.fillRect(

                    0,

                    0,

                    size,

                    size
            );

            for (int z = 0;
                 z < TILE_SIZE;
                 z++) {

                for (int x = 0;
                     x < TILE_SIZE;
                     x++) {

                    int index =
                            z * TILE_SIZE + x;

                    StudentFootingState state =
                            tile.states[index];

                    if (state != null) {

                        graphics.setColor(

                                getColor(state)
                        );

                        graphics.fillRect(

                                x * CELL_SIZE,

                                z * CELL_SIZE,

                                CELL_SIZE,

                                CELL_SIZE
                        );
                    }

                    /*
                     * 同じXZ座標に登攀可能な
                     * ブロックが記憶されている。
                     */
                    if (tile.climbable[index]) {

                        graphics.setColor(
                                COLOR_CLIMBABLE
                        );

                        graphics.fillRect(

                                x * CELL_SIZE + 2,

                                z * CELL_SIZE + 2,

                                4,

                                4
                        );
                    }
                }
            }

            /*
             * 記憶チャンク境界。
             */
            graphics.setColor(

                    new Color(
                            255, 255, 255, 45
                    )
            );

            for (int i = 8;
                 i < TILE_SIZE;
                 i += 8) {

                int p = i * CELL_SIZE;

                graphics.drawLine(p, 0, p, size);

                graphics.drawLine(0, p, size, p);
            }

        } finally {

            graphics.dispose();
        }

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

    private static Color getColor(
            StudentFootingState state
    ) {

        return switch (state) {

            case CLEAR ->
                    COLOR_CLEAR;

            case UNCONFIRMED ->
                    COLOR_UNCONFIRMED;

            case BLOCKED ->
                    COLOR_BLOCKED;

            case DANGEROUS ->
                    COLOR_DANGEROUS;

            case PENDING ->
                    COLOR_PENDING;

            default ->
                    COLOR_UNKNOWN;
        };
    }

    /*
     * ========================================
     * 地図区画。
     * ========================================
     */

    private record TilePos(
            int x,
            int z
    ) {

        static TilePos from(BlockPos pos) {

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

    private static final class TerrainTile {

        private final StudentFootingState[] states =
                new StudentFootingState[
                        TILE_SIZE * TILE_SIZE
                        ];

        private final int[] heights =
                new int[
                        TILE_SIZE * TILE_SIZE
                        ];

        private final boolean[] climbable =
                new boolean[
                        TILE_SIZE * TILE_SIZE
                        ];

        private TerrainTile() {

            Arrays.fill(

                    heights,

                    Integer.MIN_VALUE
            );
        }

        private void accept(

                int x,

                int z,

                int y,

                StudentFootingState state

        ) {

            int index =
                    z * TILE_SIZE + x;

            if (y < heights[index]) {

                return;
            }

            heights[index] = y;

            states[index] = state;
        }

        private void markClimbable(
                int x,
                int z
        ) {

            climbable[
                    z * TILE_SIZE + x
                    ] = true;
        }
    }

    private static void exportGraph(

            StudentVisionSensor sensor,

            BlockPos originFloor,

            Path directory

    ) throws IOException {

        StudentTerrainGraphBuilder builder =
                new StudentTerrainGraphBuilder();

        long started =
                System.nanoTime();

        StudentTerrainGraph graph =
                builder.build(

                        sensor.getMemory().getChunkMap(),

                        sensor.getTerrainIndex(),

                        originFloor
                );

        long buildNanos =
                System.nanoTime() - started;

        /*
         * 足場一覧。
         */
        try (BufferedWriter writer = Files.newBufferedWriter(

                directory.resolve("graph_nodes.csv"),

                StandardCharsets.UTF_8

        )) {

            writer.write("x,y,z,features\n");

            for (StudentTerrainNode node : graph.getNodes()) {

                BlockPos floor =
                        node.floor();

                writer.write(

                        floor.getX() + ","

                                + floor.getY() + ","

                                + floor.getZ() + ","

                                + node.features()

                                .stream()

                                .map(Enum::name)

                                .sorted()

                                .collect(

                                        java.util.stream.Collectors

                                                .joining("|")
                                )
                );

                writer.newLine();
            }
        }

        /*
         * 接続一覧。
         */
        try (BufferedWriter writer = Files.newBufferedWriter(

                directory.resolve("graph_edges.csv"),

                StandardCharsets.UTF_8

        )) {

            writer.write(

                    "from_x,from_y,from_z,"

                            + "to_x,to_y,to_z,"

                            + "method,risk,verification,ticks\n"
            );

            for (StudentTerrainNode node : graph.getNodes()) {

                for (StudentTerrainEdge edge

                        : graph.getOutgoing(node.floor())) {

                    writer.write(

                            edge.from().getX() + ","

                                    + edge.from().getY() + ","

                                    + edge.from().getZ() + ","

                                    + edge.to().getX() + ","

                                    + edge.to().getY() + ","

                                    + edge.to().getZ() + ","

                                    + edge.method().name() + ","

                                    + edge.risk().name() + ","

                                    + edge.verification().name() + ","

                                    + edge.estimatedTicks()
                    );

                    writer.newLine();
                }
            }
        }

        String summary = String.format(

                java.util.Locale.ROOT,

                "[TERRAIN-GRAPH]"

                        + " Origin=%s"

                        + " Nodes=%d"

                        + " Edges=%d"

                        + " BuildTime=%.3fms"

                        + " OriginKnown=%s",

                originFloor,

                graph.nodeCount(),

                graph.edgeCount(),

                buildNanos / 1_000_000.0D,

                graph.contains(originFloor)
        );

        Files.writeString(

                directory.resolve("graph_info.txt"),

                summary + "\n",

                StandardCharsets.UTF_8
        );

        System.out.println(summary);
    }
}