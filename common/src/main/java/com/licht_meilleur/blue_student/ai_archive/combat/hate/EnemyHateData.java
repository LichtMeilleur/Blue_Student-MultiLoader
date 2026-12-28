package com.licht_meilleur.blue_student.ai_archive.combat.hate;

import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class EnemyHateData {

    /*
     * 別の攻撃者が攻撃した際の
     * 既存ヘイト減少量。
     */
    private static final double COMPETING_DECAY =
            0.5D;

    private final Map<HateSource, HateDebuff>
            debuffs = new HashMap<>();

    @Nullable
    private HateSource tauntSource;

    @Nullable
    private UUID tauntEntityUuid;

    private long tauntExpireTime;

    private long lastTargetSwitchTime =
            -1000L;

    public boolean addHit(

            HateSource source,

            UUID entityUuid,

            long now
    ) {

        tick(now);

        HateDebuff debuff =
                debuffs.get(source);

        /*
         * 生徒が死亡・復活して
         * Entity UUIDが変化した場合は新規扱い。
         */
        if (debuff == null
                || !debuff.getEntityUuid()
                .equals(entityUuid)) {

            debuff = new HateDebuff(

                    source,

                    entityUuid,

                    now
            );

            debuffs.put(
                    source,
                    debuff
            );
        }

        if (!debuff.addHit(now)) {

            return false;
        }

        /*
         * 自分へのヘイトを増やす一方で、
         * 他者へのヘイトを減らす。
         */
        for (var entry : debuffs.entrySet()) {

            if (entry.getKey().equals(source)) {

                continue;
            }

            entry.getValue()
                    .reduce(COMPETING_DECAY);
        }

        removeExpired(now);

        return true;
    }

    public void applyTaunt(

            HateSource source,

            UUID entityUuid,

            long now,

            int durationTicks
    ) {

        if (durationTicks <= 0) {

            return;
        }

        tauntSource = source;

        tauntEntityUuid = entityUuid;

        tauntExpireTime =
                now + durationTicks;
    }

    public void clearTaunt() {

        tauntSource = null;

        tauntEntityUuid = null;

        tauntExpireTime = 0L;
    }

    public boolean hasTaunt(long now) {

        return tauntSource != null

                && tauntEntityUuid != null

                && now < tauntExpireTime;
    }

    @Nullable
    public HateSource getTauntSource() {

        return tauntSource;
    }

    @Nullable
    public UUID getTauntEntityUuid() {

        return tauntEntityUuid;
    }

    public void tick(long now) {

        for (HateDebuff debuff : debuffs.values()) {

            debuff.tick(now);
        }

        removeExpired(now);

        if (tauntSource != null
                && now >= tauntExpireTime) {

            clearTaunt();
        }
    }

    private void removeExpired(long now) {

        debuffs.entrySet()
                .removeIf(
                        entry ->
                                entry.getValue()
                                        .isExpired(now)
                );
    }

    public void remove(HateSource source) {

        debuffs.remove(source);

        if (source.equals(tauntSource)) {

            clearTaunt();
        }
    }

    public double getHateLevel(
            @Nullable HateSource source
    ) {

        if (source == null) {

            return 0.0D;
        }

        HateDebuff debuff =
                debuffs.get(source);

        return debuff == null

                ? 0.0D

                : debuff.getLevel();
    }

    public Map<HateSource, HateDebuff>
    getDebuffsView() {

        return Map.copyOf(debuffs);
    }

    public boolean isEmpty(long now) {

        return debuffs.isEmpty()

                && !hasTaunt(now);
    }

    public long getLastTargetSwitchTime() {

        return lastTargetSwitchTime;
    }

    public void recordTargetSwitch(long now) {

        lastTargetSwitchTime = now;
    }
}