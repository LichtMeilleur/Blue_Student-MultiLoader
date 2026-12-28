package com.licht_meilleur.blue_student.entity;

import com.licht_meilleur.blue_student.ai.ability.br_ai.HoshinoBrCombatGoal;
import com.licht_meilleur.blue_student.ai.ability.br_ai.HoshinoBrMoveGoal;
import com.licht_meilleur.blue_student.ai.goal.*;
import com.licht_meilleur.blue_student.ai.goal.legacy.*;
import com.licht_meilleur.blue_student.ai.movement.StudentMovementMode;
import com.licht_meilleur.blue_student.ai_archive.combat.hate.EnemyHateManager;
import com.licht_meilleur.blue_student.ai.ability.only.HoshinoGuardGoal;
import com.licht_meilleur.blue_student.ai_archive.movement.tactical.StudentFacingController;
import com.licht_meilleur.blue_student.bed.BedLinkManager;
import com.licht_meilleur.blue_student.student.StudentBrAction;
import com.licht_meilleur.blue_student.student.StudentForm;
import com.licht_meilleur.blue_student.student.StudentId;
import com.geckolib.animation.RawAnimation;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

public class HoshinoEntity extends AbstractStudentEntity {

    private static final EntityDataAccessor<Integer> AI_MODE =
            SynchedEntityData.defineId(HoshinoEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> TD_GUARDING =
            SynchedEntityData.defineId(HoshinoEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> TD_GUARD_SHOOTING =
            SynchedEntityData.defineId(HoshinoEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> TD_BR_GUARDING =
            SynchedEntityData.defineId(HoshinoEntity.class, EntityDataSerializers.BOOLEAN);

    public static final String ANIM_SHOT = "animation.model.shot";
    public static final String ANIM_GUARD_IDLE = "animation.model.guard_idle";
    public static final String ANIM_GUARD_WALK = "animation.model.guard_walk";
    public static final String ANIM_GUARD_SHOT = "animation.model.guard_shot";

    public static final String ANIM_BR_IDLE = "animation.model.idle";
    public static final String ANIM_BR_RUN = "animation.model.run";

    private static final RawAnimation BR_IDLE = RawAnimation.begin().thenLoop(ANIM_BR_IDLE);
    private static final RawAnimation BR_RUN = RawAnimation.begin().thenLoop(ANIM_BR_RUN);

    public static final String ANIM_DODGE_SHOT = "animation.model.dodge_shot";
    public static final String ANIM_GUARD_TACKLE = "animation.model.guard_tackle";
    public static final String ANIM_GUARD_BASH = "animation.model.guard_bash";
    public static final String ANIM_SUB_RELOAD_SHOT = "animation.model.sub_reload_shot3";
    public static final String ANIM_SUB_SHOT = "animation.model.sub_shot3";
    public static final String ANIM_RIGHT_SIDE_SUB_SHOT = "animation.model.right_side_sub_shot";
    public static final String ANIM_LEFT_SIDE_SUB_SHOT = "animation.model.left_side_sub_shot";

    private static final RawAnimation MAIN_SHOT = RawAnimation.begin().thenPlay(ANIM_SHOT);
    private static final RawAnimation GUARD_IDLE = RawAnimation.begin().thenLoop(ANIM_GUARD_IDLE);
    private static final RawAnimation GUARD_WALK = RawAnimation.begin().thenLoop(ANIM_GUARD_WALK);
    private static final RawAnimation GUARD_SHOT = RawAnimation.begin().thenPlay(ANIM_GUARD_SHOT);

    private static final RawAnimation DODGE_SHOT = RawAnimation.begin().thenPlay(ANIM_DODGE_SHOT);
    private static final RawAnimation GUARD_TACKLE = RawAnimation.begin().thenLoop(ANIM_GUARD_TACKLE);
    private static final RawAnimation GUARD_BASH = RawAnimation.begin().thenPlay(ANIM_GUARD_BASH);
    private static final RawAnimation SUB_RELOAD_SHOT = RawAnimation.begin().thenPlay(ANIM_SUB_RELOAD_SHOT);
    private static final RawAnimation SUB_SHOT = RawAnimation.begin().thenPlay(ANIM_SUB_SHOT);
    private static final RawAnimation RIGHT_SIDE_SUB_SHOT = RawAnimation.begin().thenPlay(ANIM_RIGHT_SIDE_SUB_SHOT);
    private static final RawAnimation LEFT_SIDE_SUB_SHOT = RawAnimation.begin().thenPlay(ANIM_LEFT_SIDE_SUB_SHOT);

    private static final int GUARD_DURATION_TICKS = 100;
    private static final int GUARD_COOLDOWN_TICKS = 80;
    private static final int TAUNT_INTERVAL_TICKS = 10;
    private static final double TAUNT_RADIUS = 12.0;

    private int guardActiveTicks = 0;
    private int guardCooldownTicks = 0;

    private double baseMoveSpeedCached = -1;


    /*
     * 盾によるダメージカット率。
     *
     * 1.00 = 100%
     * 0.90 = 90%
     */
    private static final float NORMAL_GUARD_DAMAGE_CUT = 1.00F;

    private static final float BR_GUARD_DAMAGE_CUT = 1.00F;

    /*
     * 正面から左右何度まで防御できるか。
     */
    private static final double SHIELD_HALF_ANGLE = 65.0D;

    /*
     * ガード音の連続再生を防止する。
     */
    private long lastShieldBlockTime = -100L;

    private LivingEntity guardLockTarget;

    private static final float GUARD_TURN_SPEED = 35.0F;



    public HoshinoEntity(EntityType<? extends AbstractStudentEntity> type, Level level) {
        super(type, level);
    }




    @Override
    protected RawAnimation getBrAnimationForAction(StudentBrAction a) {
        return switch (a) {
            case MAIN_SHOT -> MAIN_SHOT;
            case DODGE_SHOT -> DODGE_SHOT;
            case GUARD_TACKLE -> GUARD_TACKLE;
            case GUARD_BASH -> GUARD_BASH;
            case RIGHT_SIDE_SUB_SHOT -> RIGHT_SIDE_SUB_SHOT;
            case LEFT_SIDE_SUB_SHOT -> LEFT_SIDE_SUB_SHOT;
            case SUB_SHOT -> SUB_SHOT;
            case SUB_RELOAD_SHOT -> SUB_RELOAD_SHOT;
            case GUARD_SHOT -> GUARD_SHOT;
            case IDLE -> BR_IDLE;
            default -> null;
        };
    }

    @Override
    public StudentId getStudentId() {
        return StudentId.HOSHINO;
    }



    @Override
    protected EntityDataAccessor<Integer> getAiModeTrackedData() {
        return AI_MODE;
    }

    public boolean isGuarding() {
        return this.entityData.get(TD_GUARDING);
    }

    public boolean isGuardShooting() {
        return this.entityData.get(TD_GUARD_SHOOTING);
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
            BedLinkManager.setLinking(player.getUUID(), StudentId.HOSHINO);
            player.sendSystemMessage(Component.translatable("msg.blue_student.link_mode", "hoshino"));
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

        // 回避・移動補助
        /*
        this.goalSelector.addGoal(priority++,
                new StudentEvadeGoal(this, this));
         */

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
        /*
        this.goalSelector.addGoal(priority++,
                new StudentCoverGoal(this));


         */


        // 照準
        this.goalSelector.addGoal(priority++,
                new StudentAimGoal(this, this));

        // BR戦闘
        this.goalSelector.addGoal(priority++,
                new HoshinoBrCombatGoal(this, this));

        this.goalSelector.addGoal(priority++,
                new HoshinoBrMoveGoal(this, this));

        this.goalSelector.addGoal(priority++,
                new HoshinoGuardGoal(this, this));

        // 通常戦闘
        this.goalSelector.addGoal(priority++,
                new StudentCombatGoal(this, this));

        // 追従・食事
        this.goalSelector.addGoal(priority++,
                new StudentFollowGoal(this, this, 1.1D));

        this.goalSelector.addGoal(priority++,
                new StudentEatGoal(this, this));
    }

    @Override
    public void tick() {

        super.tick();

        if (this.level() instanceof ServerLevel serverLevel) {

            tickGuardSkill(serverLevel);

            /*
             * NavigationやGoalの処理後に
             * 盾の方向を補正する。
             */
            tickGuardFacing();
        }
    }

    private void tickGuardSkill(
            ServerLevel serverLevel
    ) {

        /*
         * BRは専用戦闘AIに任せる。
         */
        if (getForm() == StudentForm.BR) {

            if (isGuarding()) {

                setGuardingInternal(false);
            }

            guardActiveTicks = 0;

            guardCooldownTicks = 0;

            return;
        }

        /*
         * 死亡・睡眠などの特殊状態。
         */
        if (isLifeLockedForGoal()) {

            if (isGuarding()) {

                setGuardingInternal(false);
            }

            guardActiveTicks = 0;

            guardCooldownTicks = 0;

            return;
        }

        if (guardCooldownTicks > 0) {

            guardCooldownTicks--;
        }

        /*
         * ガードスキル有効時間中。
         */
        if (guardActiveTicks > 0) {

            guardActiveTicks--;

            if (guardActiveTicks <= 0) {

                setGuardingInternal(false);

                guardCooldownTicks =
                        GUARD_COOLDOWN_TICKS;

                return;
            }

            /*
             * 移動中は絶対に盾を構えない。
             */
            if (isMovingForGuard()) {

                releaseGuardForMovement();

                return;
            }

            /*
             * 攻撃・防御の共通対象。
             */
            LivingEntity target =
                    getCombatTargetLock()
                            .getLockedTarget();

            if (target == null
                    || target.level() != this.level()) {

                releaseGuardForMovement();

                return;
            }

            /*
             * 敵へ身体を向ける。
             */
            StudentFacingController.faceTarget(
                    this,
                    target
            );

            /*
             * 十分に敵を向いてから盾を構える。
             */
            if (!StudentFacingController.isFacingTarget(
                    this,
                    target,
                    20.0D
            )) {

                releaseGuardForMovement();

                return;
            }

            if (!isGuarding()) {

                setGuardingInternal(true);
            }

            /*
             * 実際にガードしている間だけ挑発。
             */
            if (this.tickCount % TAUNT_INTERVAL_TICKS == 0) {

                applyTaunt(serverLevel);
            }

            return;
        }

        /*
         * 移動中は新しくガードを開始しない。
         */
        if (isMovingForGuard()) {

            return;
        }

        /*
         * ガードスキルの発動判断。
         */
        if (guardCooldownTicks <= 0) {

            boolean danger =
                    hasNearbyEnemy(serverLevel)

                            || hasIncomingProjectile(serverLevel);

            if (danger) {

                startGuardSkill(serverLevel);
            }
        }
    }

    private void startGuardSkill(
            ServerLevel serverLevel
    ) {

        if (isMovingForGuard()) {

            return;
        }

        /*
         * スキルの有効時間だけ設定する。
         *
         * 実際のガード開始は、
         * tickGuardSkillで方向確認後に行う。
         */
        guardActiveTicks =
                GUARD_DURATION_TICKS;
    }

    private boolean hasNearbyEnemy(
            ServerLevel serverLevel
    ) {

        var box =
                this.getBoundingBox()
                        .inflate(6.0D);

        var enemies =
                serverLevel.getEntitiesOfClass(

                        Monster.class,

                        box,

                        enemy ->
                                enemy.isAlive()
                                        && this.hasLineOfSight(enemy)
                );

        for (Monster enemy : enemies) {

            double distance =
                    this.distanceTo(enemy);

            /*
             * 近距離の敵は即座に警戒する。
             */
            if (distance <= 3.0D) {

                return true;
            }

            /*
             * 自分が狙われている場合は
             * より早く盾を構える。
             */
            if (enemy.getTarget() == this
                    && distance <= 6.0D) {

                return true;
            }

            /*
             * 敵の接近方向を確認。
             */
            Vec3 motion =
                    enemy.getDeltaMovement();

            Vec3 toSelf =
                    this.position()
                            .subtract(enemy.position());

            Vec3 flatMotion = new Vec3(
                    motion.x,
                    0.0D,
                    motion.z
            );

            Vec3 flatToSelf = new Vec3(
                    toSelf.x,
                    0.0D,
                    toSelf.z
            );

            if (flatMotion.lengthSqr() > 0.005D
                    && flatToSelf.lengthSqr() > 1.0E-6D) {

                double dot =
                        flatMotion.normalize()
                                .dot(
                                        flatToSelf.normalize()
                                );

                if (dot >= 0.65D
                        && distance <= 5.0D) {

                    return true;
                }
            }
        }

        return false;
    }

    private boolean hasIncomingProjectile(ServerLevel serverLevel) {
        var box = this.getBoundingBox().inflate(8.0);
        var myPos = this.getEyePosition();

        var list = serverLevel.getEntitiesOfClass(
                Projectile.class,
                box,
                p -> p.isAlive()
        );

        for (var p : list) {
            Vec3 v = p.getDeltaMovement();
            if (v.lengthSqr() < 0.01) {
                continue;
            }

            Vec3 toMe = myPos.subtract(p.position());
            if (toMe.lengthSqr() < 0.01) {
                continue;
            }

            double dot = v.normalize().dot(toMe.normalize());
            if (dot > 0.85) {
                return true;
            }
        }
        return false;
    }

    private void applyTaunt(
            ServerLevel serverLevel
    ) {

        var box =

                this.getBoundingBox()
                        .inflate(TAUNT_RADIUS);

        var enemies =

                serverLevel.getEntitiesOfClass(

                        Monster.class,

                        box,

                        enemy -> enemy.isAlive()
                );

        for (Monster enemy : enemies) {

            if (this.distanceToSqr(enemy)

                    > TAUNT_RADIUS * TAUNT_RADIUS) {

                continue;
            }

            /*
             * ガード中だけ挑発を維持する。
             *
             * 10tickごとに更新されるため、
             * ガード解除後は短時間で挑発が切れる。
             */
            EnemyHateManager.applyTaunt(

                    enemy,

                    this,

                    15
            );
        }
    }

    private void setGuardingInternal(
            boolean on
    ) {

        if (this.level().isClientSide()) {

            return;
        }

        this.entityData.set(
                TD_GUARDING,
                on
        );

        /*
         * 以前のガード用ステータス強化を解除。
         */
        applyGuardBuff(
                false,
                0.0D,
                0.0D,
                0.0F
        );

        if (on) {

            /*
             * 盾を構えている間は移動速度が低下。
             */
            setMovementSpeedMultiplier(0.70D);

        } else {

            setMovementSpeedMultiplier(1.00D);

            this.entityData.set(
                    TD_GUARD_SHOOTING,
                    false
            );
        }
    }

    private void setMovementSpeedMultiplier(double mul) {
        var inst = getAttribute(Attributes.MOVEMENT_SPEED);
        if (inst == null) {
            return;
        }

        if (baseMoveSpeedCached < 0) {
            baseMoveSpeedCached = inst.getBaseValue();
            if (baseMoveSpeedCached <= 0) {
                baseMoveSpeedCached = 0.35;
            }
        }

        inst.setBaseValue(baseMoveSpeedCached * mul);
    }

    @Override
    protected RawAnimation getOverrideAnimationIfAny() {
        if (getForm() == StudentForm.BR) {
            return null;
        }

        if (!isGuarding()) {
            return null;
        }

        if (isGuardShooting()) {
            return GUARD_SHOT;
        }

        boolean moving = this.getDeltaMovement().horizontalDistanceSqr() > 0.002;
        return moving ? GUARD_WALK : GUARD_IDLE;
    }

    public void setGuardShooting(boolean v) {
        if (!this.level().isClientSide()) {
            this.entityData.set(TD_GUARD_SHOOTING, v);
        }
    }
    public boolean isBrGuarding() {
        return this.entityData.get(TD_BR_GUARDING);
    }

    public void setBrGuarding(boolean v) {
        if (!this.level().isClientSide()) {
            this.entityData.set(TD_BR_GUARDING, v);
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(TD_GUARDING, false);
        builder.define(TD_GUARD_SHOOTING, false);
        builder.define(TD_BR_GUARDING, false);
    }
    @Override
    public boolean hurtServer(
            ServerLevel level,
            DamageSource source,
            float damage
    ) {

        if (damage > 0.0F
                && canBlockDamageWithShield(source)) {

            float cutRate =
                    getForm() == StudentForm.BR
                            ? BR_GUARD_DAMAGE_CUT
                            : NORMAL_GUARD_DAMAGE_CUT;

            cutRate = Mth.clamp(
                    cutRate,
                    0.0F,
                    1.0F
            );

            /*
             * ガード成功時の効果音。
             */
            playShieldBlockEffect(level);

            /*
             * 完全防御。
             *
             * 通常のダメージ処理へ進めない。
             */
            if (cutRate >= 1.0F) {

                return false;
            }

            /*
             * 完全防御ではない場合の
             * ダメージ軽減。
             */
            damage *= 1.0F - cutRate;
        }

        return super.hurtServer(
                level,
                source,
                damage
        );
    }

    public boolean canBlockDamageWithShield(
            DamageSource source
    ) {

        if (!this.isAlive()
                || this.isLifeLockedForGoal()) {

            return false;
        }

        /*
         * 盾を構えている状態か確認。
         */
        boolean shieldActive =
                getForm() == StudentForm.BR
                        ? isBrGuarding()
                        : isGuarding();

        if (!shieldActive) {

            return false;
        }


        boolean tackle =
                getForm() == StudentForm.BR

                        && getBrActionServer()
                        == StudentBrAction.GUARD_TACKLE;

        /*
         * 通常移動中はガードフラグが残っていても
         * ダメージを防御できない。
         */
        if (!tackle && isMovingForGuard()) {

            return false;
        }

        /*
         * バニラ・他MODの盾貫通攻撃。
         */
        if (source.is(
                DamageTypeTags.BYPASSES_SHIELD
        )) {

            return false;
        }

        /*
         * ウォーデンのソニックブームは
         * 明示的に防御対象から除外する。
         */
        if (source.is(DamageTypes.SONIC_BOOM)) {

            return false;
        }

        /*
         * 炎上などの継続ダメージ。
         */
        if (source.is(DamageTypeTags.IS_FIRE)) {

            return false;
        }

        /*
         * 攻撃元の座標。
         */
        Vec3 sourcePosition =
                source.getSourcePosition();

        if (sourcePosition == null) {

            /*
             * 発生方向を持たないダメージは
             * 盾では防御しない。
             */
            return false;
        }

        return isInsideShieldAngle(
                sourcePosition
        );
    }

    private boolean isInsideShieldAngle(
            Vec3 sourcePosition
    ) {

        Vec3 toSource =
                sourcePosition.subtract(
                        this.position()
                );

        /*
         * 水平方向で防御角度を判定。
         */
        Vec3 attackDirection = new Vec3(

                toSource.x,

                0.0D,

                toSource.z
        );

        if (attackDirection.lengthSqr()
                < 1.0E-6D) {

            return false;
        }

        attackDirection =
                attackDirection.normalize();

        /*
         * 頭ではなく身体の方向を基準にする。
         *
         * 盾を持つ身体が敵を向いている
         * 必要があるため。
         */
        double yaw =
                Math.toRadians(this.yBodyRot);

        Vec3 forward = new Vec3(

                -Math.sin(yaw),

                0.0D,

                Math.cos(yaw)
        );

        double dot =
                forward.dot(attackDirection);

        double threshold =
                Math.cos(
                        Math.toRadians(
                                SHIELD_HALF_ANGLE
                        )
                );

        return dot >= threshold;
    }

    private void playShieldBlockEffect(ServerLevel level) {

        long now = level.getGameTime();

        /*
         * 多段ヒットによる効果音の
         * 過剰な再生を防止。
         */
        if (now - lastShieldBlockTime < 3L) {
            return;
        }

        lastShieldBlockTime = now;

        this.playSound(
                SoundEvents.SHIELD_BLOCK.value(),
                1.0F,
                0.9F + this.getRandom().nextFloat() * 0.2F
        );
    }

    private void tickGuardFacing() {

        boolean br =
                getForm() == StudentForm.BR;

        boolean guarding =
                br
                        ? isBrGuarding()
                        : isGuarding();

        if (!guarding || isLifeLockedForGoal()) {

            return;
        }

        /*
         * BR盾タックルだけ移動中の防御を許可。
         */
        boolean tackle =
                br
                        && getBrActionServer()
                        == StudentBrAction.GUARD_TACKLE;

        if (!tackle && isMovingForGuard()) {

            releaseGuardForMovement();

            return;
        }

        LivingEntity target =
                getCombatTargetLock()
                        .getLockedTarget();

        if (target == null
                || target.level() != this.level()) {

            releaseGuardForMovement();

            return;
        }

        this.getNavigation().stop();

        StudentFacingController.faceTarget(
                this,
                target
        );
    }

    public void releaseGuardForMovement() {

        if (this.level().isClientSide()) {

            return;
        }

        if (isGuarding()) {

            setGuardingInternal(false);
        }

        /*
         * BRの盾突撃は固有技なので例外。
         */
        if (getForm() == StudentForm.BR
                && isBrGuarding()
                && getBrActionServer()
                != StudentBrAction.GUARD_TACKLE) {

            setBrGuarding(false);
        }
    }

    private boolean isMovingForGuard() {

        StudentMovementMode mode =
                getCombatMovementMode();

        if (mode == StudentMovementMode.RUN
                || mode == StudentMovementMode.SPRINT
                || mode == StudentMovementMode.DODGE) {

            return true;
        }

        if (isEvading()
                || isPassenger()
                || !onGround()) {

            return true;
        }

        if (!getNavigation().isDone()) {

            return true;
        }

        return getDeltaMovement()
                .horizontalDistanceSqr()
                > 0.0025D;
    }
}