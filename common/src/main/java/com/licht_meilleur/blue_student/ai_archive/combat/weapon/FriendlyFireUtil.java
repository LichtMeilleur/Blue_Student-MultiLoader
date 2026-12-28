package com.licht_meilleur.blue_student.ai_archive.combat.weapon;

import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;
import com.licht_meilleur.blue_student.weapon.WeaponSpec;
import com.licht_meilleur.blue_student.weapon.WeaponSpecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public final class FriendlyFireUtil {

    private static final double LANE_PADDING = 0.55D;
    private static final double END_MARGIN = 0.65D;

    private FriendlyFireUtil() {
    }

    public static boolean isFriendly(
            Entity shooter,
            Entity candidate
    ) {
        if (!(shooter instanceof AbstractStudentEntity student)) {
            return false;
        }

        UUID owner = student.getOwnerUuid();
        if (owner == null) {
            return false;
        }

        if (candidate instanceof AbstractStudentEntity other) {
            return owner.equals(other.getOwnerUuid());
        }

        return candidate instanceof Player player
                && owner.equals(player.getUUID());
    }

    public static boolean hasFriendlyInLine(
            AbstractStudentEntity shooter,
            LivingEntity target,
            WeaponSpec spec
    ) {
        if (!(shooter.level() instanceof ServerLevel level)
                || target == null
                || !target.isAlive()) {
            return false;
        }

        Vec3 start = shooter.getMuzzlePosFor(spec);
        Vec3 end = clippedEnd(
                level,
                shooter,
                start,
                target.getEyePosition(),
                spec.range
        );

        AABB search = new AABB(start, end).inflate(1.25D);

        for (Entity candidate : level.getEntities(
                shooter,
                search,
                entity -> entity.isAlive()
                        && entity != target
                        && isFriendly(shooter, entity)
        )) {
            double radius = candidate.getBbWidth() * 0.5D
                    + LANE_PADDING;

            if (isInsideLane(
                    candidate.getBoundingBox().getCenter(),
                    start,
                    end,
                    radius
            )) {
                return true;
            }
        }

        return false;
    }

    public static @Nullable FireLane findLaneContaining(
            AbstractStudentEntity student
    ) {
        if (!(student.level() instanceof ServerLevel level)) {
            return null;
        }

        UUID owner = student.getOwnerUuid();
        if (owner == null) {
            return null;
        }

        AABB search = student.getBoundingBox().inflate(52.0D);

        for (AbstractStudentEntity shooter
                : level.getEntitiesOfClass(
                AbstractStudentEntity.class,
                search,
                other -> other != student
                        && other.isAlive()
                        && owner.equals(other.getOwnerUuid())
        )) {

            LivingEntity target = shooter.getTarget();
            if (target == null || !target.isAlive()) {
                continue;
            }

            WeaponSpec spec = WeaponSpecs.forStudent(
                    shooter.getStudentId()
            );
            Vec3 start = shooter.getMuzzlePosFor(spec);
            Vec3 end = clippedEnd(
                    level,
                    shooter,
                    start,
                    target.getEyePosition(),
                    spec.range
            );

            double radius = student.getBbWidth() * 0.5D
                    + LANE_PADDING;

            if (isInsideLane(
                    student.getBoundingBox().getCenter(),
                    start,
                    end,
                    radius
            )) {
                return new FireLane(shooter, start, end);
            }
        }

        return null;
    }

    private static Vec3 clippedEnd(
            ServerLevel level,
            Entity source,
            Vec3 start,
            Vec3 requestedEnd,
            double maxRange
    ) {
        Vec3 difference = requestedEnd.subtract(start);
        if (difference.lengthSqr() < 1.0E-8D) {
            return start;
        }

        Vec3 end = start.add(
                difference.normalize().scale(
                        Math.min(maxRange, difference.length())
                )
        );

        HitResult blockHit = level.clip(new ClipContext(
                start,
                end,
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                source
        ));

        return blockHit.getType() == HitResult.Type.MISS
                ? end
                : blockHit.getLocation();
    }

    private static boolean isInsideLane(
            Vec3 point,
            Vec3 start,
            Vec3 end,
            double radius
    ) {
        Vec3 segment = end.subtract(start);
        double lengthSquared = segment.lengthSqr();
        if (lengthSquared < 1.0E-8D) {
            return false;
        }

        double t = point.subtract(start).dot(segment)
                / lengthSquared;
        double length = Math.sqrt(lengthSquared);
        double margin = END_MARGIN / length;

        if (t <= margin || t >= 1.0D - margin) {
            return false;
        }

        Vec3 closest = start.add(segment.scale(t));
        return point.distanceToSqr(closest) <= radius * radius;
    }

    public record FireLane(
            AbstractStudentEntity shooter,
            Vec3 start,
            Vec3 end
    ) {
        public Vec3 horizontalDirection() {
            Vec3 direction = end.subtract(start);
            Vec3 horizontal = new Vec3(
                    direction.x,
                    0.0D,
                    direction.z
            );
            return horizontal.lengthSqr() < 1.0E-8D
                    ? Vec3.ZERO
                    : horizontal.normalize();
        }
    }
}