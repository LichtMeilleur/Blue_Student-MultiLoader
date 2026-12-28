package com.licht_meilleur.blue_student.ai_archive.movement.layer;

import com.licht_meilleur.blue_student.ai.movement.layer.StudentMovementLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import com.licht_meilleur.blue_student.ai.terrain.jump.StudentJumpProfile;


import java.util.*;
import java.util.function.Predicate;

public final class StudentLayerPathFinder {

    private static final int[][] DIRECTIONS = {

            { 0, -1 },
            { 1, -1 },
            { 1,  0 },
            { 1,  1 },
            { 0,  1 },
            {-1,  1 },
            {-1,  0 },
            {-1, -1}
    };

    private record SearchNode(

            BlockPos position,

            double cost,

            double estimatedTotal

    ) {
    }

    public record Result(

            boolean reached,

            List<BlockPos> path,

            int expandedNodes

    ) {

        public Result {

            path = List.copyOf(path);
        }
    }

    /*
     * ========================================
     * 同一レイヤー内の経路探索。
     * ========================================
     */

    public Result findPath(

            StudentMovementLayer layer,

            BlockPos start,

            BlockPos destination

    ) {

        if (layer == null

                || start.getY() != layer.floorY()

                || destination.getY() != layer.floorY()

                || !layer.isWalkable(start.getX(), start.getZ())

                || !layer.isWalkable(
                destination.getX(),
                destination.getZ()
        )) {

            return new Result(false, List.of(), 0);
        }

        PriorityQueue<SearchNode> open =
                new PriorityQueue<>(

                        Comparator.comparingDouble(
                                SearchNode::estimatedTotal
                        )
                );

        Map<BlockPos, Double> costs =
                new HashMap<>();

        Map<BlockPos, BlockPos> previous =
                new HashMap<>();

        Set<BlockPos> closed =
                new HashSet<>();

        costs.put(start, 0.0D);

        open.add(

                new SearchNode(

                        start,

                        0.0D,

                        heuristic(start, destination)
                )
        );

        int expanded = 0;

        /*
         * 探索範囲内のセル数を上限とする。
         */
        int maxExpanded = layer.width() * layer.depth();

        while (!open.isEmpty()

                && expanded < maxExpanded) {

            SearchNode current = open.poll();

            BlockPos position = current.position();

            if (!closed.add(position)) {

                continue;
            }

            expanded++;

            if (position.equals(destination)) {

                return new Result(

                        true,

                        reconstruct(

                                start,

                                destination,

                                previous
                        ),

                        expanded
                );
            }

            for (int[] direction : DIRECTIONS) {

                int dx = direction[0];

                int dz = direction[1];

                if (!canConnect(

                        layer,

                        position.getX(),

                        position.getZ(),

                        dx,

                        dz

                )) {

                    continue;
                }

                BlockPos next =
                        position.offset(dx, 0, dz);

                if (closed.contains(next)) {

                    continue;
                }

                double distance =

                        dx != 0 && dz != 0

                                ? Math.sqrt(2.0D)

                                : 1.0D;

                /*
                 * 狭い足場を通る場合は
                 * 少しだけ移動コストを増やす。
                 *
                 * 狭い道そのものは禁止しない。
                 */
                double narrowCost =

                        isOpenFooting(

                                layer,

                                next.getX(),

                                next.getZ()

                        ) ? 0.0D : 0.35D;

                double newCost =

                        current.cost()

                                + distance

                                + narrowCost;

                if (newCost >= costs.getOrDefault(

                        next,

                        Double.POSITIVE_INFINITY

                )) {

                    continue;
                }

                costs.put(next, newCost);

                previous.put(next, position);

                open.add(

                        new SearchNode(

                                next,

                                newCost,

                                newCost
                                        + heuristic(next, destination)
                        )
                );
            }
        }

        return new Result(

                false,

                List.of(),

                expanded
        );
    }

    /*
     * ========================================
     * 地続きの領域を取得する。
     * ========================================
     */

    public Set<BlockPos> findConnectedArea(

            StudentMovementLayer layer,

            BlockPos start

    ) {

        if (layer == null

                || start.getY() != layer.floorY()

                || !layer.isWalkable(start.getX(), start.getZ())) {

            return Set.of();
        }

        Set<BlockPos> visited =
                new HashSet<>();

        ArrayDeque<BlockPos> queue =
                new ArrayDeque<>();

        visited.add(start);

        queue.addLast(start);

        while (!queue.isEmpty()) {

            BlockPos position = queue.removeFirst();

            for (int[] direction : DIRECTIONS) {

                int dx = direction[0];

                int dz = direction[1];

                if (!canConnect(

                        layer,

                        position.getX(),

                        position.getZ(),

                        dx,

                        dz

                )) {

                    continue;
                }

                BlockPos next =
                        position.offset(dx, 0, dz);

                if (visited.add(next)) {

                    queue.addLast(next);
                }
            }
        }

        return Set.copyOf(visited);
    }

    /*
     * ========================================
     * 隣接足場への接続判定。
     * ========================================
     */

    public static boolean canConnect(

            StudentMovementLayer layer,

            int x,

            int z,

            int dx,

            int dz

    ) {

        if (Math.abs(dx) > 1

                || Math.abs(dz) > 1

                || (dx == 0 && dz == 0)) {

            return false;
        }

        if (!layer.isWalkable(x, z)

                || !layer.isWalkable(x + dx, z + dz)) {

            return false;
        }

        /*
         * 斜め方向への移動では、
         * 角を横切る途中の足場も確認する。
         */
        if (dx != 0 && dz != 0) {

            return layer.isWalkable(x + dx, z)

                    && layer.isWalkable(x, z + dz);
        }

        return true;
    }

    public static boolean isOpenFooting(

            StudentMovementLayer layer,

            int x,

            int z

    ) {

        for (int[] direction : DIRECTIONS) {

            if (!layer.isWalkable(

                    x + direction[0],

                    z + direction[1]

            )) {

                return false;
            }
        }

        return layer.isWalkable(x, z);
    }

    /*
     * 8方向移動に対応する推定距離。
     */
    private static double heuristic(

            BlockPos from,

            BlockPos to

    ) {

        int dx =
                Math.abs(from.getX() - to.getX());

        int dz =
                Math.abs(from.getZ() - to.getZ());

        int diagonal = Math.min(dx, dz);

        int straight = Math.max(dx, dz) - diagonal;

        return diagonal * Math.sqrt(2.0D) + straight;
    }

    private static List<BlockPos> reconstruct(

            BlockPos start,

            BlockPos destination,

            Map<BlockPos, BlockPos> previous

    ) {

        List<BlockPos> path =
                new ArrayList<>();

        BlockPos current = destination;

        path.add(current);

        while (!current.equals(start)) {

            current = previous.get(current);

            if (current == null) {

                return List.of();
            }

            path.add(current);
        }

        Collections.reverse(path);

        return List.copyOf(path);
    }

    /*
     * 逆算探索用の探索ノード。
     */
    private record ReverseNode(
            BlockPos position,
            double cost
    ) {
    }

    /*
     * 足場の支持ブロック座標から
     * 生徒の立ち位置へ変換する。
     */
    private static Vec3 standingPosition(BlockPos floor) {

        return new Vec3(
                floor.getX() + 0.5D,
                floor.getY() + 1.0D,
                floor.getZ() + 0.5D
        );
    }

    /*
     * 目的地から現在地への逆算探索。
     *
     * 戻り値の経路は実際の移動順序：
     * 現在地 → 目的地
     */
    public Result findReversePath(

            StudentMovementLayer layer,

            BlockPos start,

            BlockPos destination,

            Predicate<Vec3> positionAllowed

    ) {

        if (layer == null

                || start.getY() != layer.floorY()

                || destination.getY() != layer.floorY()

                || !layer.isWalkable(
                start.getX(),
                start.getZ()
        )

                || !layer.isWalkable(
                destination.getX(),
                destination.getZ()
        )

                || !positionAllowed.test(standingPosition(start))

                || !positionAllowed.test(
                standingPosition(destination)
        )) {

            return new Result(false, List.of(), 0);
        }

        PriorityQueue<ReverseNode> open =
                new PriorityQueue<>(

                        Comparator.comparingDouble(
                                ReverseNode::cost
                        )
                );

        Map<BlockPos, Double> costs =
                new HashMap<>();

        /*
         * 実際の進行方向における次の地点。
         */
        Map<BlockPos, BlockPos> nextPositions =
                new HashMap<>();

        Set<BlockPos> closed =
                new HashSet<>();

        /*
         * 目的地から探索を開始。
         */
        costs.put(destination, 0.0D);

        open.add(
                new ReverseNode(destination, 0.0D)
        );

        int expanded = 0;

        int maxExpanded =
                layer.width() * layer.depth();

        while (!open.isEmpty()

                && expanded < maxExpanded) {

            ReverseNode current = open.poll();

            BlockPos position = current.position();

            if (!closed.add(position)) {

                continue;
            }

            expanded++;

            /*
             * 現在地まで逆算できた。
             */
            if (position.equals(start)) {

                return reconstructReversePath(

                        start,

                        destination,

                        nextPositions,

                        expanded
                );
            }

            for (int[] direction : DIRECTIONS) {

                int dx = direction[0];

                int dz = direction[1];

                /*
                 * 実際の移動における
                 * 一つ前の足場を検索する。
                 */
                BlockPos previous =
                        position.offset(dx, 0, dz);

                if (closed.contains(previous)) {

                    continue;
                }

                /*
                 * 探索方向ではなく、
                 * 実際の移動方向で接続判定。
                 */
                if (!canConnect(

                        layer,

                        previous.getX(),

                        previous.getZ(),

                        -dx,

                        -dz

                )) {

                    continue;
                }

                if (!positionAllowed.test(
                        standingPosition(previous)
                )) {

                    continue;
                }

                /*
                 * 斜め移動時の通過範囲も確認する。
                 */
                if (dx != 0 && dz != 0) {

                    if (!positionAllowed.test(

                            standingPosition(
                                    previous.offset(-dx, 0, 0)
                            )

                    ) || !positionAllowed.test(

                            standingPosition(
                                    previous.offset(0, 0, -dz)
                            )

                    )) {

                        continue;
                    }
                }

                double distance =

                        dx != 0 && dz != 0

                                ? Math.sqrt(2.0D)

                                : 1.0D;

                boolean narrow =

                        !isOpenFooting(

                                layer,

                                previous.getX(),

                                previous.getZ()

                        ) || !isOpenFooting(

                                layer,

                                position.getX(),

                                position.getZ()
                        );

                /*
                 * 狭い足場は精密歩行が必要になるので、
                 * 移動コストを増加させる。
                 */
                double stepCost =

                        distance * (narrow ? 2.0D : 1.0D);

                double newCost =
                        current.cost() + stepCost;

                if (newCost >= costs.getOrDefault(

                        previous,

                        Double.POSITIVE_INFINITY

                )) {

                    continue;
                }

                costs.put(previous, newCost);

                /*
                 * previousからpositionへ進めば、
                 * 最終目的地につながる。
                 */
                nextPositions.put(previous, position);

                open.add(

                        new ReverseNode(

                                previous,

                                newCost
                        )
                );
            }
        }

        return new Result(

                false,

                List.of(),

                expanded
        );
    }

    /*
     * 逆算結果から実際の移動順序を作成。
     */
    private Result reconstructReversePath(

            BlockPos start,

            BlockPos destination,

            Map<BlockPos, BlockPos> nextPositions,

            int expanded

    ) {

        List<BlockPos> path =
                new ArrayList<>();

        Set<BlockPos> visited =
                new HashSet<>();

        BlockPos position = start;

        while (position != null) {

            /*
             * 異常な循環経路に対する保険。
             */
            if (!visited.add(position)) {

                return new Result(

                        false,

                        List.of(),

                        expanded
                );
            }

            path.add(position);

            if (position.equals(destination)) {

                return new Result(

                        true,

                        path,

                        expanded
                );
            }

            position = nextPositions.get(position);
        }

        return new Result(

                false,

                List.of(),

                expanded
        );
    }

    public enum MoveType {

        WALK,

        JUMP,

        CLIMB
    }

    /*
     * 実際に進む方向の移動区間。
     *
     * climbBaseは登攀の場合だけ使用する。
     */
    public record RouteEdge(

            BlockPos from,

            BlockPos to,

            MoveType type,

            Vec3 climbBase,

            double cost

    ) {
    }

    public record MultiLayerResult(

            boolean reached,

            List<RouteEdge> edges,

            int expandedNodes

    ) {

        public MultiLayerResult {

            edges = List.copyOf(edges);
        }
    }

    private final StudentLayerTransitionFinder transitionFinder =
            new StudentLayerTransitionFinder();

    /*
     * 複数レイヤーを対象とする逆算探索。
     *
     * bannedEdges:
     * 物理検証で失敗した区間。
     *
     * climbEdges:
     * 記憶されたはしごから生成した登攀区間。
     */
    public MultiLayerResult findMultiLayerReversePath(

            StudentMovementLayerMap map,

            BlockPos start,

            BlockPos destination,

            StudentJumpProfile profile,

            boolean allowJump,

            boolean allowDrop,

            Predicate<Vec3> positionAllowed,

            List<RouteEdge> climbEdges,

            Set<RouteEdge> bannedEdges

    ) {

        if (!map.isWalkable(start)

                || !map.isWalkable(destination)

                || !positionAllowed.test(standingPosition(start))

                || !positionAllowed.test(
                standingPosition(destination)
        )) {

            return new MultiLayerResult(
                    false, List.of(), 0
            );
        }

        PriorityQueue<ReverseNode> open =
                new PriorityQueue<>(

                        Comparator.comparingDouble(
                                ReverseNode::cost
                        )
                );

        Map<BlockPos, Double> costs =
                new HashMap<>();

        Map<BlockPos, RouteEdge> nextEdges =
                new HashMap<>();

        Set<BlockPos> closed =
                new HashSet<>();

        /*
         * はしごの出口から入口を逆引きする。
         */
        Map<BlockPos, List<RouteEdge>> incomingClimbs =
                new HashMap<>();

        for (RouteEdge edge : climbEdges) {

            incomingClimbs.computeIfAbsent(

                    edge.to(),

                    key -> new ArrayList<>()

            ).add(edge);
        }

        costs.put(destination, 0.0D);

        open.add(
                new ReverseNode(destination, 0.0D)
        );

        int expanded = 0;

        /*
         * テスト段階の探索上限。
         */
        final int maxExpanded = 2500;

        while (!open.isEmpty()
                && expanded < maxExpanded) {

            ReverseNode current = open.poll();

            BlockPos position = current.position();

            if (!closed.add(position)) {

                continue;
            }

            expanded++;

            if (position.equals(start)) {

                return reconstructMultiLayerPath(

                        start,

                        destination,

                        nextEdges,

                        expanded
                );
            }

            StudentMovementLayer layer =
                    map.getAbsoluteLayer(
                            position.getY()
                    );

            if (layer == null) {

                continue;
            }

            /*
             * 1. 同一レイヤーの地続き移動。
             */
            for (int[] direction : DIRECTIONS) {

                int dx = direction[0];

                int dz = direction[1];

                BlockPos previous =
                        position.offset(dx, 0, dz);

                if (!canConnect(

                        layer,

                        previous.getX(),

                        previous.getZ(),

                        -dx,

                        -dz

                )) {

                    continue;
                }

                if (dx != 0 && dz != 0) {

                    if (!positionAllowed.test(

                            standingPosition(
                                    previous.offset(-dx, 0, 0)
                            )

                    ) || !positionAllowed.test(

                            standingPosition(
                                    previous.offset(0, 0, -dz)
                            )

                    )) {

                        continue;
                    }
                }

                boolean narrow =

                        !isOpenFooting(

                                layer,

                                previous.getX(),

                                previous.getZ()

                        ) || !isOpenFooting(

                                layer,

                                position.getX(),

                                position.getZ()
                        );

                double cost =
                        Math.hypot(dx, dz)

                                * (narrow ? 2.0D : 1.0D);

                RouteEdge edge = new RouteEdge(

                        previous,

                        position,

                        MoveType.WALK,

                        null,

                        cost
                );

                relaxReverseEdge(

                        edge,

                        current.cost(),

                        positionAllowed,

                        bannedEdges,

                        closed,

                        costs,

                        nextEdges,

                        open
                );
            }

            /*
             * 2. はしごによるレイヤー接続。
             */
            for (RouteEdge edge :

                    incomingClimbs.getOrDefault(

                            position,

                            List.of()
                    )) {

                relaxReverseEdge(

                        edge,

                        current.cost(),

                        positionAllowed,

                        bannedEdges,

                        closed,

                        costs,

                        nextEdges,

                        open
                );
            }

            /*
             * 3. 特殊移動。
             *
             * 広い平地の中央ではジャンプ探索を省略し、
             * 足場の端や段差付近で検討する。
             */
            if (allowJump

                    && !isOpenFooting(

                    layer,

                    position.getX(),

                    position.getZ()
            )) {

                var candidates =
                        transitionFinder.findReverseCandidates(

                                map,

                                position,

                                profile,

                                true,

                                allowDrop
                        );

                for (var candidate : candidates) {

                    if (candidate.type()

                            == StudentLayerTransitionFinder.Type.WALK) {

                        continue;
                    }

                    /*
                     * 今回は特殊な高低差移動を
                     * 自己投射で検証する。
                     *
                     * 単純落下専用Actionへの接続は後で追加。
                     */
                    if (candidate.heightDifference() < -1
                            && !allowDrop) {

                        continue;
                    }

                    RouteEdge edge = new RouteEdge(

                            candidate.from(),

                            candidate.to(),

                            MoveType.JUMP,

                            null,

                            candidate.score()
                    );

                    relaxReverseEdge(

                            edge,

                            current.cost(),

                            positionAllowed,

                            bannedEdges,

                            closed,

                            costs,

                            nextEdges,

                            open
                    );
                }
            }
        }

        return new MultiLayerResult(

                false,

                List.of(),

                expanded
        );
    }

    private void relaxReverseEdge(

            RouteEdge edge,

            double currentCost,

            Predicate<Vec3> positionAllowed,

            Set<RouteEdge> bannedEdges,

            Set<BlockPos> closed,

            Map<BlockPos, Double> costs,

            Map<BlockPos, RouteEdge> nextEdges,

            PriorityQueue<ReverseNode> open

    ) {

        BlockPos previous = edge.from();

        if (closed.contains(previous)

                || bannedEdges.contains(edge)

                || !positionAllowed.test(
                standingPosition(previous)
        )

                || !positionAllowed.test(
                standingPosition(edge.to())
        )) {

            return;
        }

        if (edge.climbBase() != null

                && !positionAllowed.test(
                edge.climbBase()
        )) {

            return;
        }

        double newCost =
                currentCost + edge.cost();

        if (newCost >= costs.getOrDefault(

                previous,

                Double.POSITIVE_INFINITY

        )) {

            return;
        }

        costs.put(previous, newCost);

        nextEdges.put(previous, edge);

        open.add(

                new ReverseNode(

                        previous,

                        newCost
                )
        );
    }

    private MultiLayerResult reconstructMultiLayerPath(

            BlockPos start,

            BlockPos destination,

            Map<BlockPos, RouteEdge> nextEdges,

            int expanded

    ) {

        List<RouteEdge> edges =
                new ArrayList<>();

        Set<BlockPos> visited =
                new HashSet<>();

        BlockPos current = start;

        while (!current.equals(destination)) {

            if (!visited.add(current)) {

                return new MultiLayerResult(
                        false, List.of(), expanded
                );
            }

            RouteEdge edge =
                    nextEdges.get(current);

            if (edge == null) {

                return new MultiLayerResult(
                        false, List.of(), expanded
                );
            }

            edges.add(edge);

            current = edge.to();
        }

        return new MultiLayerResult(

                true,

                edges,

                expanded
        );
    }
}