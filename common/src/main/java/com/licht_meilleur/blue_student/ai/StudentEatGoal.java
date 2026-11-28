package com.licht_meilleur.blue_student.ai;

import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;
import com.licht_meilleur.blue_student.student.IStudentEntity;
import com.licht_meilleur.blue_student.student.StudentAiMode;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

import java.util.EnumSet;

public class StudentEatGoal extends Goal {

    public static final int DEFAULT_EAT_DURATION = 32;

    private final PathfinderMob mob;
    private final IStudentEntity student;

    private final float triggerHpRatio;
    private final double hostileRadius;

    private final int eatDurationTicks;
    private final int eatCooldownTicks;
    private final int healAmount;

    private int eatTicksLeft = 0;
    private int eatingSlot = -1;

    private long nextEatGameTime = 0L;

    private ItemStack expectedFood = ItemStack.EMPTY;

    private boolean completed = false;

    public StudentEatGoal(
            PathfinderMob mob,
            IStudentEntity student
    ) {
        this(
                mob,
                student,
                0.85F,
                10.0D,
                DEFAULT_EAT_DURATION,
                40,
                0
        );
    }

    public StudentEatGoal(
            PathfinderMob mob,
            IStudentEntity student,
            float triggerHpRatio,
            double hostileRadius,
            int eatDurationTicks,
            int eatCooldownTicks,
            int healAmount
    ) {
        this.mob = mob;
        this.student = student;
        this.triggerHpRatio = triggerHpRatio;
        this.hostileRadius = hostileRadius;
        this.eatDurationTicks = eatDurationTicks;
        this.eatCooldownTicks = eatCooldownTicks;
        this.healAmount = healAmount;

        this.setFlags(
                EnumSet.of(
                        Flag.MOVE,
                        Flag.LOOK
                )
        );
    }

    private boolean canEatSafely() {

        if (!(mob.level() instanceof ServerLevel)) {
            return false;
        }

        if (!(mob instanceof AbstractStudentEntity se)) {
            return false;
        }

        if (!mob.isAlive()
                || se.isLifeLockedForGoal()) {
            return false;
        }

        StudentAiMode mode =
                se.getEffectiveAiMode();

        if (mode != StudentAiMode.FOLLOW
                && mode != StudentAiMode.SECURITY) {
            return false;
        }

        if (mob.isPassenger()
                || mob.isInWater()
                || !mob.onGround()
                || mob.isNoGravity()) {
            return false;
        }

        LivingEntity target = mob.getTarget();

        if (target != null && target.isAlive()) {
            return false;
        }

        if (mob.hurtTime > 0) {
            return false;
        }

        if (hasHostileNearby()) {
            return false;
        }

        return mob.getHealth() < mob.getMaxHealth();
    }

    @Override
    public boolean canUse() {

        if (!(mob.level() instanceof ServerLevel level)) {
            return false;
        }

        if (level.getGameTime() < nextEatGameTime) {
            return false;
        }

        if (!canEatSafely()) {
            return false;
        }

        float max = mob.getMaxHealth();

        if (max <= 0.01F) {
            return false;
        }

        float ratio = mob.getHealth() / max;

        if (ratio >= triggerHpRatio) {
            return false;
        }

        eatingSlot = findFoodSlot();

        if (eatingSlot < 0) {
            return false;
        }

        expectedFood =
                getInvStack(eatingSlot).copy();

        return !expectedFood.isEmpty();
    }

    @Override
    public boolean canContinueToUse() {

        return !completed
                && eatTicksLeft > 0
                && canEatSafely()
                && isFoodStillAvailable();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {

        completed = false;

        eatTicksLeft = eatDurationTicks;

        stopMovement();

        if (mob instanceof AbstractStudentEntity se) {

            se.requestEatFromGoal();

            se.startEatingVisualFromGoal(
                    eatingSlot,
                    eatDurationTicks
            );
        }
    }

    @Override
    public void tick() {

        if (completed || eatTicksLeft <= 0) {
            return;
        }

        if (!canEatSafely()
                || !isFoodStillAvailable()) {

            eatTicksLeft = 0;

            return;
        }

        stopMovement();

        eatTicksLeft--;

        if (eatTicksLeft == 0) {

            completed = consumeAndHeal();
        }
    }

    @Override
    public void stop() {

        if (mob.level() instanceof ServerLevel level) {

            int cooldown = completed
                    ? eatCooldownTicks
                    : 20;

            nextEatGameTime =
                    level.getGameTime() + cooldown;
        }

        if (mob instanceof AbstractStudentEntity se) {

            se.startEatingVisualFromGoal(
                    -1,
                    0
            );
        }

        eatTicksLeft = 0;

        eatingSlot = -1;

        expectedFood = ItemStack.EMPTY;

        completed = false;
    }

    private void stopMovement() {

        mob.getNavigation().stop();

        mob.setDeltaMovement(
                0.0D,
                mob.getDeltaMovement().y,
                0.0D
        );
    }

    private boolean hasHostileNearby() {

        AABB box =
                mob.getBoundingBox()
                        .inflate(hostileRadius);

        double radiusSq =
                hostileRadius * hostileRadius;

        return !mob.level()
                .getEntitiesOfClass(
                        Monster.class,
                        box,
                        enemy ->
                                enemy.isAlive()
                                        && mob.distanceToSqr(enemy)
                                        <= radiusSq
                )
                .isEmpty();
    }

    private int findFoodSlot() {

        if (!(mob instanceof AbstractStudentEntity se)) {
            return -1;
        }

        float missingHealth =
                mob.getMaxHealth() - mob.getHealth();

        int bestSlot = -1;

        double bestScore =
                Double.NEGATIVE_INFINITY;

        for (int i = 0;
             i < se.getStudentInventory().getContainerSize();
             i++) {

            ItemStack stack =
                    se.getStudentInventory().getItem(i);

            if (!isValidFood(stack)) {
                continue;
            }

            float heal =
                    getHealAmount(stack);

            double useful =
                    Math.min(missingHealth, heal);

            double wasted =
                    Math.max(
                            0.0D,
                            heal - missingHealth
                    );

            double score =
                    useful - wasted * 0.5D;

            if (score > bestScore) {

                bestScore = score;
                bestSlot = i;
            }
        }

        return bestSlot;
    }

    private boolean isValidFood(ItemStack stack) {

        if (!(mob instanceof AbstractStudentEntity se)) {
            return false;
        }

        if (stack.isEmpty()) {
            return false;
        }

        FoodProperties food =
                stack.get(DataComponents.FOOD);

        if (food == null
                || food.nutrition() <= 0) {
            return false;
        }

        return !se.isBadFoodItemForGoal(stack);
    }

    private float getHealAmount(ItemStack stack) {

        /*
         * 固定回復量が指定されている場合は
         * 従来の仕様を使用する。
         */
        if (healAmount > 0) {
            return healAmount;
        }

        /*
         * 0の場合は栄養値に応じて回復。
         */
        FoodProperties food =
                stack.get(DataComponents.FOOD);

        if (food == null) {
            return 0.0F;
        }

        return food.nutrition();
    }

    private ItemStack getInvStack(int slot) {

        if (!(mob instanceof AbstractStudentEntity se)) {
            return ItemStack.EMPTY;
        }

        if (slot < 0
                || slot >= se.getStudentInventory()
                .getContainerSize()) {
            return ItemStack.EMPTY;
        }

        return se.getStudentInventory().getItem(slot);
    }

    private boolean isFoodStillAvailable() {

        ItemStack stack =
                getInvStack(eatingSlot);

        return isValidFood(stack)
                && !expectedFood.isEmpty()
                && ItemStack.isSameItemSameComponents(
                stack,
                expectedFood
        );
    }

    private boolean consumeAndHeal() {

        if (!(mob instanceof AbstractStudentEntity se)) {
            return false;
        }

        if (!isFoodStillAvailable()) {
            return false;
        }

        ItemStack stack =
                getInvStack(eatingSlot);

        float heal = getHealAmount(stack);

        if (heal <= 0.0F) {
            return false;
        }

        stack.shrink(1);

        if (stack.isEmpty()) {

            se.getStudentInventory().setItem(
                    eatingSlot,
                    ItemStack.EMPTY
            );
        }

        se.getStudentInventory().setChanged();

        se.heal(heal);

        return true;
    }

    /*
     * 旧コードとの互換性のため残す。
     * 現在はゲーム時間で管理するため不要。
     */
    public void tickCooldown() {
    }
}