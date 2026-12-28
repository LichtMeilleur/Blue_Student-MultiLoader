package com.licht_meilleur.blue_student.ai_archive.combat.weapon;

import com.licht_meilleur.blue_student.ai_archive.core.StudentPerception;
import com.licht_meilleur.blue_student.ai_archive.combat.tactical.StudentFireLaneSensor;
import com.licht_meilleur.blue_student.student.IStudentEntity;
import com.licht_meilleur.blue_student.weapon.WeaponSpec;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

public final class StudentWeaponExecutor {

    /*
     * 射撃地点へ到着してから
     * 照準を安定させる時間。
     */
    private static final int AIM_SETTLE_TICKS = 5;

    /*
     * 射撃要求を許可する身体の向きの誤差。
     *
     * 実際の発射直前にはAimGoal側でも確認する。
     */
    private static final double FIRE_YAW_TOLERANCE = 15.0D;

    private static final double MAX_FIRE_MOVEMENT_SPEED = 0.03D;

    private final PathfinderMob mob;

    private final IStudentEntity student;

    /*
     * 武器の次回射撃可能時刻。
     *
     * Brainの思考や行動が変化しても
     * 初期化しない。
     */
    private long nextFireTime;

    /*
     * 移動後の照準待機時刻。
     */
    private long fireReadyTime;

    public StudentWeaponExecutor(

            PathfinderMob mob,

            IStudentEntity student
    ) {

        this.mob = mob;

        this.student = student;
    }

    /*
     * 武器処理を毎tick実行する。
     *
     * 戻り値:
     * true  = 新しい射撃要求を生成した
     * false = 射撃要求を生成しなかった
     *
     * 実際の射撃成功はAimGoal側で管理する。
     */
    public boolean tick(

            StudentPerception perception,

            WeaponSpec spec,

            @Nullable LivingEntity target,

            boolean allowsFire,

            boolean moving
    ) {

        /*
         * 1. リロード。
         *
         * 移動中・逃走中でも許可する。
         */
        if (tickReload(perception, spec)) {

            return false;
        }

        /*
         * 2. 現在の行動による射撃許可。
         */
        if (!allowsFire) {

            return false;
        }

        /*
         * 3. 移動中の射撃禁止。
         */
        if (moving) {

            return false;
        }

        if (target == null || !target.isAlive()) {

            return false;
        }

        /*
         * 4. 移動停止後の慣性確認。
         */
        if (!isStationary()) {

            return false;
        }

        /*
         * 5. 敵が射程内にいるか。
         */
        if (!perception.canAttack()) {

            return false;
        }

        /*
         * 6. 銃口から敵までの射線確認。
         */
        if (!StudentFireLaneSensor.hasClearBlockLine(

                mob,

                target,

                spec
        )) {

            return false;
        }

        /*
         * 7. 味方の現在位置・進路予測。
         */
        if (StudentFireLaneSensor.isShotBlockedByAlly(

                mob,

                target,

                spec
        )) {

            return false;
        }

        /*
         * 8. AimGoalへ照準要求を送る。
         */
        student.requestLookTarget(

                target,

                50,

                2
        );

        long now = perception.gameTime();

        /*
         * 9. 移動停止後の照準時間。
         */
        if (now < fireReadyTime) {

            return false;
        }

        /*
         * 10. 身体の方向を確認。
         */
        if (!isFacingTargetForFire(target)) {

            return false;
        }

        /*
         * 11. 武器固有の射撃CD。
         */
        if (now < nextFireTime) {

            return false;
        }

        /*
         * 12. 未処理の射撃要求が残っている場合は
         * 新しい要求を追加しない。
         */
        if (student.hasQueuedFire()) {

            return false;
        }

        /*
         * 13. AimGoalへ射撃要求を送る。
         *
         * 射撃モーション終了を待たない。
         * 従来通り武器のCDで連続射撃する。
         */
        student.queueFire(target);

        nextFireTime =

                now + Math.max(

                        1,

                        spec.cooldownTicks
                );

        return true;
    }

    /*
     * リロード処理。
     *
     * trueの場合は、そのtickの
     * 射撃処理を終了する。
     */
    private boolean tickReload(

            StudentPerception perception,

            WeaponSpec spec
    ) {

        if (spec.infiniteAmmo) {

            return false;
        }

        /*
         * リロード継続。
         */
        if (student.isReloading()) {

            student.tickReload(spec);

            return true;
        }

        /*
         * 弾薬切れ。
         */
        if (student.getAmmoInMag() <= 0) {

            student.startReload(spec);

            return true;
        }

        /*
         * 射撃できない安全な状況での
         * 早めのリロード。
         */
        if (student.getAmmoInMag()
                <= spec.reloadStartAmmo

                && !perception.canAttack()

                && !perception.isUnderPressure()) {

            student.startReload(spec);

            return true;
        }

        return false;
    }

    /*
     * 水平方向の移動速度を確認。
     */
    private boolean isStationary() {

        Vec3 velocity =
                mob.getDeltaMovement();

        double horizontalSpeedSqr =

                velocity.x * velocity.x

                        + velocity.z * velocity.z;

        return horizontalSpeedSqr

                <= MAX_FIRE_MOVEMENT_SPEED
                * MAX_FIRE_MOVEMENT_SPEED;
    }

    /*
     * 身体が射撃対象を向いているか確認する。
     */
    private boolean isFacingTargetForFire(

            LivingEntity target
    ) {

        if (!target.isAlive()) {

            return false;
        }

        Vec3 direction =

                target.position()

                        .subtract(mob.position());

        double horizontalLengthSqr =

                direction.x * direction.x

                        + direction.z * direction.z;

        if (horizontalLengthSqr < 1.0E-6D) {

            return true;
        }

        float targetYaw =

                (float) (

                        Math.toDegrees(

                                Math.atan2(

                                        direction.z,

                                        direction.x
                                )
                        ) - 90.0D
                );

        double difference =

                Math.abs(

                        Mth.wrapDegrees(

                                targetYaw - mob.yBodyRot
                        )
                );

        return difference <= FIRE_YAW_TOLERANCE;
    }

    /*
     * 移動終了・ターゲット変更などで
     * 照準待機時間を設定する。
     *
     * 武器CDには影響しない。
     */
    public void beginAimSettle(long now) {

        fireReadyTime = now + AIM_SETTLE_TICKS;
    }

    public long getNextFireTime() {

        return nextFireTime;
    }

    public long getFireReadyTime() {

        return fireReadyTime;
    }

    public boolean isCooldownFinished(long now) {

        return now >= nextFireTime;
    }

    public boolean isAimReady(long now) {

        return now >= fireReadyTime;
    }

    public long getRemainingCooldown(long now) {

        return Math.max(

                0L,

                nextFireTime - now
        );
    }
}