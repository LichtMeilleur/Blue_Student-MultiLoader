package com.licht_meilleur.blue_student.ai_archive.combat.hate.adapter;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

public final class DefaultHateAdapter
        implements HateTargetAdapter {

    @Override
    public boolean supports(Mob enemy) {

        /*
         * 初期実装ではバニラの敵を対象とする。
         *
         * MODボスは専用Adapterで追加する。
         */
        return enemy.getClass()
                .getName()
                .startsWith(
                        "net.minecraft."
                );
    }

    @Override
    public boolean canTarget(

            Mob enemy,

            LivingEntity target
    ) {

        return target != null

                && target.isAlive()

                && target.level() == enemy.level()

                && enemy.canAttack(target)

                && !enemy.isAlliedTo(target);
    }

    @Override
    public boolean changeTarget(

            Mob enemy,

            LivingEntity target
    ) {

        if (!canTarget(enemy, target)) {

            return false;
        }

        if (enemy.getTarget() == target) {

            return true;
        }

        enemy.setTarget(target);

        return enemy.getTarget() == target;
    }
}