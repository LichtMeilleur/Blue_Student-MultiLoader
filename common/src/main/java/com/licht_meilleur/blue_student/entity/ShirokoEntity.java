package com.licht_meilleur.blue_student.entity;

import com.geckolib.animation.RawAnimation;
import com.licht_meilleur.blue_student.ai.*;
import com.licht_meilleur.blue_student.ai.only.ShirokoDroneGoal;
import com.licht_meilleur.blue_student.bed.BedLinkManager;
import com.licht_meilleur.blue_student.student.IStudentEntity;
import com.licht_meilleur.blue_student.student.StudentId;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.UUID;

public class ShirokoEntity extends AbstractStudentEntity {

    private static final EntityDataAccessor<Integer> AI_MODE =
            SynchedEntityData.defineId(ShirokoEntity.class, EntityDataSerializers.INT);

    public static final String ANIM_DRONE_START = "animation.model.drone_start";
    private static final RawAnimation DRONE_START = RawAnimation.begin().thenPlay(ANIM_DRONE_START);

    private static final EntityDataAccessor<Integer> DRONE_START_TRIGGER =
            SynchedEntityData.defineId(ShirokoEntity.class, EntityDataSerializers.INT);

    private int clientDroneStartTicks = 0;
    private int lastDroneStartTrigger = 0;
    private static final int DRONE_START_ANIM_TICKS = 20;

    public ShirokoEntity(EntityType<? extends AbstractStudentEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DRONE_START_TRIGGER, 0);
    }

    @Override
    public StudentId getStudentId() {
        return StudentId.SHIROKO;
    }

    @Override
    protected EntityDataAccessor<Integer> getAiModeTrackedData() {
        return AI_MODE;
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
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

        ItemStack inHand = player.getItemInHand(hand);

        if (player.isShiftKeyDown() && inHand.isEmpty()) {
            BedLinkManager.setLinking(player.getUUID(), StudentId.SHIROKO);
            player.sendSystemMessage(Component.translatable("msg.blue_student.link_mode", "shiroko"));
            return InteractionResult.CONSUME;
        }

        return super.mobInteract(player, hand);
    }

    @Override
    protected void registerGoals() {

        int priority = 0;

        /*
         * 最優先の特殊状態。
         */
        this.goalSelector.addGoal(
                priority++,
                new StudentRideWithOwnerGoal(this, this)
        );

        this.goalSelector.addGoal(
                priority++,
                new FloatGoal(this)
        );

        /*
         * シロコ固有のドローン。
         */
        this.goalSelector.addGoal(
                priority++,
                new ShirokoDroneGoal(this)
        );

        /*
         * 緊急回避。
         */
        this.goalSelector.addGoal(
                priority++,
                new StudentEvadeGoal(this, this)
        );

        /*
         * 味方の射線から退避。
         */
        this.goalSelector.addGoal(
                priority++,
                new StudentFireLaneAvoidGoal(this)
        );

        /*
         * 移動不能・崖への対処。
         */
        this.goalSelector.addGoal(
                priority++,
                new StudentStuckEscapeGoal(this, this)
        );

        this.goalSelector.addGoal(
                priority++,
                new StudentCliffAvoidGoal(this)
        );

        /*
         * 通常警備・トランシーバー指示地点への集合。
         */
        this.goalSelector.addGoal(priority,
                new StudentSecurityGoal(this, 1.0D));

        /*
         * FOLLOW時のオーナー帰還。
         * SecurityGoalと同じ優先順位。
         */
        this.goalSelector.addGoal(
                priority++,
                new StudentReturnToOwnerGoal(
                        this,
                        this,
                        1.35D,
                        28.0D,
                        2.5D,
                        48.0D,
                        20
                )
        );

        /*
         * 遮蔽物利用。
         */

        this.goalSelector.addGoal(
                priority++,
                new StudentCoverGoal(this)
        );



        /*
         * 照準・通常戦闘。
         */
        this.goalSelector.addGoal(
                priority++,
                new StudentAimGoal(this, this)
        );

        this.goalSelector.addGoal(
                priority++,
                new StudentCombatGoal(this, this)
        );

        /*
         * その他の行動。
         */
        this.goalSelector.addGoal(
                priority++,
                new PanicGoal(this, 1.25D)
        );

        this.goalSelector.addGoal(
                priority++,
                new StudentFollowGoal(this, this, 1.1D)
        );

        this.goalSelector.addGoal(
                priority++,
                new StudentEatGoal(this, this)
        );
    }

    public void requestDroneStart() {
        if (this.level().isClientSide()) return;
        this.entityData.set(DRONE_START_TRIGGER, this.entityData.get(DRONE_START_TRIGGER) + 1);
    }

    @Override
    public void requestShot(IStudentEntity.ShotKind kind, LivingEntity target) {
        super.requestShot(kind);
    }

    @Override
    public void tick() {
        super.tick();

        if (this.level().isClientSide()) {
            int trig = this.entityData.get(DRONE_START_TRIGGER);
            if (trig != lastDroneStartTrigger) {
                lastDroneStartTrigger = trig;
                clientDroneStartTicks = DRONE_START_ANIM_TICKS;
            } else if (clientDroneStartTicks > 0) {
                clientDroneStartTicks--;
            }
        }
    }

    @Override
    protected RawAnimation getOverrideAnimationIfAny() {
        if (this.level().isClientSide() && clientDroneStartTicks > 0) {
            return DRONE_START;
        }
        return null;
    }
}