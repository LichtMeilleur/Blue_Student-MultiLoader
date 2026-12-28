package com.licht_meilleur.blue_student.ai_archive.combat.hate;

import java.util.UUID;

public final class HateDebuff {

    public static final double MAX_LEVEL = 5.0D;

    public static final long ADD_DURATION = 100L;

    public static final long MAX_DURATION = 500L;

    public static final long DECAY_INTERVAL = 100L;

    public static final long HIT_INTERVAL = 10L;

    private final HateSource source;

    /*
     * 現在戦闘に参加しているEntity。
     *
     * 生徒の識別自体はStudentIdだが、
     * 死亡・復活した個体へのヘイト持ち越しを防ぐ。
     */
    private final UUID entityUuid;

    private double level;

    private long expireTime;

    private long nextDecayTime;

    private long lastHitTime;

    public HateDebuff(
            HateSource source,
            UUID entityUuid,
            long now
    ) {

        this.source = source;

        this.entityUuid = entityUuid;

        this.level = 0.0D;

        this.expireTime = now;

        this.nextDecayTime =
                now + DECAY_INTERVAL;

        this.lastHitTime =
                now - HIT_INTERVAL;
    }

    public boolean addHit(long now) {

        /*
         * 散弾や多段ヒット対策。
         */
        if (now - lastHitTime < HIT_INTERVAL) {

            return false;
        }

        tick(now);

        lastHitTime = now;

        level = Math.min(

                MAX_LEVEL,

                level + 1.0D
        );

        /*
         * 現在の残り時間に5秒加算。
         */
        expireTime = Math.min(

                now + MAX_DURATION,

                Math.max(now, expireTime)
                        + ADD_DURATION
        );

        /*
         * 攻撃を継続している間は
         * 自然減衰を延期する。
         */
        nextDecayTime =
                now + DECAY_INTERVAL;

        return true;
    }

    public void reduce(double amount) {

        level = Math.max(

                0.0D,

                level - amount
        );
    }

    public void tick(long now) {

        if (now >= expireTime) {

            level = 0.0D;

            return;
        }

        if (now >= nextDecayTime) {

            long count =

                    1L
                            + (now - nextDecayTime)
                            / DECAY_INTERVAL;

            reduce(count);

            nextDecayTime +=
                    count * DECAY_INTERVAL;
        }
    }

    public boolean isExpired(long now) {

        return level <= 0.0D

                || now >= expireTime;
    }

    public HateSource getSource() {

        return source;
    }

    public UUID getEntityUuid() {

        return entityUuid;
    }

    public double getLevel() {

        return level;
    }

    public int getDisplayLevel() {

        return (int) Math.ceil(level);
    }

    public long getRemainingTicks(long now) {

        return Math.max(

                0L,

                expireTime - now
        );
    }

    public long getLastHitTime() {

        return lastHitTime;
    }
}