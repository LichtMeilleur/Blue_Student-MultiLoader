package com.licht_meilleur.blue_student.ai_archive.combat.tactical;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.Supplier;

public final class StudentTargetLock {

    /*
     * 敵を見失っても記憶しておく時間。
     */
    private static final long LOST_TARGET_TICKS = 100L;

    @Nullable
    private UUID targetUuid;

    @Nullable
    private LivingEntity lockedTarget;

    @Nullable
    private Vec3 lastKnownPosition;

    private long lockedTime;

    private long lastSeenTime;

    @Nullable
    public LivingEntity resolve(
            PathfinderMob mob,
            Predicate<LivingEntity> validator,
            Supplier<LivingEntity> finder
    ) {

        long now = mob.level().getGameTime();

        /*
         * 現在のロックオン対象を優先。
         */
        if (isValid(mob, lockedTarget, validator)) {

            if (mob.hasLineOfSight(lockedTarget)) {

                lastSeenTime = now;

                lastKnownPosition =
                        lockedTarget.position();
            }

            if (now - lastSeenTime
                    <= LOST_TARGET_TICKS) {

                return lockedTarget;
            }
        }

        /*
         * 死亡・範囲外・長時間見失った場合。
         */
        LivingEntity previous = lockedTarget;

        clear();

        LivingEntity candidate = mob.getTarget();

        if (candidate == previous
                || !isValid(mob, candidate, validator)) {

            candidate = finder.get();
        }

        if (!isValid(mob, candidate, validator)) {

            return null;
        }

        /*
         * 一度見失った敵を、視認できないまま
         * 即座に再ロックオンしない。
         */
        if (candidate == previous
                && !mob.hasLineOfSight(candidate)) {

            return null;
        }

        lock(mob, candidate);

        return lockedTarget;
    }

    @Nullable
    public LivingEntity resolveVisible(

            PathfinderMob mob,

            Predicate<LivingEntity> validator,

            Supplier<LivingEntity> finder
    ) {

        /*
         * 現在の敵を視認できる間は維持する。
         */
        if (isValid(mob, lockedTarget, validator)

                && mob.getSensing()
                .hasLineOfSight(lockedTarget)) {

            lastSeenTime =
                    mob.level().getGameTime();

            lastKnownPosition =
                    lockedTarget.position();

            return lockedTarget;
        }

        /*
         * 視認できる別の敵を探す。
         */
        LivingEntity candidate =
                mob.getTarget();

        if (!isValid(mob, candidate, validator)

                || !mob.getSensing()
                .hasLineOfSight(candidate)) {

            candidate = finder.get();
        }

        /*
         * 未視認の敵はロックオンしない。
         */
        if (!isValid(mob, candidate, validator)

                || !mob.getSensing()
                .hasLineOfSight(candidate)) {

            clear();

            return null;
        }

        /*
         * 視認できた敵だけを記録する。
         */
        lock(mob, candidate);

        return lockedTarget;
    }

    public void lock(
            PathfinderMob mob,
            LivingEntity target
    ) {

        if (target == lockedTarget) {

            return;
        }

        long now = mob.level().getGameTime();

        targetUuid = target.getUUID();

        lockedTarget = target;

        lockedTime = now;

        lastSeenTime = now;

        lastKnownPosition =
                mob.hasLineOfSight(target)
                        ? target.position()
                        : null;
    }

    private boolean isValid(
            PathfinderMob mob,
            @Nullable LivingEntity entity,
            Predicate<LivingEntity> validator
    ) {

        return entity != null

                && entity.isAlive()

                && !entity.isRemoved()

                && entity.level() == mob.level()

                && validator.test(entity);
    }

    public void clear() {

        targetUuid = null;

        lockedTarget = null;

        lastKnownPosition = null;

        lockedTime = 0L;

        lastSeenTime = 0L;
    }

    @Nullable
    public LivingEntity getLockedTarget() {

        if (lockedTarget == null
                || !lockedTarget.isAlive()
                || lockedTarget.isRemoved()) {

            return null;
        }

        return lockedTarget;
    }

    @Nullable
    public UUID getTargetUuid() {

        return targetUuid;
    }

    @Nullable
    public Vec3 getLastKnownPosition() {

        return lastKnownPosition;
    }

    public long getLockedTime() {

        return lockedTime;
    }

    public long getLastSeenTime() {

        return lastSeenTime;
    }
}