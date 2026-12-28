package com.licht_meilleur.blue_student.ai_archive.coordination;

import com.licht_meilleur.blue_student.ai_archive.combat.hate.EnemyHateManager;
import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;
import com.licht_meilleur.blue_student.student.StudentId;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.EnumMap;
import java.util.Map;

public final class StudentAllySensor {

    private StudentAllySensor() {
    }

    public static final double SEARCH_RADIUS =
            32.0D;

    public record AllyInfo(

            StudentId studentId,

            AbstractStudentEntity entity,

            Vec3 position,

            float healthRatio,

            double hateLevel,

            boolean targeted,

            boolean fightingSameEnemy

    ) {
    }

    public static Map<StudentId, AllyInfo> scan(

            AbstractStudentEntity self,

            LivingEntity enemy
    ) {

        EnumMap<StudentId, AllyInfo> result =
                new EnumMap<>(StudentId.class);

        if (!(self.level()
                instanceof ServerLevel level)) {

            return result;
        }

        if (enemy == null
                || !enemy.isAlive()
                || enemy.level() != level) {

            return result;
        }

        var box =
                self.getBoundingBox()
                        .inflate(SEARCH_RADIUS);

        var allies =
                level.getEntitiesOfClass(

                        AbstractStudentEntity.class,

                        box,

                        entity ->

                                entity != self

                                        && entity.isAlive()

                                        && !entity.isLifeLockedForGoal()
                );

        for (AbstractStudentEntity ally : allies) {

            if (self.distanceToSqr(ally)

                    > SEARCH_RADIUS * SEARCH_RADIUS) {

                continue;
            }

            float healthRatio =

                    ally.getHealth()

                            / Math.max(
                            1.0F,
                            ally.getMaxHealth()
                    );

            double hate =

                    EnemyHateManager.getStudentHate(

                            enemy,

                            ally.getStudentId()
                    );

            boolean targeted =

                    enemy instanceof Mob mob

                            && mob.getTarget() == ally;

            boolean sameEnemy =

                    ally.getTarget() == enemy

                            || ally.getCombatTargetLock()
                            .getLockedTarget() == enemy;

            AllyInfo info = new AllyInfo(

                    ally.getStudentId(),

                    ally,

                    ally.position(),

                    healthRatio,

                    hate,

                    targeted,

                    sameEnemy
            );

            result.put(

                    ally.getStudentId(),

                    info
            );
        }

        return result;
    }
}