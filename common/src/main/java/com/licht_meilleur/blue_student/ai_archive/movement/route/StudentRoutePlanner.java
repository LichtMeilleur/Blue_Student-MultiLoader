package com.licht_meilleur.blue_student.ai_archive.movement.route;

import com.licht_meilleur.blue_student.ai.movement.problem.*;
import com.licht_meilleur.blue_student.ai_archive.debug.StudentAiDebug;
import com.licht_meilleur.blue_student.ai_archive.movement.StudentMovementMemory;
import com.licht_meilleur.blue_student.ai_archive.movement.terrain.StudentTerrainUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Predicate;

/** 通常経路を優先し、必要時だけ複数の解法を連結する。 */
public final class StudentRoutePlanner {
    private static final int MAX_NORMAL_DROP = 1;
    private static final int MAX_EXPANDED = 48;
    private static final int MAX_DEPTH = 12;
    private static final double SEARCH_RADIUS = 10.0D;
    private static final double GOAL_CHANGE = 2.5D;

    private final StudentClimbRouteFinder climbRouteFinder = new StudentClimbRouteFinder();
    private final Deque<StudentMovementSolution> pending = new ArrayDeque<>();

    @Nullable private StudentMovementMemory movementMemory;
    @Nullable private Vec3 problemGoal;
    @Nullable private Vec3 expectedPosition;
    private boolean allowJump = true, allowClimb = true, allowDrop = true;

    public StudentRouteStep plan(PathfinderMob mob, Vec3 destination) {
        return plan(mob, destination, p -> true);
    }

    public StudentRouteStep plan(PathfinderMob mob, Vec3 destination,
                                 Predicate<Vec3> positionAllowed) {
        if (!mob.onGround()) return StudentRouteStep.blocked(mob.position(), "not_on_ground");

        // 確定済みの問題区間を継続する。毎回最終目標への距離だけで
        // 解法を選び直さない。実際の到着と次の解法を再検証する。
        if (keepsProblemRoute(destination) && expectedPosition != null
                && mob.position().distanceTo(expectedPosition) <= 0.8D
                && !pending.isEmpty()) {
            StudentRouteStep next = dispatch(mob, positionAllowed);
            if (next != null) return next;
            log("INVALIDATED reason=next_solution_not_valid");
        }
        clearProblemRoute();

        // 1. NORMAL: 通常Navigationが完全到達できるなら、特殊探索を行わない。
        Path path = null;
        if (mob.level().hasChunkAt(BlockPos.containing(destination))) {
            path = mob.getNavigation().createPath(BlockPos.containing(destination), 0);
        }

        boolean truncated = false;
        if (path != null) {
            int safeCount = safeNodeCount(mob, path);
            if (safeCount < path.getNodeCount()) {
                truncated = true;
                path.truncateNodes(safeCount);
            }
            if (!truncated && path.getNodeCount() > 0 && path.canReach() && pathAllowed(path, positionAllowed)
                    && !failed(mob, destination)) {
                return StudentRouteStep.navigate(destination, path, "normal_path");
            }
        }

        // 2. PROBLEM: 目的地方向にある解法を1個選ぶのではなく、
        // 局所空間で複数解法の接続を探索する。
        StudentMovementSolutions solutions = new StudentMovementSolutions(
                mob, positionAllowed, allowJump, allowClimb, allowDrop);
        List<StudentMovementSolution> route = StudentProblemSearch.search(
                mob.position(), destination,
                p -> filter(mob, solutions.candidates(p)),
                MAX_EXPANDED, MAX_DEPTH, SEARCH_RADIUS);
        if (!route.isEmpty()) {
            pending.addAll(route);
            problemGoal = destination;
            log("PLAN origin=" + mob.position() + " goal=" + destination
                    + " solutions=" + route.stream().map(s -> s.method().name()).toList()
                    + " end=" + route.get(route.size() - 1).end());
            StudentRouteStep first = dispatch(mob, positionAllowed);
            if (first != null) return first;
            clearProblemRoute();
        }

        // 3. 局所探索外の梯子へ向かう既存の経路探索を残す。
        if (allowClimb) {
            StudentRouteStep climb = climbRouteFinder.findRoute(
                    mob, destination, positionAllowed, movementMemory);
            if (climb != null) return climb;
        }

        // 4. 完全到達できない場合、安全な部分経路で認識範囲を進める。
        // 1ノードしかない場合でも、実際に端から足場中央へ移れる場合は候補。
        if (path != null && path.getNodeCount() > 0 && pathAllowed(path, positionAllowed)) {
            Node end = path.getEndNode();
            if (end != null) {
                Vec3 partial = nodePosition(end);
                double distance = mob.position().distanceTo(partial);
                double progress = mob.position().distanceTo(destination)
                        - partial.distanceTo(destination);
                if (!failed(mob, partial) && distance >= 0.35D && progress >= 0.2D) {
                    return StudentRouteStep.navigate(partial, path,
                            truncated ? "safe_partial_path" : "partial_path");
                }
            }
        }
        log("UNRESOLVED origin=" + mob.position() + " goal=" + destination);
        return StudentRouteStep.blocked(mob.position(), "problem_no_verified_local_route");
    }

    @Nullable
    private StudentRouteStep dispatch(PathfinderMob mob, Predicate<Vec3> allowed) {
        StudentMovementSolution planned = pending.peekFirst();
        if (planned == null || !allowed.test(planned.end()) || failed(mob, planned.end())) return null;

        // 仮想計算の始点と実際の始点は一致するとは限らない。
        // 次の行動は必ず実位置から計算し直す。
        StudentMovementSolutions live = new StudentMovementSolutions(
                mob, allowed, allowJump, allowClimb, allowDrop);
        StudentRouteStep step = null;
        StudentMovementSolution selected = null;

        if (planned.normal()) {
            if (!live.canWalk(mob.position(), planned.end())) return null;
            Path path = mob.getNavigation().createPath(BlockPos.containing(planned.end()), 0);
            if (path == null || !path.canReach() || path.getNodeCount() == 0
                    || path.getNodeCount() > 2
                    || safeNodeCount(mob, path) != path.getNodeCount() || !pathAllowed(path, allowed)
                    || path.getEndNode() == null
                    || nodePosition(path.getEndNode()).distanceTo(planned.end()) > 0.15D) {
                // 通常Navigationが短い中央寄せを作れない場合、
                // 既存の startPreparedStep に直接安全な足場を渡す。
                path = null;
            }
            step = new StudentRouteStep(StudentRouteAction.NAVIGATE,
                    planned.end(), path, null, "problem_walk");
            selected = planned;
        } else if (planned.method() == StudentMovementSolution.Method.JUMP
                || planned.method() == StudentMovementSolution.Method.JUMP_GRAB) {
            StudentMovementSolution rechecked = live.revalidateJump(planned);
            if (rechecked != null && !filter(mob, List.of(rechecked)).isEmpty()) {
                selected = rechecked;
                step = StudentRouteStep.terrain(rechecked.decision());
            }
        } else {
            for (StudentMovementSolution option : filter(mob, live.candidates(mob.position()))) {
                if (option.method() != planned.method()
                        || option.end().distanceTo(planned.end()) > 0.15D
                        || option.decision() == null) continue;
                // 同じ梯子入口を使う解法のみを再開。
                if (planned.decision() != null && planned.decision().actionStart() != null
                        && (option.decision().actionStart() == null
                        || option.decision().actionStart()
                                .distanceTo(planned.decision().actionStart()) > 0.15D)) continue;
                step = StudentRouteStep.terrain(option.decision());
                selected = option;
                break;
            }
        }

        if (step == null || selected == null) return null;
        pending.removeFirst();
        expectedPosition = step.destination();
        log("EXECUTE intent=" + selected.problem().intent()
                + " problem=" + selected.problem().kind()
                + " solution=" + selected.method()
                + " end=" + expectedPosition + " remaining=" + pending.size());
        return step;
    }

    private List<StudentMovementSolution> filter(PathfinderMob mob,
                                                  List<StudentMovementSolution> input) {
        if (movementMemory == null) return input;
        long now = mob.level().getGameTime();
        List<StudentMovementSolution> output = new ArrayList<>();
        for (StudentMovementSolution s : input) {
            if (failed(mob, s.end())) continue;
            if (s.decision() != null) {
                StudentRouteStep step = StudentRouteStep.terrain(s.decision());
                StudentMovementMemory.TerrainMemory history = movementMemory.getTerrainMemory(
                        s.start(), s.end(), step.action(), now);
                if (history != null && !history.success()) continue;
            }
            double penalty = Math.max(0.0D, movementMemory.getPositionPenalty(s.end(), now));
            output.add(new StudentMovementSolution(s.problem(), s.method(),
                    s.cost() + Math.min(5.0D, penalty), s.decision()));
        }
        return output;
    }

    public boolean keepsProblemRoute(Vec3 destination) {
        return problemGoal != null && problemGoal.distanceTo(destination) <= GOAL_CHANGE;
    }

    public void clearProblemRoute() {
        pending.clear();
        problemGoal = null;
        expectedPosition = null;
    }

    /** 問題区間の短い歩行経路を、実行時にも足場・衝突で検証する。 */
    public boolean isProblemWalkSafe(PathfinderMob mob, StudentRouteStep step,
                                     Predicate<Vec3> allowed) {
        if (!"problem_walk".equals(step.reason())) return false;
        return new StudentMovementSolutions(mob, allowed, false, false, false)
                .canWalk(mob.position(), step.destination());
    }

    public void setMovementMemory(StudentMovementMemory memory) {
        this.movementMemory = memory;
    }

    public void setTerrainPermissions(boolean jump, boolean climb, boolean drop) {
        if (jump != allowJump || climb != allowClimb || drop != allowDrop) clearProblemRoute();
        allowJump = jump;
        allowClimb = climb;
        allowDrop = drop;
    }

    private boolean failed(PathfinderMob mob, Vec3 position) {
        return movementMemory != null
                && movementMemory.isFailedPosition(position, mob.level().getGameTime());
    }

    private static Vec3 nodePosition(Node node) {
        return new Vec3(node.x + 0.5D, node.y, node.z + 0.5D);
    }

    private static boolean pathAllowed(Path path, Predicate<Vec3> allowed) {
        for (int i = 0; i < path.getNodeCount(); i++) {
            Vec3 p = nodePosition(path.getNode(i));
            if (!allowed.test(p)) return false;
            if (i > 0) {
                Vec3 previous = nodePosition(path.getNode(i - 1));
                int count = Math.max(1, (int) Math.ceil(p.distanceTo(previous) / 0.25D));
                for (int j = 1; j < count; j++)
                    if (!allowed.test(previous.add(p.subtract(previous).scale((double) j / count)))) return false;
            }
        }
        return true;
    }

    private static int safeNodeCount(PathfinderMob mob, Path path) {
        for (int i = 1; i < path.getNodeCount(); i++) {
            Node previous = path.getNode(i - 1);
            Node next = path.getNode(i);
            int dy = next.y - previous.y;
            if (dy < -MAX_NORMAL_DROP || dy > 1) return i;
            // 梯子があること自体ではなく、梯子で高さを変える区間を
            // 特殊移動に任せる。階段・ハーフブロックは通常経路のまま。
            if (dy != 0) {
                BlockPos a = BlockPos.containing(nodePosition(previous));
                BlockPos b = BlockPos.containing(nodePosition(next));
                if (!mob.level().hasChunkAt(a) || !mob.level().hasChunkAt(b)
                        || StudentTerrainUtil.isClimbable(mob.level(), a)
                        || StudentTerrainUtil.isClimbable(mob.level(), b)) return i;
            }
        }
        return path.getNodeCount();
    }

    private static void log(String message) {
        StudentAiDebug.log(StudentAiDebug.ROUTE, "[MOVEMENT-PROBLEM] " + message);
    }
}
