package com.licht_meilleur.blue_student.ai_archive.core;

import com.licht_meilleur.blue_student.ai_archive.combat.StudentCombatArea;
import com.licht_meilleur.blue_student.ai_archive.combat.prediction.EnemyIntentAnalyzer;
import com.licht_meilleur.blue_student.ai_archive.combat.prediction.EnemyIntentRead;
import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;
import com.licht_meilleur.blue_student.student.IStudentEntity;
import com.licht_meilleur.blue_student.student.StudentAiMode;
import com.licht_meilleur.blue_student.student.StudentForm;
import com.licht_meilleur.blue_student.student.StudentTacticalRole;
import com.licht_meilleur.blue_student.weapon.WeaponSpec;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.phys.Vec3;

public record StudentPerception(

        long gameTime,

        StudentForm form,

        StudentAiMode mode,

        StudentTacticalRole role,

        Vec3 position,

        LivingEntity target,

        double healthRatio,

        double distance,

        double weaponRange,

        double preferredMinRange,

        boolean targetVisible,

        boolean canAttack,

        boolean reloading,

        boolean needsReload,

        boolean lowAmmo,

        boolean recentlyHurt,

        boolean flying,

        boolean explosionDanger,

        EnemyIntentRead enemyIntent

) {

    public static StudentPerception capture(
            PathfinderMob mob,
            IStudentEntity student,
            LivingEntity target,
            WeaponSpec weapon
    ) {

        StudentForm form = StudentForm.NORMAL;

        if (student instanceof AbstractStudentEntity se) {
            form = se.getForm();
        }

        double healthRatio = mob.getHealth()
                / Math.max(
                1.0D,
                mob.getMaxHealth()
        );

        boolean validTarget =
                target != null
                        && target.isAlive()
                        && target.level() == mob.level();

        double distance = validTarget
                ? mob.distanceTo(target)
                : Double.POSITIVE_INFINITY;

        boolean visible = validTarget
                && mob.getSensing()
                .hasLineOfSight(target);

        EnemyIntentRead intent = visible

                ? EnemyIntentAnalyzer.analyze(
                mob,
                target
        )

                : new EnemyIntentRead();

        boolean needsReload =
                !weapon.infiniteAmmo
                        && student.getAmmoInMag() <= 0;

        boolean lowAmmo =
                !weapon.infiniteAmmo
                        && student.getAmmoInMag()
                        <= weapon.reloadStartAmmo;

        boolean explosionDanger =

                visible

                        && target instanceof Creeper

                        && distance <= 6.0D;

        return new StudentPerception(

                mob.level().getGameTime(),

                form,

                StudentCombatArea.getEffectiveMode(student),

                student.getStudentId().getTacticalRole(),

                mob.position(),

                visible ? target : null,

                healthRatio,

                visible
                        ? distance
                        : Double.POSITIVE_INFINITY,

                weapon.range,

                weapon.preferredMinRange,

                visible,

                visible && distance <= weapon.range,

                student.isReloading(),

                needsReload,

                lowAmmo,

                mob.hurtTime > 0,

                mob.isNoGravity(),

                explosionDanger,

                intent
        );
    }

    public boolean hasTarget() {

        return target != null
                && target.isAlive();
    }

    public boolean immediateDanger() {

        if (explosionDanger) {
            return true;
        }

        return distance <= 2.8D
                && enemyIntent.meleeThreat >= 0.65D
                && (
                enemyIntent.targetingSelf
                        || enemyIntent.closingIn
        );
    }

    public boolean isUnderPressure() {

        return recentlyHurt
                || immediateDanger()
                || (
                enemyIntent.targetingSelf
                        && enemyIntent.rangedThreat >= 0.60D
        );
    }
}