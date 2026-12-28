package com.licht_meilleur.blue_student.entity;

import com.geckolib.animation.RawAnimation;
import com.licht_meilleur.blue_student.ai.ability.only.MiyuGhostingGoal;
import com.licht_meilleur.blue_student.ai.goal.*;
import com.licht_meilleur.blue_student.ai.goal.legacy.*;
import com.licht_meilleur.blue_student.bed.BedLinkManager;
import com.licht_meilleur.blue_student.student.StudentId;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.UUID;

public class MiyuEntity extends AbstractStudentEntity {

    private static final int MIYU_DATA_VERSION = 1;

    private static final EntityDataAccessor<Integer> AI_MODE =
            SynchedEntityData.defineId(
                    MiyuEntity.class,
                    EntityDataSerializers.INT
            );

    private static final EntityDataAccessor<Integer> GHOSTING_TRIGGER =
            SynchedEntityData.defineId(
                    MiyuEntity.class,
                    EntityDataSerializers.INT
            );

    private static final EntityDataAccessor<Boolean> GHOSTING_ACTIVE =
            SynchedEntityData.defineId(
                    MiyuEntity.class,
                    EntityDataSerializers.BOOLEAN
            );

    public static final String ANIM_GHOSTING =
            "animation.model.ghosting";

    private static final RawAnimation GHOSTING =
            RawAnimation.begin()
                    .thenPlay(ANIM_GHOSTING);

    private static final int GHOSTING_ANIMATION_TICKS = 20;
    private static final int GHOSTING_TIME_TICKS = 240;
    private static final int GHOSTING_COOLDOWN_TICKS = 600;
    private static final double TARGET_CLEAR_RANGE = 48.0D;

    private int ghostingTicks;
    private int ghostingCooldownTicks;

    private int clientGhostingAnimationTicks;
    private int lastGhostingTrigger;

    public MiyuEntity(
            EntityType<? extends AbstractStudentEntity> type,
            Level level
    ) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(
            SynchedEntityData.Builder builder
    ) {
        super.defineSynchedData(builder);
        builder.define(GHOSTING_TRIGGER, 0);
        builder.define(GHOSTING_ACTIVE, false);
    }

    @Override
    public StudentId getStudentId() {
        return StudentId.MIYU;
    }

    @Override
    protected EntityDataAccessor<Integer>
    getAiModeTrackedData() {
        return AI_MODE;
    }

    @Override
    protected InteractionResult mobInteract(
            Player player,
            InteractionHand hand
    ) {
        if (this.level().isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        UUID owner = getOwnerUuid();

        if (owner == null) {
            setOwnerUuid(player.getUUID());
            owner = player.getUUID();
        }

        if (!player.getUUID().equals(owner)) {
            return InteractionResult.CONSUME;
        }

        ItemStack inHand =
                player.getItemInHand(hand);

        if (player.isShiftKeyDown()
                && inHand.isEmpty()) {

            BedLinkManager.setLinking(
                    player.getUUID(),
                    StudentId.MIYU
            );

            player.sendSystemMessage(
                    Component.translatable(
                            "msg.blue_student.link_mode",
                            "miyu"
                    )
            );

            return InteractionResult.CONSUME;
        }

        return super.mobInteract(player, hand);
    }

    @Override
    protected void registerGoals() {

        int priority = 0;

        // 特殊状態
        this.goalSelector.addGoal(priority++,
                new StudentRideWithOwnerGoal(this, this));

        this.goalSelector.addGoal(priority++,
                new FloatGoal(this));

        // 固有スキル
        this.goalSelector.addGoal(priority++,
                new MiyuGhostingGoal(this));

        // 回避・移動補助
        this.goalSelector.addGoal(priority++,
                new StudentEvadeGoal(this, this));

        this.goalSelector.addGoal(priority++,
                new StudentFireLaneAvoidGoal(this));

        this.goalSelector.addGoal(priority++,
                new StudentStuckEscapeGoal(this, this));

        this.goalSelector.addGoal(priority++,
                new StudentCliffAvoidGoal(this));

        // 警備・集合・オーナー帰還
        this.goalSelector.addGoal(priority,
                new StudentSecurityGoal(this, 1.0D));

        this.goalSelector.addGoal(priority++,
                new StudentReturnToOwnerGoal(
                        this, this,
                        1.35D,
                        28.0D,
                        2.5D,
                        48.0D,
                        20
                ));

        // 遮蔽物
        this.goalSelector.addGoal(priority++,
                new StudentCoverGoal(this));

        // 照準・戦闘
        this.goalSelector.addGoal(priority++,
                new StudentAimGoal(this, this));

        this.goalSelector.addGoal(priority++,
                new StudentCombatGoal(this, this));

        // その他
        this.goalSelector.addGoal(priority++,
                new PanicGoal(this, 1.25D));

        this.goalSelector.addGoal(priority++,
                new StudentFollowGoal(this, this, 1.1D));

        this.goalSelector.addGoal(priority++,
                new StudentEatGoal(this, this));
    }

    @Override
    public void tick() {
        super.tick();

        if (this.level().isClientSide()) {
            tickGhostingAnimationClient();
            return;
        }

        if (ghostingCooldownTicks > 0) {
            ghostingCooldownTicks--;
        }

        if (ghostingTicks > 0) {
            ghostingTicks--;
            clearMobTargets();

            if (ghostingTicks <= 0) {
                this.entityData.set(
                        GHOSTING_ACTIVE,
                        false
                );
            }
        }
    }

    public boolean canStartGhosting() {
        return !this.level().isClientSide()
                && !isGhosting()
                && ghostingCooldownTicks <= 0
                && !isLifeLockedForGoal();
    }

    private void playGhostingStartEffects() {
        if (!(this.level()
                instanceof ServerLevel serverLevel)) {
            return;
        }

        double effectY =
                this.getY()
                        + this.getBbHeight() * 0.5D;

        serverLevel.sendParticles(
                ParticleTypes.REVERSE_PORTAL,
                this.getX(),
                effectY,
                this.getZ(),
                24,
                0.35D,
                0.65D,
                0.35D,
                0.03D
        );

        serverLevel.sendParticles(
                ParticleTypes.END_ROD,
                this.getX(),
                effectY,
                this.getZ(),
                6,
                0.25D,
                0.55D,
                0.25D,
                0.01D
        );

        serverLevel.playSound(
                null,
                this.blockPosition(),
                SoundEvents.ILLUSIONER_MIRROR_MOVE,
                SoundSource.NEUTRAL,
                0.8F,
                1.2F
        );
    }

    public boolean hasIncomingThreat() {
        if (this.level().isClientSide()) {
            return false;
        }

        return !this.level().getEntitiesOfClass(
                Mob.class,
                this.getBoundingBox().inflate(24.0D),
                mob -> mob.isAlive()
                        && mob.getTarget() == this
        ).isEmpty();
    }

    public void startGhosting() {
        if (!canStartGhosting()) {
            return;
        }

        ghostingTicks =
                GHOSTING_TIME_TICKS;

        ghostingCooldownTicks =
                GHOSTING_COOLDOWN_TICKS;

        this.entityData.set(
                GHOSTING_ACTIVE,
                true
        );

        this.entityData.set(
                GHOSTING_TRIGGER,
                this.entityData.get(
                        GHOSTING_TRIGGER
                ) + 1
        );

        playGhostingStartEffects();
        clearMobTargets();
    }

    public boolean isGhosting() {
        return this.entityData.get(GHOSTING_ACTIVE);
    }

    public int getGhostingTicks() {
        return ghostingTicks;
    }

    public int getGhostingCooldownTicks() {
        return ghostingCooldownTicks;
    }

    /**
     * 通常のMobターゲット検索から除外します。
     */
    @Override
    public boolean canBeSeenAsEnemy() {
        return !isGhosting()
                && super.canBeSeenAsEnemy();
    }

    private void clearMobTargets() {
        for (Mob mob : this.level().getEntitiesOfClass(
                Mob.class,
                this.getBoundingBox().inflate(TARGET_CLEAR_RANGE),
                candidate -> candidate.getTarget() == this
        )) {
            mob.setTarget(null);
        }
    }

    private void tickGhostingAnimationClient() {
        int trigger =
                this.entityData.get(GHOSTING_TRIGGER);

        if (trigger != lastGhostingTrigger) {
            lastGhostingTrigger = trigger;
            clientGhostingAnimationTicks =
                    GHOSTING_ANIMATION_TICKS;
        } else if (clientGhostingAnimationTicks > 0) {
            clientGhostingAnimationTicks--;
        }
    }

    @Override
    protected RawAnimation getOverrideAnimationIfAny() {
        if (this.level().isClientSide()
                && clientGhostingAnimationTicks > 0) {
            return GHOSTING;
        }

        return null;
    }

    @Override
    protected void addAdditionalSaveData(
            ValueOutput output
    ) {
        super.addAdditionalSaveData(output);
        output.putInt("MiyuDataVersion", MIYU_DATA_VERSION);
        output.putInt("MiyuGhostingTicks", ghostingTicks);
        output.putInt(
                "MiyuGhostingCooldown",
                ghostingCooldownTicks
        );
    }

    @Override
    protected void readAdditionalSaveData(
            ValueInput input
    ) {
        super.readAdditionalSaveData(input);

        ghostingTicks =
                Math.max(
                        0,
                        input.getIntOr(
                                "MiyuGhostingTicks",
                                0
                        )
                );

        ghostingCooldownTicks =
                Math.max(
                        0,
                        input.getIntOr(
                                "MiyuGhostingCooldown",
                                0
                        )
                );

        this.entityData.set(
                GHOSTING_ACTIVE,
                ghostingTicks > 0
        );
    }

    @Override
    public void saveStudentDataToTagForTransfer(
            CompoundTag tag
    ) {
        super.saveStudentDataToTagForTransfer(tag);
        tag.putInt("MiyuDataVersion", MIYU_DATA_VERSION);
        tag.putInt("MiyuGhostingTicks", ghostingTicks);
        tag.putInt(
                "MiyuGhostingCooldown",
                ghostingCooldownTicks
        );
    }

    @Override
    public void loadStudentDataFromTagForTransfer(
            CompoundTag tag
    ) {
        super.loadStudentDataFromTagForTransfer(tag);

        ghostingTicks =
                Math.max(
                        0,
                        tag.getInt("MiyuGhostingTicks")
                                .orElse(0)
                );

        ghostingCooldownTicks =
                Math.max(
                        0,
                        tag.getInt("MiyuGhostingCooldown")
                                .orElse(0)
                );

        this.entityData.set(
                GHOSTING_ACTIVE,
                ghostingTicks > 0
        );
    }
}