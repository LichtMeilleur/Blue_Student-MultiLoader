package com.licht_meilleur.blue_student.ai_archive.combat;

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

    /*
     * トランシーバーの指示を含む
     * 現在有効なAIモード。
     */
    public static StudentAiMode getEffectiveMode(
            IStudentEntity student
    ) {

        if (student instanceof AbstractStudentEntity se) {

            return se.getEffectiveAiMode();
        }

        return student.getAiMode();
    }

    /*
     * 現在有効な警備地点。
     */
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
     * オーナーの取得。
     */
    @Nullable
    public static Player getOwner(
            IStudentEntity student
    ) {

        if (student instanceof AbstractStudentEntity se) {

            return se.getOwnerPlayer();
        }

        return null;
    }

    /*
     * 戦闘可能な状態か確認する。
     */
    public static boolean canCombat(

            PathfinderMob mob,

            IStudentEntity student
    ) {

        if (!mob.isAlive() || mob.isRemoved()) {

            return false;
        }

        if (student instanceof AbstractStudentEntity se

                && se.isLifeLockedForGoal()) {

            return false;
        }

        StudentAiMode mode =
                getEffectiveMode(student);

        /*
         * 警備中はオーナーとの距離を
         * 戦闘制限に使用しない。
         */
        if (mode == StudentAiMode.SECURITY) {

            return true;
        }

        if (mode != StudentAiMode.FOLLOW) {

            return false;
        }

        Player owner = getOwner(student);

        if (owner == null

                || !owner.isAlive()

                || owner.isRemoved()

                || owner.level() != mob.level()) {

            return false;
        }

        return mob.distanceToSqr(owner)

                <= OWNER_COMBAT_RADIUS
                * OWNER_COMBAT_RADIUS;
    }

    /*
     * 敵が有効な戦闘範囲内に存在するか。
     */
    public static boolean isTargetInsideArea(

            IStudentEntity student,

            @Nullable LivingEntity target
    ) {

        if (target == null

                || !target.isAlive()

                || target.isRemoved()) {

            return false;
        }

        StudentAiMode mode =
                getEffectiveMode(student);

        if (mode == StudentAiMode.FOLLOW) {

            return true;
        }

        if (mode != StudentAiMode.SECURITY) {

            return false;
        }

        BlockPos guard =
                getGuardPosition(student);

        /*
         * 従来のai直下版との互換性を維持。
         */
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

        if (offset.lengthSqr() <= radius * radius) {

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
     * 飛行型生徒の移動速度補正。
     *
     * 高度は変更しない。
     */
    public static Vec3 clampMoveVelocity(

            PathfinderMob mob,

            IStudentEntity student,

            Vec3 velocity
    ) {

        Vec3 current = mob.position();

        Vec3 desired = current.add(velocity);

        Vec3 clamped =
                clampMovePosition(student, desired);

        Vec3 corrected =
                clamped.subtract(current);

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