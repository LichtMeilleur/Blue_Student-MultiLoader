package com.licht_meilleur.blue_student.ai_archive.combat.hate.adapter;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

public interface HateTargetAdapter {

    boolean supports(Mob enemy);

    boolean canTarget(

            Mob enemy,

            LivingEntity target
    );

    boolean changeTarget(

            Mob enemy,

            LivingEntity target
    );
}