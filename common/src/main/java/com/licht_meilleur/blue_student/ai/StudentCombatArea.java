package com.licht_meilleur.blue_student.ai;

import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;
import com.licht_meilleur.blue_student.student.IStudentEntity;
import com.licht_meilleur.blue_student.student.StudentAiMode;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public final class StudentCombatArea {

    public static final double OWNER_COMBAT_RADIUS = 22.0D;

    public static final double GUARD_MOVE_RADIUS = 16.0D;

    public static final double GUARD_TARGET_RADIUS = 22.0D;

    private StudentCombatArea() {
    }

    public static StudentAiMode getEffectiveMode(
            IStudentEntity student
    ) {
        if (student instanceof AbstractStudentEntity se) {
            return se.getEffectiveAiMode();
        }

        return student.getAiMode();
    }

    @Nullable
    public static BlockPos getGuardPosition(
            IStudentEntity student
    ) {
        if (student instanceof AbstractStudentEntity se) {
            return se.getEffectiveSecurityPos();
        }

        return student.getSecurityPos();
    }

    /*
     * 戦闘可能なAIモードか確認する。
     */
    public static boolean canCombat(
            PathfinderMob mob,
            IStudentEntity student
    ) {
        if (student instanceof AbstractStudentEntity se
                && se.isLifeLockedForGoal()) {
            return false;
        }

        StudentAiMode mode =
                getEffectiveMode(student);

        if (mode != StudentAiMode.FOLLOW
                && mode != StudentAiMode.SECURITY) {
            return false;
        }

        /*
         * SECURITY中はオーナーとの距離を
         * 戦闘制限に使用しない。
         */
        if (mode == StudentAiMode.SECURITY) {
            return true;
        }

        if (student instanceof AbstractStudentEntity se) {

            Player owner = se.getOwnerPlayer();

            if (owner == null
                    || !owner.isAlive()
                    || owner.level() != mob.level()) {
                return false;
            }

            return mob.distanceToSqr(owner)
                    <= OWNER_COMBAT_RADIUS
                    * OWNER_COMBAT_RADIUS;
        }

        return true;
    }

    /*
     * 敵が警備範囲内にいるか確認する。
     */
    public static boolean isTargetInsideArea(
            IStudentEntity student,
            LivingEntity target
    ) {
        if (target == null || !target.isAlive()) {
            return false;
        }

        if (getEffectiveMode(student)
                != StudentAiMode.SECURITY) {
            return true;
        }

        BlockPos guard =
                getGuardPosition(student);

        if (guard == null) {
            return true;
        }

        double dx = target.getX()
                - (guard.getX() + 0.5D);

        double dz = target.getZ()
                - (guard.getZ() + 0.5D);

        return dx * dx + dz * dz
                <= GUARD_TARGET_RADIUS
                * GUARD_TARGET_RADIUS;
    }

    /*
     * 移動先を警備範囲内へ補正する。
     *
     * 高度は変更しないため、
     * 飛行型生徒にも使用できる。
     */
    public static Vec3 clampMovePosition(
            IStudentEntity student,
            Vec3 desired
    ) {
        if (getEffectiveMode(student)
                != StudentAiMode.SECURITY) {
            return desired;
        }

        BlockPos guard =
                getGuardPosition(student);

        if (guard == null) {
            return desired;
        }

        Vec3 center =
                Vec3.atBottomCenterOf(guard);

        Vec3 offset = new Vec3(
                desired.x - center.x,
                0.0D,
                desired.z - center.z
        );

        double radius = GUARD_MOVE_RADIUS;

        if (offset.lengthSqr()
                <= radius * radius) {
            return desired;
        }

        Vec3 clamped = center.add(
                offset.normalize().scale(radius)
        );

        return new Vec3(
                clamped.x,
                desired.y,
                clamped.z
        );
    }

    /*
     * DeltaMovementを使用する飛行AI用。
     */
    public static Vec3 clampMoveVelocity(
            PathfinderMob mob,
            IStudentEntity student,
            Vec3 velocity
    ) {
        Vec3 current = mob.position();

        Vec3 desired = current.add(
                velocity
        );

        Vec3 clamped =
                clampMovePosition(
                        student,
                        desired
                );

        Vec3 corrected =
                clamped.subtract(current);

        /*
         * 範囲外にいる場合も急激に
         * 引き戻されないよう速度を制限する。
         */
        double originalSpeed =
                velocity.horizontalDistance();

        Vec3 horizontal = new Vec3(
                corrected.x,
                0.0D,
                corrected.z
        );

        if (horizontal.lengthSqr()
                > originalSpeed * originalSpeed) {

            horizontal = horizontal.normalize()
                    .scale(originalSpeed);
        }

        return new Vec3(
                horizontal.x,
                velocity.y,
                horizontal.z
        );
    }
}