package com.licht_meilleur.blue_student.ai_archive.movement.graph;

import com.licht_meilleur.blue_student.ai_archive.movement.risk.StudentMovementRiskEvaluator;
import com.licht_meilleur.blue_student.ai_archive.movement.risk.StudentRiskLevel;

import com.licht_meilleur.blue_student.ai.vision.spatial.StudentBlockFlags;
import com.licht_meilleur.blue_student.ai.vision.spatial.StudentSpatialChunkMap;

import com.licht_meilleur.blue_student.ai_archive.vision.terrain.StudentTerrainFeature;
import com.licht_meilleur.blue_student.ai_archive.vision.terrain.StudentTerrainFeaturePoint;
import com.licht_meilleur.blue_student.ai_archive.vision.terrain.StudentTerrainFeatureExtractor;
import com.licht_meilleur.blue_student.ai_archive.vision.terrain.StudentTerrainIndex;
import com.licht_meilleur.blue_student.ai_archive.vision.terrain.StudentTerrainTransition;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class StudentTerrainGraphBuilder {

    /*
     * 初期テスト用の探索制限。
     */
    private static final int HORIZONTAL_RADIUS = 12;

    private static final int VERTICAL_RADIUS = 6;

    private static final int MAX_NODES = 384;

    private static final int MAX_JUMP_CANDIDATES = 6;

    /*
     * 跳躍候補を抽出するための上限。
     *
     * 実際の跳躍能力ではない。
     */
    private static final double MAX_JUMP_DISTANCE = 8.0D;

    private static final int MAX_JUMP_UP = 3;

    private static final int MAX_JUMP_DOWN = 4;

    private static final int MAX_CLIMB_HEIGHT = 8;

    private static final int[][] DIRECTIONS = {

            { 0, -1 },

            { 1, -1 },

            { 1,  0 },

            { 1,  1 },

            { 0,  1 },

            {-1,  1 },

            {-1,  0},

            {-1, -1}
    };

    private static final Direction[] CARDINALS = {

            Direction.NORTH,

            Direction.SOUTH,

            Direction.WEST,

            Direction.EAST
    };

    private final StudentTerrainFeatureExtractor extractor =
            new StudentTerrainFeatureExtractor();

    /*
     * ========================================
     * グラフ構築。
     * ========================================
     */

    public StudentTerrainGraph build(

            StudentSpatialChunkMap memory,

            StudentTerrainIndex terrain,

            BlockPos originFloor

    ) {

        StudentTerrainGraph graph =
                new StudentTerrainGraph();

        List<StudentTerrainFeaturePoint> points =
                new ArrayList<>(

                        extractor.extract(

                                memory,

                                terrain,

                                originFloor,

                                HORIZONTAL_RADIUS,

                                VERTICAL_RADIUS
                        )
                );

        /*
         * 現在位置に近い足場から登録する。
         */
        points.sort(

                Comparator.comparingDouble(

                        point -> distanceSquared(

                                originFloor,

                                point.position()
                        )
                )
        );

        for (StudentTerrainFeaturePoint point : points) {

            if (!point.has(StudentTerrainFeature.FOOTING)

                    || point.has(StudentTerrainFeature.DANGEROUS)) {

                continue;
            }

            graph.addNode(

                    new StudentTerrainNode(

                            point.position(),

                            point.features()
                    )
            );

            if (graph.nodeCount() >= MAX_NODES) {

                break;
            }
        }

        /*
         * 歩行接続を優先して構築する。
         */
        for (StudentTerrainNode node : graph.getNodes()) {

            addWalkingEdges(

                    graph,

                    memory,

                    node
            );

            addVerticalEdges(

                    graph,

                    memory,

                    terrain,

                    node
            );
        }

        /*
         * 特殊移動の候補。
         */
        for (StudentTerrainNode node : graph.getNodes()) {

            addJumpEdges(

                    graph,

                    node
            );

            addClimbEdges(

                    graph,

                    memory,

                    node
            );
        }

        return graph;
    }

    /*
     * ========================================
     * 水平方向の歩行接続。
     * ========================================
     */

    private void addWalkingEdges(

            StudentTerrainGraph graph,

            StudentSpatialChunkMap memory,

            StudentTerrainNode origin

    ) {

        for (int[] direction : DIRECTIONS) {

            int dx = direction[0];

            int dz = direction[1];

            BlockPos targetFloor =
                    origin.floor().offset(dx, 0, dz);

            StudentTerrainNode target =
                    graph.getNode(targetFloor);

            if (target == null) {

                continue;
            }

            boolean diagonal =
                    dx != 0 && dz != 0;

            /*
             * 斜め移動による角のショートカットを防止。
             */
            if (diagonal) {

                BlockPos sideA =
                        origin.floor().offset(dx, 0, 0);

                BlockPos sideB =
                        origin.floor().offset(0, 0, dz);

                if (!graph.contains(sideA)

                        || !graph.contains(sideB)) {

                    continue;
                }

                if (!isKnownClear(memory, sideA.above())

                        || !isKnownClear(memory, sideA.above(2))

                        || !isKnownClear(memory, sideB.above())

                        || !isKnownClear(memory, sideB.above(2))) {

                    continue;
                }
            }

            boolean precise =

                    origin.isNarrow()

                            || target.isNarrow();

            boolean fallHazard =

                    origin.has(StudentTerrainFeature.DROP_EDGE)

                            || target.has(StudentTerrainFeature.DROP_EDGE);

            /*
             * 前回実装した危険度評価を使用する。
             *
             * この段階では記憶上の評価であり、
             * 物理的な移動成功を保証しない。
             */
            StudentMovementRiskEvaluator.Evaluation evaluation =
                    StudentMovementRiskEvaluator.evaluate(

                            new StudentMovementRiskEvaluator.Context(

                                    precise

                                            ? StudentMovementRiskEvaluator.Method.PRECISE_WALK

                                            : StudentMovementRiskEvaluator.Method.WALK,

                                    true,

                                    true,

                                    true,

                                    true,

                                    precise,

                                    fallHazard,

                                    false,

                                    false,

                                    true,

                                    true,

                                    0
                            )
                    );

            double distance =
                    diagonal ? Math.sqrt(2.0D) : 1.0D;

            graph.addEdge(

                    new StudentTerrainEdge(

                            origin.floor(),

                            target.floor(),

                            precise

                                    ? StudentTerrainEdge.Method.PRECISE_WALK

                                    : StudentTerrainEdge.Method.WALK,

                            evaluation.level(),

                            distance * (precise ? 12.0D : 5.0D),

                            StudentTerrainEdge.Verification.MEMORY_CHECKED
                    )
            );
        }
    }

    /*
     * ========================================
     * 段差・降下候補。
     * ========================================
     */

    private void addVerticalEdges(

            StudentTerrainGraph graph,

            StudentSpatialChunkMap memory,

            StudentTerrainIndex terrain,

            StudentTerrainNode origin

    ) {

        for (Direction direction : CARDINALS) {

            StudentTerrainTransition transition =
                    terrain.inspectTransition(

                            memory,

                            origin.floor(),

                            direction
                    );

            BlockPos targetFloor =
                    transition.targetFloor();

            if (targetFloor == null

                    || !graph.contains(targetFloor)) {

                continue;
            }

            switch (transition.type()) {

                case STEP_UP -> graph.addEdge(

                        new StudentTerrainEdge(

                                origin.floor(),

                                targetFloor,

                                StudentTerrainEdge.Method.STEP_UP,

                                StudentRiskLevel.MODERATE,

                                12.0D,

                                StudentTerrainEdge.Verification.CANDIDATE
                        )
                );

                case STEP_DOWN -> graph.addEdge(

                        new StudentTerrainEdge(

                                origin.floor(),

                                targetFloor,

                                StudentTerrainEdge.Method.STEP_DOWN,

                                StudentRiskLevel.MODERATE,

                                8.0D,

                                StudentTerrainEdge.Verification.CANDIDATE
                        )
                );

                case DROP_CANDIDATE -> graph.addEdge(

                        new StudentTerrainEdge(

                                origin.floor(),

                                targetFloor,

                                StudentTerrainEdge.Method.DROP,

                                StudentRiskLevel.HIGH,

                                15.0D,

                                StudentTerrainEdge.Verification.CANDIDATE
                        )
                );

                default -> {
                }
            }
        }
    }

    /*
     * ========================================
     * 跳躍候補。
     * ========================================
     *
     * ここでは自己投射を実行せず、
     * 距離・高低差によって候補を絞り込む。
     */
    private void addJumpEdges(

            StudentTerrainGraph graph,

            StudentTerrainNode origin

    ) {

        List<StudentTerrainNode> candidates =
                new ArrayList<>();

        for (StudentTerrainNode target : graph.getNodes()) {

            if (origin.floor().equals(target.floor())) {

                continue;
            }

            /*
             * 通常移動の接続が存在する場合、
             * 同じ地点への跳躍は省略。
             */
            if (graph.hasConnection(

                    origin.floor(),

                    target.floor()

            )) {

                continue;
            }

            int dy =

                    target.floor().getY()

                            - origin.floor().getY();

            if (dy > MAX_JUMP_UP

                    || dy < -MAX_JUMP_DOWN) {

                continue;
            }

            double horizontal2 =
                    horizontalDistanceSquared(

                            origin.floor(),

                            target.floor()
                    );

            if (horizontal2 < 1.0D

                    || horizontal2

                    > MAX_JUMP_DISTANCE * MAX_JUMP_DISTANCE) {

                continue;
            }

            candidates.add(target);
        }

        /*
         * 近い足場を優先する。
         *
         * 高低差も考慮するが、
         * 下降そのものを目的にしない。
         */
        candidates.sort(

                Comparator

                        .comparingDouble(

                                (StudentTerrainNode target) ->

                                        distanceSquared(

                                                origin.floor(),

                                                target.floor()

                                        )

                                                + Math.max(

                                                0,

                                                origin.floor().getY()

                                                        - target.floor().getY()

                                        ) * 8.0D
                        )

                        .thenComparingInt(n -> n.floor().getX())

                        .thenComparingInt(n -> n.floor().getY())

                        .thenComparingInt(n -> n.floor().getZ())
        );

        int added = 0;

        for (StudentTerrainNode target : candidates) {

            double distance =
                    Math.sqrt(

                            horizontalDistanceSquared(

                                    origin.floor(),

                                    target.floor()
                            )
                    );

            /*
             * 未検証のジャンプ。
             *
             * 安全確定とは扱わない。
             */
            graph.addEdge(

                    new StudentTerrainEdge(

                            origin.floor(),

                            target.floor(),

                            StudentTerrainEdge.Method.JUMP,

                            StudentRiskLevel.HIGH,

                            8.0D + distance * 2.0D,

                            StudentTerrainEdge.Verification.CANDIDATE
                    )
            );

            added++;

            if (added >= MAX_JUMP_CANDIDATES) {

                break;
            }
        }
    }

    /*
     * ========================================
     * 登攀候補。
     * ========================================
     *
     * 連続した登攀可能ブロックを検索し、
     * 上端付近の足場と接続する。
     */
    private void addClimbEdges(

            StudentTerrainGraph graph,

            StudentSpatialChunkMap memory,

            StudentTerrainNode origin

    ) {

        BlockPos feet =
                origin.floor().above();

        List<BlockPos> entrances =
                new ArrayList<>();

        entrances.add(feet);

        for (Direction direction : CARDINALS) {

            entrances.add(
                    feet.relative(direction)
            );
        }

        for (BlockPos entrance : entrances) {

            if (!isClimbable(memory, entrance)) {

                continue;
            }

            int climbHeight = 0;

            while (climbHeight < MAX_CLIMB_HEIGHT

                    && isClimbable(

                    memory,

                    entrance.above(climbHeight)

            )) {

                climbHeight++;
            }

            if (climbHeight < 1) {

                continue;
            }

            BlockPos topFeet =
                    entrance.above(climbHeight);

            /*
             * 上端周辺の出口候補。
             */
            for (int dy = -1; dy <= 0; dy++) {

                BlockPos exitFloor =
                        topFeet.below().offset(0, dy, 0);

                addClimbExit(

                        graph,

                        origin,

                        exitFloor,

                        climbHeight
                );

                for (Direction direction : CARDINALS) {

                    addClimbExit(

                            graph,

                            origin,

                            exitFloor.relative(direction),

                            climbHeight
                    );
                }
            }
        }
    }

    private void addClimbExit(

            StudentTerrainGraph graph,

            StudentTerrainNode origin,

            BlockPos exitFloor,

            int climbHeight

    ) {

        StudentTerrainNode target =
                graph.getNode(exitFloor);

        if (target == null

                || target.floor().getY()
                <= origin.floor().getY()) {

            return;
        }

        /*
         * はしごへの接近・出口の物理検証は
         * 既存の登攀処理に委譲する予定。
         */
        graph.addEdge(

                new StudentTerrainEdge(

                        origin.floor(),

                        target.floor(),

                        StudentTerrainEdge.Method.CLIMB,

                        StudentRiskLevel.HIGH,

                        climbHeight * 6.0D + 8.0D,

                        StudentTerrainEdge.Verification.CANDIDATE
                )
        );
    }

    /*
     * ========================================
     * 共通判定。
     * ========================================
     */

    private static boolean isClimbable(

            StudentSpatialChunkMap memory,

            BlockPos position

    ) {

        short flags =
                memory.getFlags(position);

        return StudentBlockFlags.isKnown(flags)

                && StudentBlockFlags.has(

                flags,

                StudentBlockFlags.CLIMBABLE
        )

                && !StudentBlockFlags.isDangerous(flags);
    }

    private static boolean isKnownClear(

            StudentSpatialChunkMap memory,

            BlockPos position

    ) {

        short flags =
                memory.getFlags(position);

        return StudentBlockFlags.isKnown(flags)

                && !StudentBlockFlags.has(

                flags,

                StudentBlockFlags.COLLIDABLE
        )

                && !StudentBlockFlags.has(

                flags,

                StudentBlockFlags.FLUID
        )

                && !StudentBlockFlags.has(

                flags,

                StudentBlockFlags.SLOWING
        )

                && !StudentBlockFlags.isDangerous(flags);
    }

    private static double distanceSquared(

            BlockPos first,

            BlockPos second

    ) {

        double dy =
                first.getY() - second.getY();

        return horizontalDistanceSquared(first, second)

                + dy * dy;
    }

    private static double horizontalDistanceSquared(

            BlockPos first,

            BlockPos second

    ) {

        double dx =
                first.getX() - second.getX();

        double dz =
                first.getZ() - second.getZ();

        return dx * dx + dz * dz;
    }
}