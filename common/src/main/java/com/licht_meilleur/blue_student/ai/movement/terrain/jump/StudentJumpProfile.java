package com.licht_meilleur.blue_student.ai.movement.terrain.jump;

import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;

public record StudentJumpProfile(
        double jumpStrength,
        double movementSpeed,
        double gravity,
        double maxLaunchSpeed,
        double maxHorizontalSpeed,
        double maxVerticalSpeed,
        double safeFallDistance
) {

    /*
     * 自己投射時の共通能力倍率。
     * 地形ごとの個別設定は行わない。
     */
    private static final double LAUNCH_MULTIPLIER = 1.25D;

    private static final double HORIZONTAL_MULTIPLIER = 1.5D;

    public static StudentJumpProfile capture(PathfinderMob mob) {

        double jumpStrength =
                mob.getAttributeValue(Attributes.JUMP_STRENGTH)
                        + mob.getJumpBoostPower();

        double movementSpeed =
                mob.getAttributeValue(Attributes.MOVEMENT_SPEED);

        double gravity = mob.getGravity();

        double safeFallDistance =
                mob.getAttributeValue(
                        Attributes.SAFE_FALL_DISTANCE
                );

        return new StudentJumpProfile(
                jumpStrength,
                movementSpeed,
                gravity,
                jumpStrength * LAUNCH_MULTIPLIER,
                movementSpeed * HORIZONTAL_MULTIPLIER,
                jumpStrength,
                safeFallDistance
        );
    }

    /*
     * 身体能力の範囲内か。
     */
    public boolean canLaunch(
            double horizontalSpeed,
            double verticalSpeed
    ) {

        if (horizontalSpeed < 0.0D
                || verticalSpeed <= 0.0D) {

            return false;
        }

        if (horizontalSpeed > maxHorizontalSpeed
                || verticalSpeed > maxVerticalSpeed) {

            return false;
        }

        double totalSpeed = Math.hypot(
                horizontalSpeed,
                verticalSpeed
        );

        return totalSpeed <= maxLaunchSpeed;
    }

    /*
     * 最大垂直初速から到達可能高度を計算。
     */
    public double getMaximumJumpHeight() {

        if (gravity <= 0.0D) {
            return 0.0D;
        }

        double height = 0.0D;
        double velocity = maxVerticalSpeed;

        for (int i = 0; i < 40 && velocity > 0.0D; i++) {

            height += velocity;

            velocity -= gravity;
        }

        return height;
    }
}