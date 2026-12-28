package com.licht_meilleur.blue_student.ai.movement.action;

import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;

import com.licht_meilleur.blue_student.ai_archive.movement.terrain.StudentTerrainUtil;
import com.licht_meilleur.blue_student.ai.terrain.jump.StudentJumpProfile;
import com.licht_meilleur.blue_student.ai.terrain.jump.StudentJumpSimulator;
import com.licht_meilleur.blue_student.ai.terrain.jump.StudentJumpTrajectory;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

public final class StudentSpawnExitAction {

    /*
     * タブレットの高さ。
     */
    private static final int TABLET_HEIGHT = 2;

    /*
     * 飛び出す水平距離。
     *
     * 近い足場を優先する。
     */
    private static final double[] EXIT_DISTANCES = {

            1.5D,

            2.0D,

            2.5D
    };

    /*
     * オーナー方向を基準とした探索角度。
     */
    private static final double[] EXIT_ANGLES = {

            0.0D,

            30.0D,

            -30.0D,

            60.0D,

            -60.0D,

            90.0D,

            -90.0D,

            135.0D,

            -135.0D,

            180.0D
    };

    /*
     * 軽く跳ねる程度に上昇速度を制限する。
     */
    private static final double MAX_EXIT_VERTICAL_SPEED =
            0.30D;

    private static final int MAX_ACTION_TICKS = 60;

    private static final int STABLE_TICKS = 3;

    /*
     * 召喚前に確定する移動計画。
     */
    public record Plan(

            BlockPos spawnPosition,

            StudentJumpTrajectory trajectory,

            float yaw

    ) {
    }

    private final AbstractStudentEntity student;

    @Nullable
    private Plan activePlan;

    private boolean launched;

    private boolean previousDiscardFriction;

    private boolean previousNoAi;

    private boolean previousNoGravity;

    private int actionTicks;

    private int stableTicks;

    public StudentSpawnExitAction(
            AbstractStudentEntity student
    ) {

        this.student = student;
    }

    /*
     * ========================================
     * 召喚演出の計画。
     * ========================================
     *
     * この処理では実体を移動させない。
     *
     * 召喚・呼び戻しの実行前に利用可能。
     */
    @Nullable
    public static Plan createPlan(

            AbstractStudentEntity student,

            BlockPos tabletPosition,

            ServerPlayer owner

    ) {

        /*
         * シミュレーション対象は
         * オーナーと同じディメンションであること。
         */
        if (student.level() != owner.level()) {

            return null;
        }

        BlockPos spawnPosition =
                tabletPosition.above(TABLET_HEIGHT);

        Vec3 start =
                StudentTerrainUtil.centerOf(
                        spawnPosition
                );

        /*
         * 出現位置そのものが安全か確認。
         */
        if (!StudentTerrainUtil.hasBodySpace(

                student,

                start

        )) {

            return null;
        }

        Vec3 ownerDirection = new Vec3(

                owner.getX() - start.x,

                0.0D,

                owner.getZ() - start.z
        );

        /*
         * オーナーがタブレットの真上にいる場合。
         */
        if (ownerDirection.lengthSqr() < 0.0001D) {

            Vec3 look = owner.getLookAngle();

            ownerDirection = new Vec3(

                    -look.x,

                    0.0D,

                    -look.z
            );
        }

        if (ownerDirection.lengthSqr() < 0.0001D) {

            ownerDirection =
                    new Vec3(0.0D, 0.0D, 1.0D);
        }

        ownerDirection =
                ownerDirection.normalize();

        StudentJumpProfile profile =
                StudentJumpProfile.capture(student);

        if (profile.gravity() <= 0.0D) {

            return null;
        }

        Plan best = null;

        double bestScore =
                Double.POSITIVE_INFINITY;

        /*
         * オーナー方向を中心として
         * 飛び出せる位置を探す。
         */
        for (double angle : EXIT_ANGLES) {

            Vec3 direction =
                    rotateHorizontal(
                            ownerDirection,
                            angle
                    );

            for (double distance : EXIT_DISTANCES) {

                double x =
                        start.x + direction.x * distance;

                double z =
                        start.z + direction.z * distance;

                /*
                 * タブレットの設置面を中心に、
                 * 上下1マスの着地候補を探す。
                 */
                for (int dy = -1; dy <= 1; dy++) {

                    BlockPos landingBlock =
                            BlockPos.containing(

                                    x,

                                    tabletPosition.getY() + dy,

                                    z
                            );

                    Vec3 landing =
                            StudentTerrainUtil.centerOf(
                                    landingBlock
                            );

                    double horizontal =
                            Math.hypot(

                                    landing.x - start.x,

                                    landing.z - start.z
                            );

                    if (horizontal < 1.0D
                            || horizontal > 3.0D) {

                        continue;
                    }

                    /*
                     * 身体全体が安全に立てること。
                     */
                    if (!StudentTerrainUtil
                            .isStableStandingPosition(

                                    student,

                                    landing

                            )) {

                        continue;
                    }

                    StudentJumpTrajectory trajectory =
                            calculateTrajectory(

                                    student,

                                    start,

                                    landing,

                                    profile
                            );

                    if (trajectory == null) {

                        continue;
                    }

                    /*
                     * 実際に予測された着地点も確認。
                     */
                    if (!StudentTerrainUtil
                            .isStableStandingPosition(

                                    student,

                                    trajectory.landingPosition()

                            )) {

                        continue;
                    }

                    /*
                     * 正面への短い飛び出しを優先。
                     */
                    double score =

                            Math.abs(angle) * 0.05D

                                    + horizontal * 0.8D

                                    + Math.abs(dy) * 0.5D

                                    + trajectory.getJumpHeight()
                                    * 2.0D

                                    + trajectory.flightTicks()
                                    * 0.03D;

                    if (score >= bestScore) {

                        continue;
                    }

                    float yaw =
                            calculateYaw(
                                    start,
                                    landing
                            );

                    bestScore = score;

                    best = new Plan(

                            spawnPosition,

                            trajectory,

                            yaw
                    );
                }
            }
        }

        return best;
    }

    /*
     * ========================================
     * 召喚用の短いジャンプ軌道を計算。
     * ========================================
     *
     * 通常のJumpPlannerとは異なり、
     * 出発地点が接地していなくても計算できる。
     */
    @Nullable
    private static StudentJumpTrajectory calculateTrajectory(

            AbstractStudentEntity student,

            Vec3 start,

            Vec3 target,

            StudentJumpProfile profile

    ) {

        Vec3 difference =
                target.subtract(start);

        double horizontalDistance =
                difference.horizontalDistance();

        if (horizontalDistance < 0.1D) {

            return null;
        }

        Vec3 direction = new Vec3(

                difference.x,

                0.0D,

                difference.z

        ).normalize();

        StudentJumpTrajectory best = null;

        double bestScore =
                Double.POSITIVE_INFINITY;

        for (int ticks = 6; ticks <= 24; ticks++) {

            double horizontalSpeed =
                    horizontalDistance / ticks;

            double verticalSpeed =

                    (difference.y - 0.06D) / ticks

                            + profile.gravity()

                            * (ticks - 1)

                            * 0.5D;

            /*
             * 大きく飛び上がらないよう制限。
             */
            if (verticalSpeed <= 0.0D

                    || verticalSpeed
                    > MAX_EXIT_VERTICAL_SPEED) {

                continue;
            }

            if (!profile.canLaunch(

                    horizontalSpeed,

                    verticalSpeed

            )) {

                continue;
            }

            double finalVerticalSpeed =

                    verticalSpeed

                            - profile.gravity()

                            * (ticks - 1);

            if (finalVerticalSpeed >= 0.0D) {

                continue;
            }

            Vec3 velocity = new Vec3(

                    direction.x * horizontalSpeed,

                    verticalSpeed,

                    direction.z * horizontalSpeed
            );

            StudentJumpTrajectory trajectory =
                    StudentJumpSimulator.simulate(

                            student,

                            start,

                            target,

                            velocity,

                            profile
                    );

            if (trajectory == null) {

                continue;
            }

            double score =

                    trajectory.getJumpHeight() * 2.0D

                            + trajectory.getLaunchSpeed()

                            + trajectory.flightTicks() * 0.05D

                            + trajectory.landingPosition()
                            .distanceTo(target) * 8.0D;

            if (score < bestScore) {

                bestScore = score;

                best = trajectory;
            }
        }

        return best;
    }

    /*
     * ========================================
     * 召喚演出開始。
     * ========================================
     */
    public boolean start(Plan plan) {

        if (isActive()

                || !student.isAlive()

                || student.level().isClientSide()) {

            return false;
        }

        /*
         * 計算した位置と実際の生成位置が
         * 一致していること。
         */
        if (student.position().distanceToSqr(

                plan.trajectory().startPosition()

        ) > 0.01D) {

            log("REJECTED invalid_spawn_position");

            return false;
        }

        /*
         * 実行する個体の身体でも再検証する。
         *
         * Callback復元時などに身体能力が
         * 異なっている可能性があるため。
         */
        StudentJumpProfile profile =
                StudentJumpProfile.capture(student);

        Vec3 initial =
                plan.trajectory().initialVelocity();

        if (!profile.canLaunch(

                initial.horizontalDistance(),

                initial.y

        )) {

            return false;
        }

        if (!StudentTerrainUtil.hasBodySpace(

                student,

                student.position()

        )) {

            return false;
        }

        StudentJumpTrajectory checked =
                StudentJumpSimulator.simulate(

                        student,

                        student.position(),

                        plan.trajectory().targetPosition(),

                        initial,

                        profile
                );

        if (checked == null

                || !StudentTerrainUtil
                .isStableStandingPosition(

                        student,

                        checked.landingPosition()

                )) {

            return false;
        }

        activePlan = new Plan(

                plan.spawnPosition(),

                checked,

                plan.yaw()
        );

        launched = false;

        actionTicks = 0;

        stableTicks = 0;

        previousDiscardFriction =
                student.shouldDiscardFriction();

        previousNoAi =
                student.isNoAi();

        previousNoGravity =
                student.isNoGravity();

        student.stopRiding();

        student.getNavigation().stop();

        student.getMoveControl().setWait();

        student.setTarget(null);

        student.setSpeed(0.0F);

        student.setDeltaMovement(Vec3.ZERO);

        /*
         * 演出中だけ通常Goalを停止。
         */
        student.setNoAi(true);

        student.setNoGravity(false);

        student.setDiscardFriction(true);

        student.setYRot(plan.yaw());

        student.setXRot(0.0F);

        student.setYHeadRot(plan.yaw());

        student.yBodyRot = plan.yaw();

        student.fallDistance = 0.0F;

        log(

                "START"

                        + " Position=" + student.position()

                        + " Landing="
                        + checked.landingPosition()

                        + " FlightTicks="
                        + checked.flightTicks()
        );

        return true;
    }

    /*
     * super.aiStep()の直後から呼び出す。
     */
    public void tick() {

        if (activePlan == null) {
            return;
        }

        actionTicks++;

        if (!student.isAlive()
                || student.isRemoved()) {

            stop();

            return;
        }

        student.getNavigation().stop();

        student.getMoveControl().setWait();

        student.setSpeed(0.0F);

        student.xxa = 0.0F;
        student.yya = 0.0F;
        student.zza = 0.0F;

        student.fallDistance = 0.0F;

        /*
         * 最初のtickで自己投射。
         */
        if (!launched) {

            launched = true;

            student.setDeltaMovement(
                    activePlan.trajectory()
                            .initialVelocity()
            );

            student.needsSync = true;

            log("LAUNCH");

            return;
        }

        /*
         * 着地確認。
         */
        if (student.onGround()
                && student.getDeltaMovement().y <= 0.0D) {

            if (!StudentTerrainUtil
                    .isStableStandingPosition(
                            student,
                            student.position()
                    )) {

                finish(false, "unstable_landing");

                return;
            }

            double distance =
                    student.position().distanceTo(
                            activePlan.trajectory()
                                    .landingPosition()
                    );

            if (distance > 0.45D) {

                finish(false, "unexpected_landing");

                return;
            }

            /*
             * 水平移動だけ停止する。
             *
             * 接地確認に必要な下方向の速度は
             * 完全に消さない。
             */
            haltHorizontalMovement();

            stableTicks++;

            if (stableTicks == 1) {

                log("LANDING_DETECTED"

                        + " Position=" + student.position()

                        + " Error=" + distance

                        + " Ticks=" + actionTicks
                );
            }

            if (stableTicks >= STABLE_TICKS) {

                finish(true, "landed");

                return;
            }

        } else {

            stableTicks = 0;
        }

        /*
         * 着地成功判定より後に
         * タイムアウトを確認する。
         */
        if (actionTicks >= MAX_ACTION_TICKS) {

            finish(false, "timeout");
        }
    }

    public boolean isActive() {

        return activePlan != null;
    }

    private void finish(
            boolean success,
            String reason
    ) {

        if (activePlan == null) {
            return;
        }

        double error =
                student.position().distanceTo(
                        activePlan.trajectory()
                                .landingPosition()
                );

        log(

                (success ? "SUCCESS " : "FAILED ")

                        + reason

                        + " Position=" + student.position()

                        + " Error=" + error

                        + " ExpectedFlightTicks="
                        + activePlan.trajectory().flightTicks()

                        + " ActualActionTicks=" + actionTicks

                        + " OnGround=" + student.onGround()
        );

        if (student.onGround()) {

            haltHorizontalMovement();
        }

        student.fallDistance = 0.0F;

        stop();

        student.needsSync = true;
    }

    public void stop() {

        if (activePlan == null) {
            return;
        }

        activePlan = null;

        launched = false;

        actionTicks = 0;

        stableTicks = 0;

        /*
         * 元の物理設定を復元。
         */
        student.setDiscardFriction(
                previousDiscardFriction
        );

        student.setNoGravity(
                previousNoGravity
        );

        student.getNavigation().stop();

        student.getMoveControl().setWait();

        student.setSpeed(0.0F);

        student.xxa = 0.0F;
        student.yya = 0.0F;
        student.zza = 0.0F;

        if (student.onGround()) {

            haltHorizontalMovement();
        }

        /*
         * 最後に通常AIを復帰させる。
         */
        student.setNoAi(
                previousNoAi
        );

        student.needsSync = true;
    }

    private static Vec3 rotateHorizontal(

            Vec3 direction,

            double degrees

    ) {

        double radians =
                Math.toRadians(degrees);

        double cos =
                Math.cos(radians);

        double sin =
                Math.sin(radians);

        return new Vec3(

                direction.x * cos
                        - direction.z * sin,

                0.0D,

                direction.x * sin
                        + direction.z * cos

        ).normalize();
    }

    private static float calculateYaw(

            Vec3 from,

            Vec3 to

    ) {

        double dx = to.x - from.x;

        double dz = to.z - from.z;

        return (float) (

                Math.toDegrees(
                        Math.atan2(dz, dx)
                ) - 90.0D
        );
    }

    private void haltHorizontalMovement() {

        Vec3 velocity =
                student.getDeltaMovement();

        /*
         * 接地中の微小な下向き速度を維持する。
         */
        student.setDeltaMovement(

                0.0D,

                Math.min(velocity.y, -0.01D),

                0.0D
        );
    }

    private void log(String message) {

        System.out.println(

                "[STUDENT-SPAWN-EXIT] "

                        + student.getName().getString()

                        + " "

                        + message
        );
    }
}