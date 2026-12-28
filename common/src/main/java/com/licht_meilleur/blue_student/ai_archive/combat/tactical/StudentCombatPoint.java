package com.licht_meilleur.blue_student.ai_archive.combat.tactical;

import net.minecraft.world.phys.Vec3;

public final class StudentCombatPoint {

    private final Vec3 position;

    private final long arrivalTime;

    private int attackCount;

    private float damageReceived;

    private boolean hasCover;

    public StudentCombatPoint(
            Vec3 position,
            long arrivalTime,
            boolean hasCover
    ) {
        this.position = position;
        this.arrivalTime = arrivalTime;
        this.hasCover = hasCover;
    }

    public void recordAttack() {
        attackCount++;
    }

    public void recordDamage(float damage) {

        if (damage > 0.0F) {
            damageReceived += damage;
        }
    }

    public long getStayTicks(long now) {
        return Math.max(0L, now - arrivalTime);
    }

    public boolean hasReceivedDamage() {
        return damageReceived > 0.0F;
    }

    public Vec3 getPosition() {
        return position;
    }

    public long getArrivalTime() {
        return arrivalTime;
    }

    public int getAttackCount() {
        return attackCount;
    }

    public float getDamageReceived() {
        return damageReceived;
    }

    public boolean hasCover() {
        return hasCover;
    }

    public void setHasCover(boolean hasCover) {
        this.hasCover = hasCover;
    }
}