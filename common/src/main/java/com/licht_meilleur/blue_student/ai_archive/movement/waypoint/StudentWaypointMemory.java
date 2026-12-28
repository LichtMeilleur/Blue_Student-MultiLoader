package com.licht_meilleur.blue_student.ai_archive.movement.waypoint;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public final class StudentWaypointMemory {

    private static final int VISITED_TICKS = 200;

    private static final int FAILED_TICKS = 300;

    private static final int MAX_ENTRIES = 128;

    /*
     * 追従用マーキング。
     */
    private static final int MARK_INTERVAL = 20;

    private static final int MAX_MARKERS = 128;

    private static final double MARK_DISTANCE = 2.0D;

    private final Map<BlockPos, Long> visited =
            new HashMap<>();

    private final Map<BlockPos, Long> failed =
            new HashMap<>();

    private final Deque<FollowMarker> followMarkers =
            new ArrayDeque<>();

    private long nextMarkerId = 1L;

    private long lastMarkerTime = Long.MIN_VALUE;

    @Nullable
    private Vec3 lastRecordedPosition;

    @Nullable
    private FollowMarker lastReachedMarker;

    /*
     * 独立したJavaファイルにはせず、
     * このクラス内でマーキング情報を定義。
     */
    public record FollowMarker(
            long id,
            Vec3 position,
            long recordedTime
    ) {
    }

    private static final int MAX_REACHED_POINTS = 10;

    private static final int MAX_FAILED_SEGMENTS = 32;

    /*
     * 一時的な障害による失敗は、
     * 30秒経過したら再検討できる。
     */
    private static final int SEGMENT_RETRY_TICKS = 600;

    public record ReachedPoint(

            Vec3 position,

            long reachedTime

    ) {
    }

    public record FailedSegment(

            BlockPos from,

            BlockPos to,

            String method

    ) {
    }

    private final Deque<ReachedPoint> reachedPoints =
            new ArrayDeque<>();

    private final Map<FailedSegment, Long> failedSegments =
            new LinkedHashMap<>();

    public void tick(long now) {

        visited.entrySet().removeIf(
                entry -> entry.getValue() <= now
        );

        failed.entrySet().removeIf(
                entry -> entry.getValue() <= now
        );

        /*
         * 追従用マーキングは時間経過では削除しない。
         */

        failedSegments.entrySet().removeIf(

                entry -> entry.getValue() <= now
        );
    }

    /*
     * プレイヤーの位置を記録する。
     *
     * force:
     * 高度変化や着地、登攀終了時などに使用。
     */
    public boolean recordFollowMarker(
            Vec3 position,
            long now,
            boolean force
    ) {

        if (followMarkers.size() >= MAX_MARKERS) {

            /*
             * 未到達のマーキングを勝手に削除しない。
             */
            return false;
        }

        if (lastRecordedPosition != null) {

            double distanceSqr =
                    position.distanceToSqr(
                            lastRecordedPosition
                    );

            /*
             * 同じ場所には追加しない。
             */
            if (distanceSqr < 0.01D) {

                return false;
            }

            if (!force) {

                if (now - lastMarkerTime
                        < MARK_INTERVAL) {

                    return false;
                }

                if (distanceSqr
                        < MARK_DISTANCE * MARK_DISTANCE) {

                    return false;
                }
            }
        }

        FollowMarker marker =
                new FollowMarker(
                        nextMarkerId++,
                        position,
                        now
                );

        followMarkers.addLast(marker);

        lastRecordedPosition = position;

        lastMarkerTime = now;

        return true;
    }

    /*
     * 次に向かうマーキング。
     */
    @Nullable
    public FollowMarker getNextFollowMarker() {

        return followMarkers.peekFirst();
    }

    @Nullable
    public FollowMarker getLatestFollowMarker() {

        return followMarkers.peekLast();
    }

    @Nullable
    public FollowMarker getLastReachedMarker() {

        return lastReachedMarker;
    }

    @Nullable
    public Vec3 getLastRecordedPosition() {

        return lastRecordedPosition;
    }

    public List<FollowMarker> getFollowMarkers() {

        return List.copyOf(followMarkers);
    }

    public int getFollowMarkerCount() {

        return followMarkers.size();
    }

    public boolean hasFollowMarkers() {

        return !followMarkers.isEmpty();
    }


    public void rememberReachedPoint(

            Vec3 position,

            long now

    ) {

        ReachedPoint last = reachedPoints.peekLast();

        /*
         * 同じ地点を連続して登録しない。
         */
        if (last != null

                && BlockPos.containing(last.position())
                .equals(BlockPos.containing(position))) {

            return;
        }

        reachedPoints.addLast(

                new ReachedPoint(position, now)
        );

        /*
         * 時間ではなく個数で管理する。
         */
        while (reachedPoints.size() > MAX_REACHED_POINTS) {

            reachedPoints.removeFirst();
        }
    }

    public boolean wasRecentlyReached(Vec3 position) {

        BlockPos target =
                BlockPos.containing(position);

        for (ReachedPoint point : reachedPoints) {

            if (BlockPos.containing(point.position())
                    .equals(target)) {

                return true;
            }
        }

        return false;
    }

    public List<ReachedPoint> getReachedPoints() {

        return List.copyOf(reachedPoints);
    }

    /*
     * 帰還候補は新しい順に取得する。
     */
    public List<ReachedPoint> getBacktrackCandidates() {

        List<ReachedPoint> candidates =
                new ArrayList<>(reachedPoints);

        Collections.reverse(candidates);

        return candidates;
    }

    public int getReachedPointCount() {

        return reachedPoints.size();
    }


    public void rememberFailedSegment(

            Vec3 from,

            Vec3 to,

            String method,

            long now

    ) {

        FailedSegment segment =
                new FailedSegment(

                        BlockPos.containing(from),

                        BlockPos.containing(to),

                        method
                );

        failedSegments.remove(segment);

        failedSegments.put(

                segment,

                now + SEGMENT_RETRY_TICKS
        );

        while (failedSegments.size() > MAX_FAILED_SEGMENTS) {

            var iterator =
                    failedSegments.keySet().iterator();

            if (!iterator.hasNext()) {

                break;
            }

            iterator.next();

            iterator.remove();
        }
    }

    public boolean isFailedSegment(

            Vec3 from,

            Vec3 to,

            String method,

            long now

    ) {

        FailedSegment segment =
                new FailedSegment(

                        BlockPos.containing(from),

                        BlockPos.containing(to),

                        method
                );

        Long expiry = failedSegments.get(segment);

        return expiry != null && expiry > now;
    }

    public int getFailedSegmentCount() {

        return failedSegments.size();
    }

    public void clearFailedSegments() {

        failedSegments.clear();
    }

    /*
     * 到達したマーキング以下をまとめて削除。
     *
     * P3に到達した場合：
     * P1、P2、P3を削除してP4以降を残す。
     */
    public int consumeFollowMarkersThrough(
            long reachedId
    ) {

        boolean exists = false;

        for (FollowMarker marker : followMarkers) {

            if (marker.id() == reachedId) {

                exists = true;

                break;
            }
        }

        if (!exists) {

            return 0;
        }

        int removed = 0;

        while (!followMarkers.isEmpty()) {

            FollowMarker marker =
                    followMarkers.removeFirst();

            lastReachedMarker = marker;

            removed++;

            if (marker.id() == reachedId) {

                break;
            }
        }

        return removed;
    }

    /*
     * 従来の訪問・失敗記憶。
     */
    public void rememberVisited(
            Vec3 position,
            long now
    ) {

        visited.put(
                BlockPos.containing(position),
                now + VISITED_TICKS
        );

        trim(visited);
    }

    public void rememberFailed(
            Vec3 position,
            long now
    ) {

        failed.put(
                BlockPos.containing(position),
                now + FAILED_TICKS
        );

        trim(failed);
    }

    public boolean isVisited(
            Vec3 position,
            long now
    ) {

        Long expiry = visited.get(
                BlockPos.containing(position)
        );

        return expiry != null && expiry > now;
    }

    public boolean isFailed(
            Vec3 position,
            long now
    ) {

        Long expiry = failed.get(
                BlockPos.containing(position)
        );

        return expiry != null && expiry > now;
    }

    public double getPenalty(
            Vec3 position,
            long now
    ) {

        double penalty = 0.0D;

        if (isVisited(position, now)) {

            penalty += 18.0D;
        }

        if (isFailed(position, now)) {

            penalty += 100.0D;
        }

        return penalty;
    }

    private void trim(Map<BlockPos, Long> map) {

        while (map.size() > MAX_ENTRIES) {

            BlockPos oldest = map.entrySet()
                    .stream()
                    .min(Map.Entry.comparingByValue())
                    .map(Map.Entry::getKey)
                    .orElse(null);

            if (oldest == null) {

                break;
            }

            map.remove(oldest);
        }
    }

    /*
     * マーキングを残して探索履歴だけ初期化する。
     */
    public void clearSearchHistory() {

        visited.clear();

        failed.clear();
    }

    /*
     * 追従用のマーキングだけ初期化する。
     */
    public void clearFollowMarkers() {

        followMarkers.clear();

        lastRecordedPosition = null;

        lastReachedMarker = null;

        lastMarkerTime = Long.MIN_VALUE;

        nextMarkerId = 1L;
    }



    /*
     * 移動要求の変更・終了時など。
     */
    public void clear() {

        clearSearchHistory();

        clearFollowMarkers();

        reachedPoints.clear();

        failedSegments.clear();
    }
}