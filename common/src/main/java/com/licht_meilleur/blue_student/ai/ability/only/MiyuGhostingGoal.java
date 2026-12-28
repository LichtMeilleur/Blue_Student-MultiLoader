package com.licht_meilleur.blue_student.ai.ability.only;

import com.licht_meilleur.blue_student.entity.MiyuEntity;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;

public final class MiyuGhostingGoal extends Goal {

    private final MiyuEntity miyu;

    public MiyuGhostingGoal(
            MiyuEntity miyu
    ) {
        this.miyu = miyu;
        this.setFlags(
                EnumSet.noneOf(Flag.class)
        );
    }

    @Override
    public boolean canUse() {
        return miyu.canStartGhosting()
                && miyu.hasIncomingThreat();
    }

    @Override
    public boolean canContinueToUse() {
        return false;
    }

    @Override
    public void start() {
        miyu.startGhosting();
    }
}