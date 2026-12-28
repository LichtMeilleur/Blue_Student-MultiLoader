package com.licht_meilleur.blue_student.ai_archive.combat.tactical;

import com.licht_meilleur.blue_student.ai.movement.StudentMovementMode;
import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;
import com.licht_meilleur.blue_student.entity.HikariEntity;
import com.licht_meilleur.blue_student.entity.HinaEntity;
import com.licht_meilleur.blue_student.entity.NozomiEntity;
import com.licht_meilleur.blue_student.student.StudentForm;
import com.licht_meilleur.blue_student.weapon.WeaponSpec;
import com.licht_meilleur.blue_student.weapon.WeaponSpecs;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class StudentFireLaneSensor {

    private static final double WALK_PREDICTION = 1.0D;

    private static final double RUN_PREDICTION = 1.5D;

    private static final double SPRINT_PREDICTION = 2.5D;

    /*
     * 判定に少し余裕を持たせる。
     */
    private static final double SAFETY_MARGIN = 0.15D;

    /*
     * 周囲の射撃中の生徒を検索する範囲。
     */
    private static final double ALLY_SCAN_RANGE = 48.0D;

    private StudentFireLaneSensor() {
    }

    /*
     * 通常の地上戦闘かどうか。
     *
     * BR・飛行・列車スキルは
     * 今回の変更対象に含めない。
     */
    public static boolean isNormalGroundCombat(
            PathfinderMob mob
    ) {

        if (mob instanceof AbstractStudentEntity se
                && se.getForm() == StudentForm.BR) {

            return false;
        }

        if (mob instanceof HinaEntity hina
                && hina.isFlying()) {

            return false;
        }

        if (mob instanceof HikariEntity hikari
                && hikari.isGunTrainSkillActive()) {

            return false;
        }

        if (mob instanceof NozomiEntity nozomi
                && nozomi.isTrainSkillActive()) {

            return false;
        }

        return true;
    }

    /*
     * 生徒の現在位置と進行方向から
     * 仮想的な進路予測範囲を生成する。
     */
    public static AABB getPredictedBounds(
            AbstractStudentEntity student
    ) {

        AABB bounds =
                student.getBoundingBox()
                        .inflate(SAFETY_MARGIN);

        Vec3 direction =
                getMovementDirection(student);

        if (direction.lengthSqr() < 1.0E-6D) {

            return bounds;
        }

        StudentMovementMode mode =
                student.getCombatMovementMode();

        double predictionDistance =
                switch (mode) {

                    case SPRINT ->
                            SPRINT_PREDICTION;

                    case RUN ->
                            RUN_PREDICTION;

                    default ->
                            WALK_PREDICTION;
                };

        /*
         * 現在の当たり判定を
         * 移動予定方向へ拡張する。
         */
        return bounds.expandTowards(

                direction.scale(
                        predictionDistance
                )
        );
    }

    /*
     * 実際の移動方向を優先する。
     *
     * 移動開始直後など、まだ速度が
     * 発生していない場合は経路を参照。
     */
    private static Vec3 getMovementDirection(
            AbstractStudentEntity student
    ) {

        Vec3 velocity =
                student.getDeltaMovement();

        Vec3 horizontal =
                new Vec3(
                        velocity.x,
                        0.0D,
                        velocity.z
                );

        if (horizontal.lengthSqr()
                > 0.03D * 0.03D) {

            return horizontal.normalize();
        }

        if (student.getNavigation().isDone()) {

            return Vec3.ZERO;
        }

        Path path =
                student.getNavigation().getPath();

        if (path == null || path.isDone()) {

            return Vec3.ZERO;
        }

        int index =
                path.getNextNodeIndex();

        if (index >= path.getNodeCount()) {

            return Vec3.ZERO;
        }

        var node =
                path.getNodePos(index);

        Vec3 difference =
                new Vec3(

                        node.getX() + 0.5D
                                - student.getX(),

                        0.0D,

                        node.getZ() + 0.5D
                                - student.getZ()
                );

        if (difference.lengthSqr()
                < 1.0E-6D) {

            return Vec3.ZERO;
        }

        return difference.normalize();
    }

    /*
     * 武器の種類に応じて
     * 実際の発射位置を取得する。
     */
    private static Vec3 getShotOrigin(

            PathfinderMob shooter,

            WeaponSpec spec
    ) {

        if (shooter instanceof AbstractStudentEntity se) {

            if (spec.type == WeaponSpec.Type.HITSCAN

                    && spec.fxType
                    != WeaponSpec.FxType.SHOTGUN) {

                return se.getMuzzlePosApprox();
            }

            return se.getMuzzlePosFor(spec);
        }

        return shooter.getEyePosition();
    }

    /*
     * 銃口から敵までブロックに遮られず
     * 射撃できるか。
     */
    public static boolean hasClearBlockLine(

            PathfinderMob shooter,

            LivingEntity target,

            WeaponSpec spec
    ) {

        if (target == null

                || !target.isAlive()

                || target.level() != shooter.level()) {

            return false;
        }

        Vec3 start =
                getShotOrigin(shooter, spec);

        Vec3 end =
                target.getEyePosition();

        HitResult hit =
                shooter.level().clip(

                        new ClipContext(

                                start,

                                end,

                                ClipContext.Block.COLLIDER,

                                ClipContext.Fluid.NONE,

                                shooter
                        )
                );

        return hit.getType()
                == HitResult.Type.MISS;
    }

    /*
     * 自分の射線上に味方がいるか。
     *
     * 現在の位置だけでなく、
     * 味方の予測進路も確認する。
     */
    public static boolean isShotBlockedByAlly(

            PathfinderMob shooter,

            LivingEntity target,

            WeaponSpec spec
    ) {

        if (target == null || !target.isAlive()) {

            return false;
        }

        Vec3 start =
                getShotOrigin(shooter, spec);

        Vec3 end =
                target.getEyePosition();

        /*
         * 予測範囲が射線へ入ってくる可能性が
         * あるので、検索範囲を広げておく。
         */
        AABB searchBox =
                new AABB(start, end)
                        .inflate(
                                SPRINT_PREDICTION + 1.0D
                        );

        for (AbstractStudentEntity ally :

                shooter.level().getEntitiesOfClass(

                        AbstractStudentEntity.class,

                        searchBox,

                        entity ->
                                entity != shooter

                                        && entity != target

                                        && entity.isAlive()

                                        && !entity.isRemoved()

                                        && !entity.isLifeLockedForGoal()
                )) {

            AABB predicted =
                    getPredictedBounds(ally);

            if (intersectsLine(
                    predicted,
                    start,
                    end
            )) {

                return true;
            }
        }

        return false;
    }

    /*
     * 自分が他の生徒の射線を
     * 遮っていないか確認する。
     */
    public static boolean isInsideAllyFireLane(
            PathfinderMob self
    ) {

        AABB searchBox =
                self.getBoundingBox()
                        .inflate(ALLY_SCAN_RANGE);

        AABB selfBounds =
                self.getBoundingBox()
                        .inflate(SAFETY_MARGIN);

        for (AbstractStudentEntity ally :

                self.level().getEntitiesOfClass(

                        AbstractStudentEntity.class,

                        searchBox,

                        entity ->
                                entity != self

                                        && entity.isAlive()

                                        && !entity.isLifeLockedForGoal()
                )) {

            if (!isNormalGroundCombat(ally)) {

                continue;
            }

            /*
             * 逃走中・移動中・回避中・リロード中は
             * 現在射撃しようとしていない。
             */
            if (ally.isSprintEscaping()

                    || ally.isEvading()

                    || ally.isReloading()

                    || !ally.getNavigation().isDone()) {

                continue;
            }

            Vec3 velocity =
                    ally.getDeltaMovement();

            if (velocity.x * velocity.x

                    + velocity.z * velocity.z

                    > 0.03D * 0.03D) {

                continue;
            }

            LivingEntity target =
                    ally.getTarget();

            if (target == null

                    || target == self

                    || !target.isAlive()

                    || !ally.getSensing()
                    .hasLineOfSight(target)) {

                continue;
            }

            WeaponSpec spec =
                    WeaponSpecs.forStudent(
                            ally.getStudentId()
                    );

            if (ally.distanceToSqr(target)
                    > spec.range * spec.range) {

                continue;
            }

            if (!spec.infiniteAmmo
                    && ally.getAmmoInMag() <= 0) {

                continue;
            }

            if (!hasClearBlockLine(
                    ally,
                    target,
                    spec
            )) {

                continue;
            }

            Vec3 start =
                    getShotOrigin(ally, spec);

            Vec3 end =
                    target.getEyePosition();

            if (intersectsLine(

                    selfBounds,

                    start,

                    end
            )) {

                return true;
            }
        }

        return false;
    }

    /*
     * 仮想的な当たり判定と射線の交差。
     */
    private static boolean intersectsLine(

            AABB bounds,

            Vec3 start,

            Vec3 end
    ) {

        return bounds.contains(start)

                || bounds.contains(end)

                || bounds.clip(start, end)
                .isPresent();
    }
}