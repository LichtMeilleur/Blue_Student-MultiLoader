package com.licht_meilleur.blue_student.ai.perception;

import com.licht_meilleur.blue_student.ai.StudentCombatArea;
import com.licht_meilleur.blue_student.ai.hate.EnemyHateManager;
import com.licht_meilleur.blue_student.student.IStudentEntity;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.RangedAttackMob;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class StudentThreatSensor {

    private static final double SCAN_RANGE = 32.0D;

    private static final long SCAN_INTERVAL = 5L;

    private long nextScanTime;

    private final List<Monster> nearbyEnemies =
            new ArrayList<>();

    public record ThreatRead(

            List<LivingEntity> visibleThreats,

            boolean targetedByEnemy,

            double nearestThreatDistance,

            boolean meleeThreat

    ) {

        public LivingEntity nearestThreat() {

            return visibleThreats.isEmpty()

                    ? null

                    : visibleThreats.getFirst();
        }
    }

    public ThreatRead read(

            PathfinderMob mob,

            IStudentEntity student
    ) {

        long now = mob.level().getGameTime();

        /*
         * 周囲の敵の検索は5tick間隔。
         */
        if (now >= nextScanTime) {

            nextScanTime = now + SCAN_INTERVAL;

            nearbyEnemies.clear();

            nearbyEnemies.addAll(

                    mob.level().getEntitiesOfClass(

                            Monster.class,

                            mob.getBoundingBox()
                                    .inflate(SCAN_RANGE),

                            enemy -> isValid(
                                    mob,
                                    enemy
                            )
                    )
            );
        }

        nearbyEnemies.removeIf(

                enemy -> !isValid(mob, enemy)
        );

        List<LivingEntity> visibleThreats =
                new ArrayList<>();

        /*
         * 敵視と視認状態は毎回確認する。
         */
        for (Monster enemy : nearbyEnemies) {

            if (!EnemyHateManager.isActuallyTargeted(

                    enemy,

                    mob
            )) {

                continue;
            }

            if (!mob.getSensing()
                    .hasLineOfSight(enemy)) {

                continue;
            }

            visibleThreats.add(enemy);
        }

        visibleThreats.sort(

                Comparator.comparingDouble(
                        mob::distanceToSqr
                )
        );

        /*
         * 近接主体の敵との距離を優先する。
         *
         * 遠距離攻撃Mobへの専用対応は
         * 後から追加する。
         */
        List<LivingEntity> meleeThreats =
                visibleThreats.stream()

                        .filter(this::isMeleeThreat)

                        .toList();

        List<LivingEntity> threats =

                meleeThreats.isEmpty()

                        ? visibleThreats

                        : meleeThreats;

        double nearestDistance =

                threats.isEmpty()

                        ? Double.POSITIVE_INFINITY

                        : mob.distanceTo(
                        threats.getFirst()
                );

        return new ThreatRead(

                List.copyOf(threats),

                !visibleThreats.isEmpty(),

                nearestDistance,

                !meleeThreats.isEmpty()
        );
    }

    private boolean isMeleeThreat(
            LivingEntity enemy
    ) {

        if (enemy instanceof Creeper) {

            return true;
        }

        /*
         * 暫定的な敵の分類。
         */
        return !(enemy instanceof RangedAttackMob);
    }

    private boolean isValid(

            PathfinderMob mob,

            LivingEntity enemy
    ) {

        return enemy.isAlive()

                && !enemy.isRemoved()

                && enemy.level() == mob.level()

                && !mob.isAlliedTo(enemy)

                && mob.distanceToSqr(enemy)

                <= SCAN_RANGE * SCAN_RANGE;
    }

    public void reset() {

        nearbyEnemies.clear();

        nextScanTime = 0L;
    }
}