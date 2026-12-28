package com.licht_meilleur.blue_student.ai_archive.simulation;

import com.licht_meilleur.blue_student.ai.terrain.jump.StudentJumpPlanner;
import com.licht_meilleur.blue_student.ai.terrain.jump.StudentJumpTrajectory;
import com.licht_meilleur.blue_student.ai_archive.vision.memory.StudentSpatialMemory;
import com.licht_meilleur.blue_student.ai.vision.spatial.StudentBlockFlags;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

import java.util.*;

public final class StudentMovementSimulation {

    /*
     * 探索範囲。
     */
    private static final int SEARCH_RADIUS = 16;

    private static final int VERTICAL_RANGE = 8;

    private static final int MAX_EXPANDED_NODES = 2048;

    private static final int NODES_PER_TICK = 32;

    private static final long TIME_BUDGET_NANOS =
            1_000_000L;

    private static final double MIN_IMPROVEMENT =
            0.35D;

    private static final double PREFERRED_DISTANCE =
            2.5D;

    /*
     * 現段階では前後左右への移動。
     *
     * 斜め移動は後から追加する。
     */
    private static final int[][] DIRECTIONS = {

            {1, 0},
            {-1, 0},
            {0, 1},
            {0, -1}
    };

    public enum Status {

        IDLE,

        SEARCHING,

        FOUND,

        WAITING,

        FAILED
    }

    public enum MoveType {

        WALK,

        STEP_UP,

        STEP_DOWN
    }

    /*
     * 仮想移動の区間。
     */
    public record SimulatedStep(

            Vec3 from,

            Vec3 to,

            MoveType type,

            @Nullable StudentJumpTrajectory trajectory

    ) {

        /*
         * 既存コードとの互換性を維持する。
         */
        public SimulatedStep(

                Vec3 from,

                Vec3 to,

                MoveType type

        ) {

            this(

                    from,

                    to,

                    type,

                    null
            );
        }

        public boolean hasTrajectory() {

            return trajectory != null;
        }
    }


    /*
     * 実行に失敗した移動区間の保持時間。
     *
     * 20TPSで15秒。
     */
    private static final int FAILED_SEGMENT_TICKS = 300;

    /*
     * 仮想ジャンプの着地点許容誤差。
     *
     * 実体側の到着判定に合わせる。
     */
    private static final double JUMP_LANDING_TOLERANCE =
            0.15D;

    /*
     * 移動区間の識別情報。
     *
     * 同じ足場でも開始位置と移動方法が
     * 異なれば別の区間として扱う。
     */
    private record MovementSegment(

            BlockPos from,

            BlockPos to,

            MoveType type

    ) {

        private static MovementSegment of(

                Vec3 from,

                Vec3 to,

                MoveType type

        ) {

            return new MovementSegment(

                    BlockPos.containing(
                            from.add(0.0D, 0.05D, 0.0D)
                    ),

                    BlockPos.containing(
                            to.add(0.0D, 0.05D, 0.0D)
                    ),

                    type
            );
        }
    }

    /*
     * 今回の探索で計算したジャンプ軌道。
     *
     * Optional.empty() は計算済みだが
     * 有効な軌道が存在しなかったことを示す。
     */
    private final Map<
            MovementSegment,
            Optional<StudentJumpTrajectory>
            > jumpCache = new HashMap<>();

    /*
     * 実体が失敗した移動区間。
     *
     * 再探索時にも保持する。
     */
    private final Map<MovementSegment, Long>
            failedSegments = new HashMap<>();

    @Nullable
    private Level failureMemoryLevel;

    /*
     * シミュレーション結果。
     */
    public record Result(

            Vec3 origin,

            Vec3 destination,

            List<SimulatedStep> steps,

            double originalDistance,

            double finalDistance,

            double originalScore,

            double finalScore,

            double totalDescent,

            int expandedNodes,

            boolean searchLimited

    ) {

        public Result {

            steps = List.copyOf(steps);
        }
    }

    /*
     * 探索中の仮想地点。
     *
     * Minecraft標準のNodeに近い役割。
     */
    private record SearchNode(

            BlockPos position,

            double cost,

            double totalDescent,

            @Nullable SearchNode parent,

            MoveType moveType

    ) {
    }

    private final PriorityQueue<SearchNode> openSet =
            new PriorityQueue<>(

                    Comparator.comparingDouble(
                            SearchNode::cost
                    )
            );

    private final Map<BlockPos, SearchNode> visited =
            new HashMap<>();

    @Nullable
    private StudentVirtualEntity body;

    @Nullable
    private StudentSpatialMemory memory;

    @Nullable
    private Vec3 ownerPosition;

    @Nullable
    private Vec3 origin;

    @Nullable
    private BlockPos originBlock;

    @Nullable
    private SearchNode bestNode;

    @Nullable
    private Result result;

    private double initialScore;

    private double bestScore;

    private double yWeight;

    private double xzWeight;

    private int expandedNodes;

    private Status status = Status.IDLE;

    /*
     * ========================================
     * シミュレーション開始。
     * ========================================
     */
    public boolean start(

            StudentVirtualEntity virtualBody,

            StudentSpatialMemory spatialMemory,

            Vec3 ownerPosition

    ) {

        reset();

        updateFailureMemory(virtualBody);

        this.body = virtualBody;

        this.memory = spatialMemory;

        this.ownerPosition = ownerPosition;

        this.origin = virtualBody.getOrigin();

        this.originBlock =
                BlockPos.containing(origin.add(
                        0.0D,
                        0.05D,
                        0.0D
                ));

        /*
         * 今回は地上からの移動だけを対象とする。
         */
        if (!virtualBody.isOnGround()) {

            status = Status.FAILED;

            return false;
        }

        /*
         * Y/XZ評価の重みは探索開始時に固定。
         *
         * 探索途中で重みが変わらないようにする。
         */
        calculateWeights();

        initialScore =
                calculatePositionScore(origin);

        bestScore = initialScore;

        /*
         * 中心座標の足場が有効か確認。
         */
        Vec3 startPosition =
                standingPosition(originBlock);

        boolean bodySpace =
                hasBodySpace(startPosition);

        boolean stableSupport =
                hasStableSupport(startPosition);

        boolean clearPath =
                hasClearPath(
                        origin,
                        startPosition
                );

        if (!bodySpace

                || !stableSupport

                || !clearPath) {

            status = Status.FAILED;

            log(

                    "INVALID_ORIGIN"

                            + " Position=" + origin

                            + " Start=" + startPosition

                            + " BodySpace=" + bodySpace

                            + " StableSupport=" + stableSupport

                            + " ClearPath=" + clearPath
            );

            return false;
        }

        SearchNode first = new SearchNode(

                originBlock,

                origin.distanceTo(startPosition),

                0.0D,

                null,

                MoveType.WALK
        );

        openSet.add(first);

        visited.put(originBlock, first);

        status = Status.SEARCHING;

        log("START"

                + " Origin=" + origin

                + " Owner=" + ownerPosition

                + " YWeight=" + yWeight

                + " XZWeight=" + xzWeight

                + " Score=" + initialScore);

        return true;
    }

    /*
     * ========================================
     * 仮想移動の先行計算。
     * ========================================
     *
     * 毎tick少しずつ探索する。
     */
    public void tick() {

        if (status != Status.SEARCHING) {

            return;
        }

        long started = System.nanoTime();

        int processed = 0;

        while (!openSet.isEmpty()

                && processed < NODES_PER_TICK

                && expandedNodes < MAX_EXPANDED_NODES) {

            /*
             * 時間上限はノード間で確認する。
             */
            if (processed > 0

                    && System.nanoTime() - started
                    >= TIME_BUDGET_NANOS) {

                break;
            }

            SearchNode current =
                    openSet.poll();

            /*
             * より安価な経路で更新された
             * 古いノードは無視する。
             */
            if (visited.get(current.position())
                    != current) {

                continue;
            }

            processed++;

            expandedNodes++;

            evaluateCandidate(current);

            expandNeighbors(current);
        }

        if (openSet.isEmpty()

                || expandedNodes >= MAX_EXPANDED_NODES) {

            finish();
        }
    }

    /*
     * ========================================
     * 周辺への仮想移動。
     * ========================================
     */
    private void expandNeighbors(
            SearchNode current
    ) {

        for (int[] direction : DIRECTIONS) {

            int dx = direction[0];

            int dz = direction[1];

            /*
             * 同じ高さへの歩行。
             */
            tryMove(

                    current,

                    current.position()
                            .offset(dx, 0, dz),

                    MoveType.WALK
            );

            /*
             * 1マス上への段差移動。
             */
            tryMove(

                    current,

                    current.position()
                            .offset(dx, 1, dz),

                    MoveType.STEP_UP
            );

            /*
             * 1マス下への段差移動。
             */
            tryMove(

                    current,

                    current.position()
                            .offset(dx, -1, dz),

                    MoveType.STEP_DOWN
            );
        }
    }

    private void tryMove(

            SearchNode from,

            BlockPos target,

            MoveType type

    ) {

        if (!isWithinSearchRange(target)) {

            return;
        }

        Vec3 fromPosition =
                standingPosition(from.position());

        Vec3 toPosition =
                standingPosition(target);

        if (!isSafeStandingPosition(toPosition)) {

            return;
        }

        if (!canTraverse(

                fromPosition,

                toPosition,

                type

        )) {

            return;
        }

        double descent =
                from.totalDescent();

        double deltaY =
                toPosition.y - fromPosition.y;

        if (deltaY < 0.0D) {

            descent += -deltaY;
        }

        /*
         * 移動方法ごとの基本コスト。
         */
        double movementCost = switch (type) {

            case WALK -> 1.0D;

            case STEP_UP -> 1.8D;

            case STEP_DOWN -> 1.4D;
        };

        /*
         * オーナーより低い場所へ
         * 不必要に下降する経路を減点する。
         *
         * 探索自体は禁止しない。
         */
        if (deltaY < 0.0D

                && toPosition.y < ownerPosition.y

                && toPosition.y < origin.y) {

            movementCost += 1.5D;
        }

        double cost =
                from.cost() + movementCost;

        SearchNode old =
                visited.get(target);

        if (old != null && old.cost() <= cost) {

            return;
        }

        SearchNode next = new SearchNode(

                target.immutable(),

                cost,

                descent,

                from,

                type
        );

        visited.put(next.position(), next);

        openSet.add(next);
    }

    /*
     * ========================================
     * 移動可能性。
     * ========================================
     */
    private boolean canTraverse(

            Vec3 from,

            Vec3 to,

            MoveType type

    ) {

        if (body == null) {

            return false;
        }

        /*
         * 実体が以前失敗した区間を除外。
         */
        if (isFailedSegment(

                from,

                to,

                type

        )) {

            return false;
        }

        /*
         * 通常歩行。
         */
        if (type == MoveType.WALK) {

            return hasClearPath(from, to)

                    && hasSafeWalkingSupport(from, to);
        }

        /*
         * 段差上昇。
         *
         * 身体能力だけではなく、
         * 実際のジャンプ軌道を計算する。
         */
        if (type == MoveType.STEP_UP) {

            double height = to.y - from.y;

            if (height <= 0.0D

                    || height > body.getProfile()
                    .getMaximumJumpHeight()) {

                return false;
            }

            return getJumpTrajectory(

                    from,

                    to

            ) != null;
        }

        /*
         * 段差下降。
         */
        if (type == MoveType.STEP_DOWN) {

            double dropHeight =
                    from.y - to.y;

            if (dropHeight <= 0.0D

                    || dropHeight >
                    body.getProfile().safeFallDistance()) {

                return false;
            }

            Vec3 aboveTarget =

                    new Vec3(

                            to.x,

                            from.y,

                            to.z
                    );

            /*
             * 足場から降りる空間があるか。
             */
            if (!hasClearPath(from, aboveTarget)

                    || !hasClearPath(aboveTarget, to)) {

                return false;
            }

            /*
             * 降りた後に元の足場へ戻れるか。
             *
             * 以前の方針を維持し、
             * 帰還可能な下降だけを採用する。
             */
            if (isFailedSegment(

                    to,

                    from,

                    MoveType.STEP_UP

            )) {

                return false;
            }

            return getJumpTrajectory(

                    to,

                    from

            ) != null;
        }

        return false;
    }

    /*
     * ========================================
     * 空間記憶から身体空間を確認。
     * ========================================
     *
     * 未認識のブロックは通行可能と判断しない。
     */
    private boolean hasBodySpace(Vec3 position) {

        AABB box =
                body.getBoundingBoxAt(position)
                        .deflate(0.0001D);

        BlockPos min = BlockPos.containing(

                box.minX,

                box.minY,

                box.minZ
        );

        BlockPos max = BlockPos.containing(

                box.maxX,

                box.maxY,

                box.maxZ
        );

        for (BlockPos pos :

                BlockPos.betweenClosed(min, max)) {

            short flags = memory.getFlags(pos);

            if (!StudentBlockFlags.isKnown(flags)) {

                return false;
            }

            if (StudentBlockFlags.isDangerous(flags)

                    || StudentBlockFlags.has(
                    flags,
                    StudentBlockFlags.FLUID
            )

                    || StudentBlockFlags.has(
                    flags,
                    StudentBlockFlags.SLOWING
            )

                    || StudentBlockFlags.has(
                    flags,
                    StudentBlockFlags.COLLIDABLE
            )) {

                return false;
            }
        }

        return true;
    }

    /*
     * 身体が途中の空間にも収まるか確認。
     */
    private boolean hasClearPath(

            Vec3 from,

            Vec3 to

    ) {

        Vec3 difference =
                to.subtract(from);

        int samples = Math.max(

                1,

                (int) Math.ceil(
                        difference.length() / 0.20D
                )
        );

        for (int i = 0; i <= samples; i++) {

            Vec3 sample =
                    from.add(

                            difference.scale(
                                    (double) i / samples
                            )
                    );

            if (!hasBodySpace(sample)) {

                return false;
            }
        }

        return true;
    }

    /*
     * ========================================
     * 安全な支持面。
     * ========================================
     */
    private boolean hasStableSupport(Vec3 position) {

        AABB box =
                body.getBoundingBoxAt(position);

        double[] xs = {

                box.minX + 0.025D,

                position.x,

                box.maxX - 0.025D
        };

        double[] zs = {

                box.minZ + 0.025D,

                position.z,

                box.maxZ - 0.025D
        };

        double supportY =
                box.minY - 0.025D;

        for (double x : xs) {

            for (double z : zs) {

                BlockPos floor =
                        BlockPos.containing(

                                x,

                                supportY,

                                z
                        );

                short flags =
                        memory.getFlags(floor);

                if (!StudentBlockFlags.isKnown(flags)

                        || StudentBlockFlags.isDangerous(flags)

                        || !StudentBlockFlags.has(
                        flags,
                        StudentBlockFlags.SUPPORT
                )

                        || !StudentBlockFlags.has(
                        flags,
                        StudentBlockFlags.COLLIDABLE
                )

                        || StudentBlockFlags.has(
                        flags,
                        StudentBlockFlags.PARTIAL_SHAPE
                )

                        || StudentBlockFlags.has(
                        flags,
                        StudentBlockFlags.CLIMBABLE
                )

                        || StudentBlockFlags.has(
                        flags,
                        StudentBlockFlags.FLUID
                )

                        || StudentBlockFlags.has(
                        flags,
                        StudentBlockFlags.SLOWING
                )) {

                    return false;
                }

                if (Math.abs(

                        box.minY

                                - (floor.getY() + 1.0D)

                ) > 0.05D) {

                    return false;
                }
            }
        }

        return true;
    }

    private boolean isSafeStandingPosition(
            Vec3 position
    ) {

        return hasBodySpace(position)

                && hasStableSupport(position);
    }

    private boolean hasSafeWalkingSupport(

            Vec3 from,

            Vec3 to

    ) {

        Vec3 offset = to.subtract(from);

        int samples = Math.max(

                1,

                (int) Math.ceil(
                        offset.length() / 0.2D
                )
        );

        for (int i = 0; i <= samples; i++) {

            Vec3 sample = from.add(

                    offset.scale(
                            (double) i / samples
                    )
            );

            if (!hasStableSupport(sample)) {

                return false;
            }
        }

        return true;
    }

    private boolean isWithinSearchRange(
            BlockPos target
    ) {

        int dx =
                target.getX() - originBlock.getX();

        int dy =
                target.getY() - originBlock.getY();

        int dz =
                target.getZ() - originBlock.getZ();

        return dx * dx + dz * dz

                <= SEARCH_RADIUS * SEARCH_RADIUS

                && Math.abs(dy) <= VERTICAL_RANGE;
    }

    /*
     * ========================================
     * オーナーへの接近評価。
     * ========================================
     */
    private void calculateWeights() {

        double horizontalDistance =
                Math.hypot(

                        origin.x - ownerPosition.x,

                        origin.z - ownerPosition.z
                );

        /*
         * 6マス以内はY優先。
         * 24マス以上はXZ優先。
         */
        double ratio = Math.max(

                0.0D,

                Math.min(

                        1.0D,

                        (horizontalDistance - 6.0D)
                                / 18.0D
                )
        );

        yWeight =
                4.0D - ratio * 3.0D;

        xzWeight =
                1.0D + ratio * 2.0D;
    }

    private double calculatePositionScore(
            Vec3 position
    ) {

        double horizontal =
                Math.hypot(

                        position.x - ownerPosition.x,

                        position.z - ownerPosition.z
                );

        double vertical =
                Math.abs(

                        position.y - ownerPosition.y
                );

        /*
         * 適正距離までは無理に縮めない。
         */
        double horizontalError =

                Math.max(

                        0.0D,

                        horizontal - PREFERRED_DISTANCE
                );

        return horizontalError * xzWeight

                + vertical * yWeight;
    }

    private void evaluateCandidate(
            SearchNode candidate
    ) {

        Vec3 position =
                standingPosition(candidate.position());

        double score =
                calculatePositionScore(position);

        /*
         * 不必要な低地への進入。
         */
        double unnecessaryDescent = Math.max(

                0.0D,

                Math.min(origin.y, ownerPosition.y)
                        - position.y
        );

        score += unnecessaryDescent * 2.0D;

        /*
         * 累積下降と経路コストも考慮する。
         *
         * ただし正しい迂回を禁止しないよう、
         * 小さな追加コストとする。
         */
        score += candidate.totalDescent() * 0.15D;

        score += candidate.cost() * 0.12D;

        if (score + MIN_IMPROVEMENT >= initialScore) {

            return;
        }

        if (score >= bestScore) {

            return;
        }

        bestScore = score;

        bestNode = candidate;
    }

    /*
     * ========================================
     * 最適経路の確定。
     * ========================================
     */
    private void finish() {

        boolean limited =

                expandedNodes >= MAX_EXPANDED_NODES

                        && !openSet.isEmpty();

        if (bestNode == null) {

            status = Status.WAITING;

            result = new Result(

                    origin,

                    origin,

                    List.of(),

                    origin.distanceTo(ownerPosition),

                    origin.distanceTo(ownerPosition),

                    initialScore,

                    initialScore,

                    0.0D,

                    expandedNodes,

                    limited
            );

            log("WAITING"

                    + " Reason=no_better_known_position"

                    + " Expanded=" + expandedNodes

                    + " Limited=" + limited);

            openSet.clear();

            return;
        }

        List<SimulatedStep> steps =
                reconstructSteps(bestNode);

        Vec3 destination =
                standingPosition(bestNode.position());

        result = new Result(

                origin,

                destination,

                steps,

                origin.distanceTo(ownerPosition),

                destination.distanceTo(ownerPosition),

                initialScore,

                bestScore,

                bestNode.totalDescent(),

                expandedNodes,

                limited
        );

        status = Status.FOUND;

        log("FOUND"

                + " Destination=" + destination

                + " Steps=" + steps.size()

                + " OriginalDistance="
                + result.originalDistance()

                + " FinalDistance="
                + result.finalDistance()

                + " OriginalScore=" + initialScore

                + " FinalScore=" + bestScore

                + " Descent="
                + bestNode.totalDescent()

                + " Expanded=" + expandedNodes

                + " Limited=" + limited);

        openSet.clear();
    }

    private List<SimulatedStep> reconstructSteps(

            SearchNode node

    ) {

        List<SimulatedStep> steps =
                new ArrayList<>();

        SearchNode current = node;

        while (current.parent() != null) {

            SearchNode parent =
                    current.parent();

            Vec3 from =

                    standingPosition(
                            parent.position()
                    );

            Vec3 to =

                    standingPosition(
                            current.position()
                    );

            MoveType type =
                    current.moveType();

            StudentJumpTrajectory trajectory = null;

            if (type == MoveType.STEP_UP) {

                trajectory = getJumpTrajectory(

                        from,

                        to
                );
            }

            steps.add(

                    new SimulatedStep(

                            from,

                            to,

                            type,

                            trajectory
                    )
            );

            current = parent;
        }

        Vec3 root =
                standingPosition(
                        current.position()
                );

        /*
         * 実体がブロック中央にいない場合。
         */
        if (origin.distanceToSqr(root) > 0.0001D) {

            steps.add(

                    new SimulatedStep(

                            origin,

                            root,

                            MoveType.WALK
                    )
            );
        }

        Collections.reverse(steps);

        return List.copyOf(steps);
    }

    private static Vec3 standingPosition(
            BlockPos position
    ) {

        return new Vec3(

                position.getX() + 0.5D,

                position.getY(),

                position.getZ() + 0.5D
        );
    }

    public Status getStatus() {

        return status;
    }

    @Nullable
    public Result getResult() {

        return result;
    }

    @Nullable
    public Vec3 getBestPosition() {

        if (bestNode != null) {

            return standingPosition(
                    bestNode.position()
            );
        }

        return origin;
    }

    public int getExpandedNodes() {

        return expandedNodes;
    }

    public void reset() {

        openSet.clear();

        visited.clear();

        /*
         * ジャンプ軌道は探索ごとに初期化。
         */
        jumpCache.clear();

        /*
         * failedSegmentsは消去しない。
         *
         * 実際の失敗経験を次の探索に利用する。
         */

        body = null;

        memory = null;

        ownerPosition = null;

        origin = null;

        originBlock = null;

        bestNode = null;

        result = null;

        initialScore = 0.0D;

        bestScore = 0.0D;

        expandedNodes = 0;

        status = Status.IDLE;
    }


    public void rememberFailedStep(

            SimulatedStep step,

            long now

    ) {

        MovementSegment segment =
                MovementSegment.of(

                        step.from(),

                        step.to(),

                        step.type()
                );

        failedSegments.put(

                segment,

                now + FAILED_SEGMENT_TICKS
        );

        log(

                "REMEMBER_FAILED_SEGMENT"

                        + " Type=" + step.type()

                        + " From=" + step.from()

                        + " To=" + step.to()

                        + " RetryAfter="
                        + FAILED_SEGMENT_TICKS
        );
    }

    private boolean isFailedSegment(

            Vec3 from,

            Vec3 to,

            MoveType type

    ) {

        if (body == null) {

            return false;
        }

        MovementSegment segment =
                MovementSegment.of(

                        from,

                        to,

                        type
                );

        Long expires =
                failedSegments.get(segment);

        if (expires == null) {

            return false;
        }

        long now =
                body.getSource()
                        .level()
                        .getGameTime();

        if (now >= expires) {

            failedSegments.remove(segment);

            return false;
        }

        return true;
    }

    private void updateFailureMemory(

            StudentVirtualEntity virtualBody

    ) {

        Level level =
                virtualBody.getSource().level();

        /*
         * ディメンションを移動した場合は
         * 以前の座標記憶を使用しない。
         */
        if (failureMemoryLevel != level) {

            failedSegments.clear();

            failureMemoryLevel = level;
        }

        long now = level.getGameTime();

        failedSegments.entrySet().removeIf(

                entry -> entry.getValue() <= now
        );
    }

    @Nullable
    private StudentJumpTrajectory getJumpTrajectory(

            Vec3 from,

            Vec3 to

    ) {

        if (body == null) {

            return null;
        }

        MovementSegment segment =
                MovementSegment.of(

                        from,

                        to,

                        MoveType.STEP_UP
                );

        Optional<StudentJumpTrajectory> cached =
                jumpCache.get(segment);

        if (cached != null) {

            return cached.orElse(null);
        }

        /*
         * 実体を移動させず、
         * 仮想座標からジャンプを計算する。
         */
        StudentJumpTrajectory trajectory =
                StudentJumpPlanner.plan(

                        body.getSource(),

                        from,

                        to
                );

        if (trajectory != null) {

            /*
             * 実体側で要求する着地精度を満たすか。
             */
            if (trajectory.landingPosition()
                    .distanceTo(to)
                    > JUMP_LANDING_TOLERANCE

                    || Math.abs(
                    trajectory.landingPosition().y
                            - to.y
            ) > 0.10D) {

                trajectory = null;
            }
        }

        /*
         * 物理的に飛べる場合でも、
         * 未認識空間を自由に通行できるとは
         * 判断しない。
         */
        if (trajectory != null

                && !isKnownJumpTrajectory(trajectory)) {

            trajectory = null;
        }

        jumpCache.put(

                segment,

                Optional.ofNullable(trajectory)
        );

        return trajectory;
    }

    private boolean isKnownJumpTrajectory(

            StudentJumpTrajectory trajectory

    ) {

        List<Vec3> points =
                trajectory.points();

        if (points.isEmpty()) {

            return false;
        }

        for (int i = 0; i < points.size(); i++) {

            Vec3 position =
                    points.get(i);

            if (!hasBodySpace(position)) {

                return false;
            }

            if (i > 0) {

                Vec3 previous =
                        points.get(i - 1);

                if (!hasClearPath(

                        previous,

                        position

                )) {

                    return false;
                }
            }
        }

        return isSafeStandingPosition(

                trajectory.landingPosition()
        );
    }

    private void log(String message) {

        System.out.println(

                "[VIRTUAL-STUDENT] " + message
        );
    }
}