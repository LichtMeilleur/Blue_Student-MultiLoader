package com.licht_meilleur.blue_student.entity;

import com.geckolib.animation.RawAnimation;
import com.licht_meilleur.blue_student.ai.goal.StudentBrainGoal;
import com.licht_meilleur.blue_student.ai.movement.layer.StudentTerrainLayerAnalyzer;
import com.licht_meilleur.blue_student.ai.vision.StudentVisionSensor;
import com.licht_meilleur.blue_student.ai.vision.StudentVisionSnapshot;
import com.licht_meilleur.blue_student.ai.vision.memory.StudentSpatialMemory;
import com.licht_meilleur.blue_student.ai.vision.spatial.StudentBlockClassifier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.pathfinder.PathType;

import com.licht_meilleur.blue_student.bed.BedLinkManager;
import com.licht_meilleur.blue_student.student.IStudentEntity;
import com.licht_meilleur.blue_student.student.StudentId;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.Set;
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

    /*
     * 生徒固有の視覚認識。
     */
    private final StudentVisionSensor visionSensor =
            new StudentVisionSensor();


    /*
     * 生徒固有の空間記憶。
     */
    private final StudentSpatialMemory spatialMemory =
            new StudentSpatialMemory();

    /*
     * 記憶状況のログ出力間隔。
     */
    private static final int MEMORY_REPORT_INTERVAL = 100;

    private long nextMemoryReportTime;


    /*
     * 地形レイヤー分析。
     */
    private final StudentTerrainLayerAnalyzer terrainAnalyzer =

            new StudentTerrainLayerAnalyzer();

    private StudentTerrainLayerAnalyzer.Analysis
            latestTerrainAnalysis;

    /*
     * 地形分析の更新間隔。
     */
    private static final int TERRAIN_ANALYSIS_INTERVAL = 10;

    private static final int TERRAIN_REPORT_INTERVAL = 100;

    private long nextTerrainAnalysisTime;

    private long nextTerrainReportTime;

    /*
     * 上下の段差を含む接続済み足場。
     */
    private Set<BlockPos> connectedVolume = Set.of();

    public ShirokoEntity(
            EntityType<? extends AbstractStudentEntity> type,
            Level level
    ) {

        super(type, level);

        /*
         * 溶岩を通行禁止にする。
         */
        this.setPathfindingMalus(PathType.LAVA, -1.0F);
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

        /*
         * 水中での浮上。
         */
        this.goalSelector.addGoal(

                0,

                new FloatGoal(this)
        );

        /*
         * 総括脳。
         */
        this.goalSelector.addGoal(

                1,

                new StudentBrainGoal(this)
        );
    }

    /*

    @Override
    protected void registerGoals() {

        int priority = 0;

        /*
         * ========================================
         * 最優先の特殊行動
         * ========================================
         */



    /*

        this.goalSelector.addGoal(

                priority++,

                new StudentRideWithOwnerGoal(this, this)
        );

        this.goalSelector.addGoal(

                priority++,

                new FloatGoal(this)
        );

        /*
         * シロコ固有スキル。
         */


    /*
        this.goalSelector.addGoal(

                priority++,

                new ShirokoDroneGoal(this)
        );

        /*
         * 崖からの転落防止。
         */




    /*
        this.goalSelector.addGoal(

                priority++,

                new StudentCliffAvoidGoal(this)
        );

        /*
         * オーナーから離れすぎた場合の帰還。
         */

        /*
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

         */

        /*
         * ========================================
         * Brainによる戦闘・逃走
         * ========================================
         */



    /*
        this.goalSelector.addGoal(

                priority++,

                new StudentBrainGoal(this, this)
        );

        /*
         * Brainの判断を受けて射撃する。
         *
         * 思考より後に実行されるようにする。
         */




    /*
        this.goalSelector.addGoal(

                priority++,

                new StudentAimGoal(

                        this,

                        this,

                        true
                )
        );

        /*
         * ========================================
         * 非戦闘行動
         *
         * 今回はまだ既存Goalを利用する。
         * ========================================
         */



    /*

        this.goalSelector.addGoal(

                priority++,

                new StudentSecurityGoal(this, 1.0D)
        );

        this.goalSelector.addGoal(

                priority++,

                new StudentEatGoal(this, this)
        );

        this.goalSelector.addGoal(

                priority++,

                new StudentFollowGoal(

                        this,

                        this,

                        1.1D
                )
        );

        /*
         * ========================================
         * Brainへの移行待ち
         * ========================================
         */

    /*
    this.goalSelector.addGoal(
            priority++,
            new StudentSprintEscapeGoal(this, this)
    );

    this.goalSelector.addGoal(
            priority++,
            new StudentEvadeGoal(this, this)
    );

    this.goalSelector.addGoal(
            priority++,
            new StudentFireLaneAvoidGoal(this)
    );

    this.goalSelector.addGoal(
            priority++,
            new StudentStuckEscapeGoal(this, this)
    );

    this.goalSelector.addGoal(
            priority++,
            new StudentCoverGoal(this)
    );

    this.goalSelector.addGoal(
            priority++,
            new PanicGoal(this, 1.25D)
    );

    }
    */


    public void requestDroneStart() {
        if (this.level().isClientSide()) return;
        this.entityData.set(DRONE_START_TRIGGER, this.entityData.get(DRONE_START_TRIGGER) + 1);
    }

    public StudentVisionSensor getVisionSensor() {

        return visionSensor;
    }

    public StudentSpatialMemory getSpatialMemory() {

        return spatialMemory;
    }

    @org.jetbrains.annotations.Nullable
    public StudentTerrainLayerAnalyzer.Analysis getLatestTerrainAnalysis() {

        return latestTerrainAnalysis;
    }

    /*
     * 上下の段差を含む接続済み足場を取得する。
     */
    public Set<BlockPos> getConnectedVolume() {

        return connectedVolume;
    }

    @Override
    public void requestShot(IStudentEntity.ShotKind kind, LivingEntity target) {
        super.requestShot(kind);
    }

    @Override
    public void tick() {

        super.tick();

        /*
         * クライアント側のアニメーション。
         */
        if (this.level().isClientSide()) {

            int trig =
                    this.entityData.get(DRONE_START_TRIGGER);

            if (trig != lastDroneStartTrigger) {

                lastDroneStartTrigger = trig;

                clientDroneStartTicks =
                        DRONE_START_ANIM_TICKS;

            } else if (clientDroneStartTicks > 0) {

                clientDroneStartTicks--;
            }

            return;
        }

        /*
         * サーバー側の視覚認識。
         *
         * 移動中・停止中を問わず実行する。
         */
        visionSensor.tick(this);

        tickSpatialMemory();

        tickTerrainAnalysis();
    }


    /*
     * 視覚認識結果を空間記憶へ反映する。
     */
    private void tickSpatialMemory() {

        if (!(this.level() instanceof ServerLevel level)

                || !this.isAlive()

                || this.isRemoved()) {

            return;
        }

        String dimension =

                level.dimension()
                        .identifier()
                        .toString();

        long now = level.getGameTime();

        /*
         * 次元が変化した場合、
         * 以前の次元の記憶を消去する。
         */
        if (spatialMemory.ensureDimension(dimension)) {

            nextMemoryReportTime = 0L;
        }

        /*
         * 最新の視覚認識結果を取得する。
         */
        StudentVisionSnapshot snapshot =

                visionSensor.getLatestSnapshot();

        if (snapshot == null) {

            return;
        }

        /*
         * 認識結果を記憶へ反映する。
         */
        long started = System.nanoTime();

        StudentSpatialMemory.UpdateResult update =

                spatialMemory.remember(

                        snapshot,

                        dimension
                );

        /*
         * 同じ認識結果は再登録しない。
         */
        if (update == null) {

            return;
        }

        double memoryMs =

                (System.nanoTime() - started)

                        / 1_000_000.0D;

        /*
         * デバッグ出力。
         */
        if (now < nextMemoryReportTime) {

            return;
        }

        nextMemoryReportTime =

                now + MEMORY_REPORT_INTERVAL;

        var chunks = spatialMemory.getChunkMap();

        System.out.println(

                "[STUDENT-MEMORY]"

                        + " Student="
                        + this.getName().getString()

                        + " New="
                        + update.newBlocks()

                        + " Changed="
                        + update.changedBlocks()

                        + " Refreshed="
                        + update.refreshedBlocks()

                        + " KnownBlocks="
                        + chunks.knownBlockCount()

                        + " Chunks="
                        + chunks.chunkCount()

                        + "/"
                        + chunks.maxChunks()

                        + " Evicted="
                        + chunks.evictedChunkCount()

                        + " PayloadKiB="
                        + chunks.estimatedPayloadBytes()
                        / 1024.0D

                        + " MemoryMs="
                        + memoryMs
        );
    }

    @Override
    protected RawAnimation getOverrideAnimationIfAny() {
        if (this.level().isClientSide() && clientDroneStartTicks > 0) {
            return DRONE_START;
        }
        return null;
    }

    /*
     * ========================================
     * 地形レイヤー分析。
     * ========================================
     */
    /*
     * ========================================
     * 地形レイヤー分析。
     * ========================================
     */
    private void tickTerrainAnalysis() {

        if (!(this.level() instanceof ServerLevel level)

                || !this.isAlive()

                || this.isRemoved()

                || this.isLifeLockedForGoal()

                || this.isPassenger()

                || this.isInLiquid()

                || !this.onGround()) {

            latestTerrainAnalysis = null;

            connectedVolume = Set.of();

            nextTerrainAnalysisTime = 0L;

            return;
        }

        long now = level.getGameTime();

        if (now < nextTerrainAnalysisTime) {

            return;
        }

        nextTerrainAnalysisTime =
                now + TERRAIN_ANALYSIS_INTERVAL;

        /*
         * 身体を支えている実際の足場。
         */
        BlockPos originFloor = findStandingFloor();

        if (originFloor == null) {

            latestTerrainAnalysis = null;

            connectedVolume = Set.of();

            return;
        }

        String dimension =
                level.dimension()
                        .identifier()
                        .toString();

        /*
         * 身体の直近の1列を認識する。
         *
         * 広範囲の未認識地形は調査しない。
         */
        for (int dy = 0; dy <= 2; dy++) {

            BlockPos pos = originFloor.above(dy);

            short flags = StudentBlockClassifier.classify(
                    level,
                    pos
            );

            spatialMemory.rememberBodyBlock(
                    pos,
                    flags,
                    now,
                    dimension
            );
        }

        long started = System.nanoTime();

        /*
         * 高さ別の地形レイヤーを生成する。
         */
        latestTerrainAnalysis = terrainAnalyzer.analyze(
                spatialMemory.getChunkMap(),
                originFloor
        );

        /*
         * 上下のレイヤーを接続した
         * 3次元的な塗りつぶし。
         */
        connectedVolume =
                StudentTerrainLayerAnalyzer.findConnectedVolume(
                        latestTerrainAnalysis,
                        spatialMemory
                );

        double analysisMs =
                (System.nanoTime() - started)
                        / 1_000_000.0D;

        /*
         * デバッグログ。
         */
        if (now < nextTerrainReportTime) {

            return;
        }

        nextTerrainReportTime =
                now + TERRAIN_REPORT_INTERVAL;

        var analysis = latestTerrainAnalysis;

        System.out.println(

                "[STUDENT-TERRAIN-LAYER]"

                        + " Student="
                        + this.getName().getString()

                        + " Origin="
                        + originFloor

                        + " OriginCell="
                        + analysis.current().get(
                        originFloor.getX(),
                        originFloor.getZ()
                )

                        + " Layer-1="
                        + analysis.below().walkableCount()

                        + " Layer0="
                        + analysis.current().walkableCount()

                        + " Layer+1="
                        + analysis.above().walkableCount()

                        + " Connected="
                        + analysis.connectedArea().size()

                        + " Connected3D="
                        + connectedVolume.size()

                        + " AnalysisMs="
                        + analysisMs
        );
    }

    /*
     * 実際に身体を支えている足場を取得する。
     *
     * 身体の中心だけでなく、
     * 当たり判定全体から支持面を探す。
     */
    @Nullable
    private BlockPos findStandingFloor() {

        if (!this.onGround()) {
            return null;
        }

        AABB box = this.getBoundingBox();

        double epsilon = 0.00001D;

        BlockPos min = BlockPos.containing(
                box.minX + epsilon,
                box.minY - 0.05D,
                box.minZ + epsilon
        );

        BlockPos max = BlockPos.containing(
                box.maxX - epsilon,
                box.minY - 0.05D,
                box.maxZ - epsilon
        );

        BlockPos centerFloor = BlockPos.containing(
                this.getX(),
                box.minY - 0.05D,
                this.getZ()
        );

        BlockPos best = null;

        double bestArea = 0.0D;

        var level = this.level();

        for (BlockPos floor :
                BlockPos.betweenClosed(min, max)) {

            if (!level.hasChunkAt(floor)
                    || level.isOutsideBuildHeight(floor)) {
                continue;
            }

            var state = level.getBlockState(floor);

            /*
             * 現段階ではフルブロックの足場を対象とする。
             */
            if (!state.isFaceSturdy(
                    level,
                    floor,
                    Direction.UP
            )) {
                continue;
            }

            if (!state.isCollisionShapeFullBlock(
                    level,
                    floor
            )) {
                continue;
            }

            double surfaceY = floor.getY() + 1.0D;

            if (Math.abs(box.minY - surfaceY) > 0.05D) {
                continue;
            }

            /*
             * 身体と足場が重なっている面積。
             */
            double overlapX =
                    Math.min(box.maxX, floor.getX() + 1.0D)
                            - Math.max(box.minX, floor.getX());

            double overlapZ =
                    Math.min(box.maxZ, floor.getZ() + 1.0D)
                            - Math.max(box.minZ, floor.getZ());

            if (overlapX <= epsilon
                    || overlapZ <= epsilon) {
                continue;
            }

            /*
             * 中心座標に実際の支持面がある場合は優先。
             */
            if (floor.equals(centerFloor)) {
                return floor.immutable();
            }

            double area = overlapX * overlapZ;

            /*
             * 中心に足場がない場合は、
             * 最も身体を支えているブロックを採用する。
             */
            if (area > bestArea) {

                bestArea = area;
                best = floor.immutable();
            }
        }

        return best;
    }
}