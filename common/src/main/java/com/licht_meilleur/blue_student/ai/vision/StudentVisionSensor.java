package com.licht_meilleur.blue_student.ai.vision;

import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

public final class StudentVisionSensor {

    /*
     * ========================================
     * 視覚認識の更新設定。
     * ========================================
     */

    /*
     * 移動中は5tickごと。
     * 停止中は20tickごと。
     */
    private static final int MOVING_INTERVAL = 5;

    private static final int IDLE_INTERVAL = 20;

    private static final int MIN_SCAN_INTERVAL = 3;

    /*
     * 前回の認識位置から2マス以上移動した場合、
     * 更新を早める。
     */
    private static final double RESCAN_DISTANCE = 2.0D;

    /*
     * 視線が30度以上変化した場合、
     * 更新を早める。
     */
    private static final double RESCAN_ANGLE_COS =
            Math.cos(Math.toRadians(30.0D));

    private static final double MOVING_THRESHOLD_SQ =
            0.02D * 0.02D;

    /*
     * デバッグログの間隔。
     */
    private static final int REPORT_INTERVAL = 100;

    private final StudentVisionProfile profile =
            StudentVisionProfile.normal();

    private final StudentVisionLayerScanner scanner =
            new StudentVisionLayerScanner();

    /*
     * 最新の視覚認識結果。
     *
     * 現段階では長期記憶を保持しない。
     */
    @Nullable
    private StudentVisionSnapshot latestSnapshot;

    @Nullable
    private ServerLevel lastLevel;

    @Nullable
    private Vec3 lastTickPosition;

    @Nullable
    private Vec3 lastScanPosition;

    @Nullable
    private Vec3 lastScanDirection;

    private long lastScanTime;

    private long nextReportTime;

    /*
     * ========================================
     * 視覚認識の更新。
     * ========================================
     */

    public void tick(AbstractStudentEntity student) {

        if (!(student.level() instanceof ServerLevel level)

                || !student.isAlive()

                || student.isRemoved()) {

            return;
        }

        /*
         * 召喚演出中や生命状態による行動制限中は
         * 視覚認識を行わない。
         */
        if (student.isLifeLockedForGoal()) {

            reset();

            return;
        }

        /*
         * 次元変更時は古い認識結果を破棄する。
         */
        if (lastLevel != level) {

            reset();

            lastLevel = level;
        }

        long now = level.getGameTime();

        Vec3 position = student.getEyePosition();

        Vec3 direction = getViewDirection(student);

        /*
         * 実際の座標変化から移動状態を判断。
         */
        boolean moving =

                lastTickPosition != null

                        && position.distanceToSqr(
                        lastTickPosition
                ) >= MOVING_THRESHOLD_SQ;

        lastTickPosition = position;

        /*
         * 初回認識。
         */
        if (latestSnapshot == null

                || lastScanPosition == null

                || lastScanDirection == null) {

            performScan(

                    student,

                    position,

                    direction,

                    now
            );

            return;
        }

        /*
         * 更新間隔。
         */
        long elapsed = now - lastScanTime;

        if (elapsed < MIN_SCAN_INTERVAL) {

            return;
        }

        int interval = moving

                ? MOVING_INTERVAL

                : IDLE_INTERVAL;

        /*
         * 前回認識した位置からの移動距離。
         */
        boolean distanceChanged =

                position.distanceToSqr(lastScanPosition)

                        >= RESCAN_DISTANCE
                        * RESCAN_DISTANCE;

        /*
         * 前回認識時からの視線方向の変化。
         */
        boolean directionChanged =

                direction.dot(lastScanDirection)

                        <= RESCAN_ANGLE_COS;

        if (elapsed >= interval

                || distanceChanged

                || directionChanged) {

            performScan(

                    student,

                    position,

                    direction,

                    now
            );
        }
    }

    /*
     * ========================================
     * 実際の視覚走査。
     * ========================================
     */

    private void performScan(

            AbstractStudentEntity student,

            Vec3 position,

            Vec3 direction,

            long now

    ) {

        latestSnapshot = scanner.scan(

                student,

                profile
        );

        lastScanPosition = position;

        lastScanDirection = direction;

        lastScanTime = now;

        /*
         * 毎回ログを出力すると大量になるため、
         * 一定間隔で認識状況を表示する。
         */
        if (now >= nextReportTime) {

            printReport(student, latestSnapshot);

            nextReportTime = now + REPORT_INTERVAL;
        }
    }

    /*
     * 頭の向きを使用する。
     *
     * 身体が向いている方向とは区別する。
     */
    private static Vec3 getViewDirection(

            AbstractStudentEntity student

    ) {

        double yaw = Math.toRadians(

                student.getYHeadRot()
        );

        double pitch = Math.toRadians(

                student.getXRot()
        );

        return new Vec3(

                -Math.sin(yaw) * Math.cos(pitch),

                -Math.sin(pitch),

                Math.cos(yaw) * Math.cos(pitch)

        ).normalize();
    }

    /*
     * ========================================
     * 認識状況の確認。
     * ========================================
     */

    private void printReport(

            AbstractStudentEntity student,

            StudentVisionSnapshot snapshot

    ) {

        System.out.println(

                "[STUDENT-VISION]"

                        + " Student="
                        + student.getName().getString()

                        + " Position="
                        + student.position()

                        + " Layers="
                        + snapshot.layers().size()

                        + " Rays="
                        + snapshot.rayCount()

                        + " ObservedBlocks="
                        + snapshot.observedBlockCount()

                        + " VoxelChecks="
                        + snapshot.voxelChecks()

                        + " ScanMs="
                        + snapshot.elapsedMillis()
        );

        /*
         * レイヤーごとの認識状況。
         *
         * Known:
         * 認識された方向区画数。
         *
         * Outgoing:
         * 次のレイヤーを認識可能な方向区画数。
         */
        StringBuilder message = new StringBuilder(

                "[VISION-LAYERS]"
        );

        for (StudentVisionLayer layer : snapshot.layers()) {

            message.append(" [")
                    .append(layer.depth())

                    .append(" Known=")
                    .append(layer.knownCount())

                    .append(" Outgoing=")
                    .append(layer.outgoingCount())

                    .append("]");
        }

        System.out.println(message);
    }

    /*
     * ========================================
     * 認識状態の初期化。
     * ========================================
     */

    public void reset() {

        latestSnapshot = null;

        lastLevel = null;

        lastTickPosition = null;

        lastScanPosition = null;

        lastScanDirection = null;

        lastScanTime = 0L;

        nextReportTime = 0L;
    }

    /*
     * 最新の視覚認識結果を取得する。
     */
    @Nullable
    public StudentVisionSnapshot getLatestSnapshot() {

        return latestSnapshot;
    }

    public StudentVisionProfile getProfile() {

        return profile;
    }
}