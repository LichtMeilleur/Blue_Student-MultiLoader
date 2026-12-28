package com.licht_meilleur.blue_student.ai_archive.debug;

import com.licht_meilleur.blue_student.ai.vision.spatial.StudentBlockFlags;
import com.licht_meilleur.blue_student.ai.vision.StudentVisionLayer;
import com.licht_meilleur.blue_student.ai.vision.StudentVisionSnapshot;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import javax.imageio.ImageIO;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import java.util.Locale;
import java.util.Map;

public final class StudentSpatialDebugExporter {

    /*
     * 1ブロックを何ピクセルで表示するか。
     */
    private static final int CELL_SIZE = 16;

    private static final int PADDING = 24;

    /*
     * 基本属性の表示色。
     */
    private static final Color COLOR_UNKNOWN =
            new Color(32, 37, 43);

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

    private static final Color COLOR_COLLIDABLE =
            new Color(70, 190, 170);

    private static final Color COLOR_OTHER =
            new Color(150, 150, 150);

    /*
     * 足場分析用。
     */
    private static final Color COLOR_SAFE_FOOTING =
            new Color(65, 180, 115);

    private static final Color COLOR_UNCONFIRMED_FOOTING =
            new Color(215, 174, 65);

    private static final Color COLOR_BLOCKED_FOOTING =
            new Color(165, 80, 65);

    private static final Color COLOR_NO_SUPPORT =
            new Color(65, 95, 150);

    /*
     * 生徒の位置・方向。
     */
    private static final Color COLOR_STUDENT =
            new Color(255, 230, 80);

    private StudentSpatialDebugExporter() {
    }

    /*
     * ========================================
     * 全空間認識画像を出力。
     * ========================================
     */
    public static void export(
            StudentVisionSnapshot snapshot,
            Path directory
    ) throws IOException {

        if (snapshot.observedBlocks().isEmpty()) {

            return;
        }

        SpatialBounds bounds =
                SpatialBounds.from(snapshot);

        /*
         * 俯瞰画像。
         */
        writePng(
                createTopView(snapshot, bounds),
                directory.resolve("top_view.png")
        );

        /*
         * 側面画像。
         */
        writePng(
                createSideView(snapshot, bounds),
                directory.resolve("side_view.png")
        );

        /*
         * 正面認識の合成画像。
         */
        writePng(
                createFrontView(snapshot),
                directory.resolve("front_view.png")
        );

        /*
         * 足場の高さ。
         */
        writePng(
                createHeightMap(snapshot, bounds),
                directory.resolve("height_map.png")
        );

        /*
         * 足場候補。
         */
        writePng(
                createFootingMap(snapshot, bounds),
                directory.resolve("footing_map.png")
        );

        /*
         * Y座標ごとの水平断面。
         */
        Path layerDirectory =
                directory.resolve("world_layers");

        Files.createDirectories(layerDirectory);

        for (int y = bounds.minY();
             y <= bounds.maxY();
             y++) {

            writePng(
                    createWorldLayer(
                            snapshot,
                            bounds,
                            y
                    ),

                    layerDirectory.resolve(
                            "world_layer_y" + y + ".png"
                    )
            );
        }

        /*
         * 画像とワールド座標の対応情報。
         */
        exportMetadata(
                snapshot,
                bounds,
                directory.resolve("spatial_info.txt")
        );
    }

    /*
     * ========================================
     * 俯瞰画像。
     * ========================================
     *
     * 横方向：X座標
     * 縦方向：Z座標
     *
     * 同一XZ座標に複数のブロックがある場合、
     * 最も高い非AIRブロックを表示する。
     */
    private static BufferedImage createTopView(
            StudentVisionSnapshot snapshot,
            SpatialBounds bounds
    ) {

        BufferedImage image =
                createImage(
                        bounds.width(),
                        bounds.depth()
                );

        Graphics2D graphics =
                image.createGraphics();

        Map<BlockPos, Short> blocks =
                snapshot.observedBlocks();

        try {

            for (int z = bounds.minZ();
                 z <= bounds.maxZ();
                 z++) {

                for (int x = bounds.minX();
                     x <= bounds.maxX();
                     x++) {

                    short selected =
                            StudentBlockFlags.UNKNOWN;

                    for (int y = bounds.maxY();
                         y >= bounds.minY();
                         y--) {

                        short flags =
                                getFlags(blocks, x, y, z);

                        if (!StudentBlockFlags.isKnown(
                                flags
                        )) {
                            continue;
                        }

                        if (StudentBlockFlags.isAir(flags)) {

                            if (!StudentBlockFlags.isKnown(
                                    selected
                            )) {

                                selected = flags;
                            }

                            continue;
                        }

                        selected = flags;

                        break;
                    }

                    drawCell(
                            graphics,
                            x - bounds.minX(),
                            z - bounds.minZ(),
                            getBlockColor(selected)
                    );
                }
            }

            drawStudentTop(
                    graphics,
                    snapshot,
                    bounds
            );

            drawTopAxis(graphics);

        } finally {

            graphics.dispose();
        }

        return image;
    }

    /*
     * ========================================
     * 側面画像。
     * ========================================
     *
     * 横方向：Z座標
     * 縦方向：Y座標
     *
     * X方向の認識結果を合成する。
     */
    private static BufferedImage createSideView(
            StudentVisionSnapshot snapshot,
            SpatialBounds bounds
    ) {

        BufferedImage image =
                createImage(
                        bounds.depth(),
                        bounds.height()
                );

        Graphics2D graphics =
                image.createGraphics();

        Map<BlockPos, Short> blocks =
                snapshot.observedBlocks();

        try {

            for (int y = bounds.minY();
                 y <= bounds.maxY();
                 y++) {

                for (int z = bounds.minZ();
                     z <= bounds.maxZ();
                     z++) {

                    short selected =
                            StudentBlockFlags.UNKNOWN;

                    for (int x = bounds.minX();
                         x <= bounds.maxX();
                         x++) {

                        short flags =
                                getFlags(blocks, x, y, z);

                        if (getPriority(flags)
                                > getPriority(selected)) {

                            selected = flags;
                        }
                    }

                    drawCell(
                            graphics,
                            z - bounds.minZ(),
                            bounds.maxY() - y,
                            getBlockColor(selected)
                    );
                }
            }

            Vec3 eye =
                    snapshot.eyePosition();

            int eyeX = PADDING
                    + (int) Math.round(
                    (eye.z - bounds.minZ()) * CELL_SIZE
            );

            int eyeY = PADDING
                    + (int) Math.round(
                    (bounds.maxY() + 1.0D - eye.y)
                            * CELL_SIZE
            );

            graphics.setColor(COLOR_STUDENT);

            graphics.fillOval(
                    eyeX - 5,
                    eyeY - 5,
                    10,
                    10
            );

            Vec3 forward =
                    snapshot.forward();

            graphics.drawLine(
                    eyeX,
                    eyeY,

                    eyeX + (int) Math.round(
                            forward.z * CELL_SIZE * 2
                    ),

                    eyeY - (int) Math.round(
                            forward.y * CELL_SIZE * 2
                    )
            );

            graphics.drawString(
                    "+Z ->",
                    PADDING,
                    16
            );

        } finally {

            graphics.dispose();
        }

        return image;
    }

    /*
     * ========================================
     * 正面認識の合成画像。
     * ========================================
     *
     * 手前からレイヤーを順に確認し、
     * 最初に認識した非AIRブロックを表示する。
     */
    private static BufferedImage createFrontView(
            StudentVisionSnapshot snapshot
    ) {

        int width =
                snapshot.profile()
                        .horizontalResolution();

        int height =
                snapshot.profile()
                        .verticalResolution();

        BufferedImage image =
                createImage(width, height);

        Graphics2D graphics =
                image.createGraphics();

        try {

            for (int y = 0; y < height; y++) {

                for (int x = 0; x < width; x++) {

                    short selected =
                            StudentBlockFlags.UNKNOWN;

                    for (StudentVisionLayer layer
                            : snapshot.layers()) {

                        if (layer.isOccluded(x, y)) {

                            break;
                        }

                        short flags =
                                layer.getCell(x, y);

                        if (!StudentBlockFlags.isKnown(
                                flags
                        )) {

                            break;
                        }

                        selected = flags;

                        if (!StudentBlockFlags.isAir(
                                flags
                        )) {

                            break;
                        }
                    }

                    drawCell(
                            graphics,
                            x,
                            y,
                            getBlockColor(selected)
                    );
                }
            }

            graphics.setColor(Color.WHITE);

            graphics.drawString(
                    "FRONT VIEW",
                    PADDING,
                    16
            );

        } finally {

            graphics.dispose();
        }

        return image;
    }

    /*
     * ========================================
     * 高さマップ。
     * ========================================
     *
     * 認識済みのSUPPORT属性を持つブロックのうち、
     * 最も高いブロックを表示する。
     */
    private static BufferedImage createHeightMap(
            StudentVisionSnapshot snapshot,
            SpatialBounds bounds
    ) {

        BufferedImage image =
                createImage(
                        bounds.width(),
                        bounds.depth()
                );

        Graphics2D graphics =
                image.createGraphics();

        Map<BlockPos, Short> blocks =
                snapshot.observedBlocks();

        try {

            for (int z = bounds.minZ();
                 z <= bounds.maxZ();
                 z++) {

                for (int x = bounds.minX();
                     x <= bounds.maxX();
                     x++) {

                    int supportY =
                            findHighestSupport(
                                    blocks,
                                    bounds,
                                    x,
                                    z
                            );

                    Color color =
                            COLOR_UNKNOWN;

                    if (supportY != Integer.MIN_VALUE) {

                        short supportFlags =
                                getFlags(
                                        blocks,
                                        x,
                                        supportY,
                                        z
                                );

                        if (StudentBlockFlags.isDangerous(
                                supportFlags
                        )) {

                            color = COLOR_DANGEROUS;

                        } else {

                            color =
                                    getHeightColor(
                                            supportY,
                                            bounds
                                    );
                        }
                    }

                    drawCell(
                            graphics,
                            x - bounds.minX(),
                            z - bounds.minZ(),
                            color
                    );
                }
            }

            drawStudentTop(
                    graphics,
                    snapshot,
                    bounds
            );

            drawTopAxis(graphics);

        } finally {

            graphics.dispose();
        }

        return image;
    }

    /*
     * ========================================
     * 足場候補マップ。
     * ========================================
     *
     * SUPPORT属性を持つブロックの上に
     * 身体が入る空間があるか確認する。
     *
     * 今回は認識済み情報だけで判定する。
     */
    private static BufferedImage createFootingMap(
            StudentVisionSnapshot snapshot,
            SpatialBounds bounds
    ) {

        BufferedImage image =
                createImage(
                        bounds.width(),
                        bounds.depth()
                );

        Graphics2D graphics =
                image.createGraphics();

        Map<BlockPos, Short> blocks =
                snapshot.observedBlocks();

        try {

            for (int z = bounds.minZ();
                 z <= bounds.maxZ();
                 z++) {

                for (int x = bounds.minX();
                     x <= bounds.maxX();
                     x++) {

                    Color color =
                            COLOR_UNKNOWN;

                    boolean observed = false;

                    boolean unconfirmed = false;

                    boolean blocked = false;

                    boolean dangerous = false;

                    /*
                     * 上から下へ足場候補を調べる。
                     *
                     * 上の候補が使用できない場合は、
                     * 下の候補も確認する。
                     */
                    for (int y = bounds.maxY();
                         y >= bounds.minY();
                         y--) {

                        short floor =
                                getFlags(blocks, x, y, z);

                        if (!StudentBlockFlags.isKnown(
                                floor
                        )) {

                            continue;
                        }

                        observed = true;

                        if (!StudentBlockFlags.has(
                                floor,
                                StudentBlockFlags.SUPPORT
                        )) {

                            continue;
                        }

                        short feet =
                                getFlags(
                                        blocks,
                                        x,
                                        y + 1,
                                        z
                                );

                        short head =
                                getFlags(
                                        blocks,
                                        x,
                                        y + 2,
                                        z
                                );

                        /*
                         * 危険な足場。
                         */
                        if (StudentBlockFlags.isDangerous(floor)

                                || StudentBlockFlags.isDangerous(feet)

                                || StudentBlockFlags.isDangerous(head)) {

                            dangerous = true;

                            continue;
                        }

                        /*
                         * 身体の入る空間が塞がっている。
                         */
                        if (isBlockedBodySpace(feet)
                                || isBlockedBodySpace(head)) {

                            blocked = true;

                            continue;
                        }

                        /*
                         * 足元か頭の位置が未認識。
                         *
                         * 未認識空間をAIRとして扱わない。
                         */
                        if (!StudentBlockFlags.isKnown(feet)

                                || !StudentBlockFlags.isKnown(head)) {

                            unconfirmed = true;

                            continue;
                        }

                        /*
                         * 部分形状のある足場は、
                         * 実際の衝突形状による確認が必要。
                         */
                        if (StudentBlockFlags.has(
                                floor,
                                StudentBlockFlags.PARTIAL_SHAPE
                        )) {

                            unconfirmed = true;

                            continue;
                        }

                        /*
                         * 2ブロック分の空間を確認済み。
                         *
                         * ただし実際の移動可能性は
                         * 後の地形分析で確認する。
                         */
                        color = COLOR_SAFE_FOOTING;

                        break;
                    }

                    if (!color.equals(COLOR_SAFE_FOOTING)) {

                        if (dangerous) {

                            color = COLOR_DANGEROUS;

                        } else if (unconfirmed) {

                            color = COLOR_UNCONFIRMED_FOOTING;

                        } else if (blocked) {

                            color = COLOR_BLOCKED_FOOTING;

                        } else if (observed) {

                            color = COLOR_NO_SUPPORT;
                        }
                    }

                    drawCell(
                            graphics,
                            x - bounds.minX(),
                            z - bounds.minZ(),
                            color
                    );
                }
            }

            drawStudentTop(
                    graphics,
                    snapshot,
                    bounds
            );

            drawTopAxis(graphics);

        } finally {

            graphics.dispose();
        }

        return image;
    }

    /*
     * ========================================
     * ワールドのY座標単位の水平断面。
     * ========================================
     */
    private static BufferedImage createWorldLayer(
            StudentVisionSnapshot snapshot,
            SpatialBounds bounds,
            int layerY
    ) {

        BufferedImage image =
                createImage(
                        bounds.width(),
                        bounds.depth()
                );

        Graphics2D graphics =
                image.createGraphics();

        Map<BlockPos, Short> blocks =
                snapshot.observedBlocks();

        try {

            for (int z = bounds.minZ();
                 z <= bounds.maxZ();
                 z++) {

                for (int x = bounds.minX();
                     x <= bounds.maxX();
                     x++) {

                    short flags =
                            getFlags(
                                    blocks,
                                    x,
                                    layerY,
                                    z
                            );

                    drawCell(
                            graphics,
                            x - bounds.minX(),
                            z - bounds.minZ(),
                            getBlockColor(flags)
                    );
                }
            }

            /*
             * 生徒の目が存在する断面にだけ
             * 位置マーカーを表示する。
             */
            if ((int) Math.floor(
                    snapshot.eyePosition().y
            ) == layerY) {

                drawStudentTop(
                        graphics,
                        snapshot,
                        bounds
                );
            }

            drawTopAxis(graphics);

            graphics.setColor(Color.WHITE);

            graphics.drawString(
                    "Y = " + layerY,

                    PADDING + 110,

                    16
            );

        } finally {

            graphics.dispose();
        }

        return image;
    }

    /*
     * ========================================
     * 補助処理。
     * ========================================
     */

    private static short getFlags(
            Map<BlockPos, Short> blocks,
            int x,
            int y,
            int z
    ) {

        return blocks.getOrDefault(

                new BlockPos(x, y, z),

                StudentBlockFlags.UNKNOWN
        );
    }

    private static int findHighestSupport(
            Map<BlockPos, Short> blocks,
            SpatialBounds bounds,
            int x,
            int z
    ) {

        for (int y = bounds.maxY();
             y >= bounds.minY();
             y--) {

            short flags =
                    getFlags(blocks, x, y, z);

            if (StudentBlockFlags.has(
                    flags,
                    StudentBlockFlags.SUPPORT
            )) {

                return y;
            }
        }

        return Integer.MIN_VALUE;
    }

    private static boolean isBlockedBodySpace(
            short flags
    ) {

        return StudentBlockFlags.has(
                flags,
                StudentBlockFlags.COLLIDABLE
        )

                || StudentBlockFlags.has(
                flags,
                StudentBlockFlags.FLUID
        )

                || StudentBlockFlags.has(
                flags,
                StudentBlockFlags.SLOWING
        )

                || StudentBlockFlags.isDangerous(flags);
    }

    private static int getPriority(short flags) {

        if (!StudentBlockFlags.isKnown(flags)) {
            return 0;
        }

        if (StudentBlockFlags.isDangerous(flags)) {
            return 8;
        }

        if (StudentBlockFlags.has(
                flags,
                StudentBlockFlags.CLIMBABLE
        )) {
            return 7;
        }

        if (StudentBlockFlags.isOccluder(flags)) {
            return 6;
        }

        if (StudentBlockFlags.has(
                flags,
                StudentBlockFlags.COLLIDABLE
        )) {
            return 5;
        }

        if (StudentBlockFlags.has(
                flags,
                StudentBlockFlags.FLUID
        )) {
            return 4;
        }

        if (!StudentBlockFlags.isAir(flags)) {
            return 3;
        }

        return 1;
    }

    private static Color getBlockColor(short flags) {

        if (!StudentBlockFlags.isKnown(flags)) {

            return COLOR_UNKNOWN;
        }

        if (StudentBlockFlags.isDangerous(flags)) {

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

            return COLOR_COLLIDABLE;
        }

        if (StudentBlockFlags.isAir(flags)) {

            return COLOR_AIR;
        }

        return COLOR_OTHER;
    }

    /*
     * 低い位置を青、
     * 中間を緑、
     * 高い位置を赤にする。
     */
    private static Color getHeightColor(
            int y,
            SpatialBounds bounds
    ) {

        double range =
                Math.max(
                        1.0D,
                        bounds.maxY() - bounds.minY()
                );

        float ratio =
                (float) (
                        (y - bounds.minY()) / range
                );

        ratio =
                Math.max(
                        0.0F,
                        Math.min(1.0F, ratio)
                );

        float hue =
                (1.0F - ratio) * 0.66F;

        return Color.getHSBColor(
                hue,
                0.75F,
                0.90F
        );
    }

    private static BufferedImage createImage(
            int width,
            int height
    ) {

        BufferedImage image =
                new BufferedImage(

                        width * CELL_SIZE
                                + PADDING * 2,

                        height * CELL_SIZE
                                + PADDING * 2,

                        BufferedImage.TYPE_INT_RGB
                );

        Graphics2D graphics =
                image.createGraphics();

        try {

            graphics.setColor(COLOR_UNKNOWN);

            graphics.fillRect(
                    0,
                    0,
                    image.getWidth(),
                    image.getHeight()
            );

        } finally {

            graphics.dispose();
        }

        return image;
    }

    private static void drawCell(
            Graphics2D graphics,
            int x,
            int y,
            Color color
    ) {

        int pixelX =
                PADDING + x * CELL_SIZE;

        int pixelY =
                PADDING + y * CELL_SIZE;

        graphics.setColor(color);

        graphics.fillRect(
                pixelX,
                pixelY,
                CELL_SIZE,
                CELL_SIZE
        );

        /*
         * 認識済みセルにだけ薄い格子を表示する。
         */
        if (!color.equals(COLOR_UNKNOWN)) {

            graphics.setColor(
                    new Color(0, 0, 0, 35)
            );

            graphics.drawRect(
                    pixelX,
                    pixelY,
                    CELL_SIZE - 1,
                    CELL_SIZE - 1
            );
        }
    }

    /*
     * 生徒の位置と向いている方向。
     */
    private static void drawStudentTop(
            Graphics2D graphics,
            StudentVisionSnapshot snapshot,
            SpatialBounds bounds
    ) {

        Vec3 eye =
                snapshot.eyePosition();

        int x = PADDING
                + (int) Math.round(
                (eye.x - bounds.minX()) * CELL_SIZE
        );

        int y = PADDING
                + (int) Math.round(
                (eye.z - bounds.minZ()) * CELL_SIZE
        );

        graphics.setColor(Color.BLACK);

        graphics.fillOval(
                x - 7,
                y - 7,
                14,
                14
        );

        graphics.setColor(COLOR_STUDENT);

        graphics.fillOval(
                x - 5,
                y - 5,
                10,
                10
        );

        Vec3 forward =
                snapshot.forward();

        double horizontalLength =
                Math.hypot(
                        forward.x,
                        forward.z
                );

        if (horizontalLength > 0.0001D) {

            double dx =
                    forward.x / horizontalLength;

            double dz =
                    forward.z / horizontalLength;

            int endX =
                    x + (int) Math.round(
                            dx * CELL_SIZE * 1.5D
                    );

            int endY =
                    y + (int) Math.round(
                            dz * CELL_SIZE * 1.5D
                    );

            graphics.drawLine(
                    x,
                    y,
                    endX,
                    endY
            );

            /*
             * 矢印の先端。
             */
            graphics.drawLine(
                    endX,
                    endY,

                    endX - (int) Math.round(
                            dx * 6 - dz * 4
                    ),

                    endY - (int) Math.round(
                            dz * 6 + dx * 4
                    )
            );

            graphics.drawLine(
                    endX,
                    endY,

                    endX - (int) Math.round(
                            dx * 6 + dz * 4
                    ),

                    endY - (int) Math.round(
                            dz * 6 - dx * 4
                    )
            );
        }
    }

    private static void drawTopAxis(
            Graphics2D graphics
    ) {

        graphics.setColor(Color.WHITE);

        graphics.drawString(
                "+X ->",
                PADDING,
                16
        );

        graphics.drawString(
                "+Z down",
                PADDING + 50,
                16
        );
    }

    /*
     * ========================================
     * 座標対応情報。
     * ========================================
     */
    private static void exportMetadata(
            StudentVisionSnapshot snapshot,
            SpatialBounds bounds,
            Path output
    ) throws IOException {

        StringBuilder text =
                new StringBuilder();

        text.append(
                "========== SPATIAL DEBUG ==========\n"
        );

        text.append("Eye Position: ")
                .append(snapshot.eyePosition())
                .append('\n');

        text.append("Forward: ")
                .append(snapshot.forward())
                .append('\n');

        text.append("Observed Blocks: ")
                .append(snapshot.observedBlockCount())
                .append('\n');

        text.append("\nWORLD BOUNDS\n");

        text.append("Min X: ")
                .append(bounds.minX())
                .append('\n');

        text.append("Max X: ")
                .append(bounds.maxX())
                .append('\n');

        text.append("Min Y: ")
                .append(bounds.minY())
                .append('\n');

        text.append("Max Y: ")
                .append(bounds.maxY())
                .append('\n');

        text.append("Min Z: ")
                .append(bounds.minZ())
                .append('\n');

        text.append("Max Z: ")
                .append(bounds.maxZ())
                .append('\n');

        text.append(
                String.format(
                        Locale.ROOT,
                        "\nSize: %d x %d x %d blocks\n",
                        bounds.width(),
                        bounds.height(),
                        bounds.depth()
                )
        );

        text.append("Pixels per block: ")
                .append(CELL_SIZE)
                .append('\n');

        text.append("\nIMAGE AXES\n");

        text.append(
                "Top View: X right, Z down\n"
        );

        text.append(
                "Side View: Z right, Y up\n"
        );

        text.append(
                "Front View: Angular projection\n"
        );

        text.append("\nFOOTING LEGEND\n");

        text.append(
                "GREEN = Observed support and clear body space\n"
        );

        text.append(
                "YELLOW = Unconfirmed footing\n"
        );

        text.append(
                "BROWN RED = Blocked body space\n"
        );

        text.append(
                "RED = Dangerous footing\n"
        );

        text.append(
                "DARK BLUE = Observed column without confirmed support\n"
        );

        text.append(
                "DARK GRAY = Unknown column\n"
        );

        text.append(
                "\nFooting results are provisional."
                        + "\nNo world queries were performed."
                        + "\nEntity collision and actual reachability"
                        + " are not verified.\n"
        );

        Files.writeString(
                output,
                text.toString(),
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
     * 認識した空間の境界。
     * ========================================
     */
    private record SpatialBounds(

            int minX,

            int maxX,

            int minY,

            int maxY,

            int minZ,

            int maxZ

    ) {

        public static SpatialBounds from(
                StudentVisionSnapshot snapshot
        ) {

            BlockPos eye =
                    BlockPos.containing(
                            snapshot.eyePosition()
                    );

            int minX = eye.getX();

            int maxX = eye.getX();

            int minY = eye.getY();

            int maxY = eye.getY();

            int minZ = eye.getZ();

            int maxZ = eye.getZ();

            for (BlockPos pos
                    : snapshot.observedBlocks().keySet()) {

                minX = Math.min(
                        minX,
                        pos.getX()
                );

                maxX = Math.max(
                        maxX,
                        pos.getX()
                );

                minY = Math.min(
                        minY,
                        pos.getY()
                );

                maxY = Math.max(
                        maxY,
                        pos.getY()
                );

                minZ = Math.min(
                        minZ,
                        pos.getZ()
                );

                maxZ = Math.max(
                        maxZ,
                        pos.getZ()
                );
            }

            return new SpatialBounds(
                    minX,
                    maxX,
                    minY,
                    maxY,
                    minZ,
                    maxZ
            );
        }

        public int width() {

            return maxX - minX + 1;
        }

        public int height() {

            return maxY - minY + 1;
        }

        public int depth() {

            return maxZ - minZ + 1;
        }
    }
}