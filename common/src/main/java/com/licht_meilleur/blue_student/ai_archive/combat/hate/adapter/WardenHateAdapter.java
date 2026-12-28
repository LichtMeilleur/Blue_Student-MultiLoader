package com.licht_meilleur.blue_student.ai_archive.combat.hate.adapter;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.warden.Warden;

public final class WardenHateAdapter
        implements HateTargetAdapter {

    @Override
    public boolean supports(Mob enemy) {

        return enemy instanceof Warden;
    }

    @Override
    public boolean canTarget(

            Mob enemy,

            LivingEntity target
    ) {

        if (!(enemy instanceof Warden warden)) {

            return false;
        }

        return target != null

                && target.isAlive()

                && target.level() == enemy.level()

                && warden.canTargetEntity(target);
    }

    @Override
    public boolean changeTarget(

            Mob enemy,

            LivingEntity target
    ) {

        if (!(enemy instanceof Warden warden)) {

            return false;
        }

        if (!canTarget(enemy, target)) {

            return false;
        }

        if (warden.getTarget() == target) {

            return true;
        }

        /*
         * ウォーデン固有の攻撃対象変更。
         */
        warden.setAttackTarget(target);

        return warden.getTarget() == target;
    }
}