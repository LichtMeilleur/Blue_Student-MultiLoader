package com.licht_meilleur.blue_student.network;

import com.licht_meilleur.blue_student.BlueStudentMod;
import com.licht_meilleur.blue_student.ai.movement.action.StudentSpawnExitAction;
import com.licht_meilleur.blue_student.ai_archive.movement.terrain.StudentTerrainUtil;
import com.licht_meilleur.blue_student.block.entity.CraftChamberBlockEntity;
import com.licht_meilleur.blue_student.command.TransceiverCommandManager;
import com.licht_meilleur.blue_student.craft_chamber.CraftChamberRecipes;
import com.licht_meilleur.blue_student.entity.*;
import com.licht_meilleur.blue_student.registry.ModItems;
import com.licht_meilleur.blue_student.registry.ModStudents;
import com.licht_meilleur.blue_student.state.StudentWorldState;
import com.licht_meilleur.blue_student.student.StudentAiMode;
import com.licht_meilleur.blue_student.student.StudentId;
import com.licht_meilleur.blue_student.student.StudentPresenceState;
import com.licht_meilleur.blue_student.util.DimensionTransferHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public final class BlueStudentServerNetworkHandler {

    private static final int COST_DIAMOND =
            64;

    private static final double
            MAX_CRAFT_DISTANCE_SQUARED =
            8.0D * 8.0D;

    private BlueStudentServerNetworkHandler() {
    }

    /*
     * 生徒のAIモード変更。
     */
    public static void handleSetAiMode(
            ServerPlayer player,
            SetAiModePayload payload
    ) {
        Entity raw =
                player.level().getEntity(
                        payload.entityId()
                );

        if (!(raw instanceof AbstractStudentEntity student)) {
            return;
        }

        UUID owner =
                student.getOwnerUuid();

        if (owner == null
                || !owner.equals(player.getUUID())) {
            return;
        }

        StudentAiMode mode =
                StudentAiMode.fromId(
                        payload.modeId()
                );

        if (mode == null) {
            return;
        }

        student.setAiMode(mode);
    }

    /*
     * 生徒召喚。
     */
    public static void handleCallStudent(
            ServerPlayer player,
            CallStudentPayload payload
    ) {
        try {
            if (!(player.level()
                    instanceof ServerLevel level)) {
                return;
            }

            StudentWorldState state =
                    StudentWorldState.get(level);

            StudentId studentId =
                    parseStudentId(
                            payload.studentId()
                    );

            BlockPos tabletPosition =
                    payload.tabletPosition();

            if (state.hasStudent(studentId)) {

                player.sendSystemMessage(
                        Component.literal(
                                "Already summoned"
                        )
                );

                return;
            }

            if (!player.getAbilities().instabuild) {
                int ticketCount =
                        countItem(
                                player,
                                ModItems.TICKET
                        );

                int diamondCount =
                        countItem(
                                player,
                                Items.DIAMOND
                        );

                if (ticketCount < 1
                        && diamondCount
                        < COST_DIAMOND) {

                    player.sendSystemMessage(
                            Component.literal(
                                    "Not enough cost. Need 1 Ticket or "
                                            + COST_DIAMOND
                                            + " Diamonds."
                            )
                    );

                    return;
                }
            }

            Entity raw =
                    createStudent(

                            studentId,

                            level
                    );

            if (!(raw instanceof AbstractStudentEntity student)) {

                player.sendSystemMessage(

                        Component.literal(
                                "Spawn failed (type mismatch)"
                        )
                );

                return;
            }

            /*
             * 召喚前に安全な飛び出し軌道を計算。
             */
            StudentSpawnExitAction.Plan spawnPlan =
                    StudentSpawnExitAction.createPlan(

                            student,

                            tabletPosition,

                            player
                    );

            if (spawnPlan == null) {

                raw.discard();

                player.sendSystemMessage(

                        Component.literal(
                                "No safe summon exit"
                        )
                );

                return;
            }

            BlockPos spawnPosition =
                    spawnPlan.spawnPosition();

            raw.setPos(

                    spawnPosition.getX() + 0.5D,

                    spawnPosition.getY(),

                    spawnPosition.getZ() + 0.5D
            );

            raw.setYRot(
                    spawnPlan.yaw()
            );

            raw.setXRot(0.0F);

            student.setYHeadRot(
                    spawnPlan.yaw()
            );

            student.yBodyRot =
                    spawnPlan.yaw();

            UUID owner =
                    player.getUUID();

            student.setOwnerUuid(owner);

            boolean added =
                    level.addFreshEntity(raw);

            if (!added) {
                player.sendSystemMessage(
                        Component.literal(
                                "Spawn failed"
                        )
                );

                return;
            }

            /*
             * 事前に所持数を検証済みなので、
             * この時点で召喚コストを消費する。
             */
            if (!consumeSummonCost(player)) {
                raw.discard();

                player.sendSystemMessage(
                        Component.literal(
                                "Not enough cost. Need 1 Ticket "
                                        + "(preferred) or "
                                        + COST_DIAMOND
                                        + " Diamonds."
                        )
                );

                return;
            }

            state.setStudent(
                    studentId,
                    raw.getUUID(),
                    owner,
                    level,
                    spawnPosition
            );

            /*
             * 正規Entityの世代番号を同期する。
             */
            if (raw instanceof AbstractStudentEntity entity) {

                entity.setCoreGeneration(
                        state.getGeneration(
                                owner,
                                studentId
                        )
                );
            }

            /*
             * 正規Entityとして登録された後に
             * 飛び出し演出を開始する。
             */
            executeSpawnExit(

                    student,

                    spawnPlan
            );

            player.sendSystemMessage(
                    Component.literal(
                            "Summoned"
                    )
            );
        } catch (Throwable throwable) {
            BlueStudentMod.LOGGER.error(
                    "[BlueStudent] CALL crashed",
                    throwable
            );

            player.sendSystemMessage(
                    Component.literal(
                            "CALL crashed. See log."
                    )
            );
        }
    }

    /*
     * 生徒の呼び戻し。
     */
    public static void handleCallBackStudent(
            ServerPlayer player,
            CallBackStudentPayload payload
    ) {

        try {

            ServerLevel level =
                    player.level();

            MinecraftServer server =
                    level.getServer();

            StudentWorldState state =
                    StudentWorldState.get(level);

            UUID owner =
                    player.getUUID();

            StudentId studentId =
                    parseStudentId(
                            payload.studentId()
                    );

            StudentWorldState.StudentData data =
                    state.getData(
                            owner,
                            studentId
                    );

            /*
             * 未召喚・完全死亡の場合は
             * Callbackを許可しない。
             */
            if (data == null
                    || !state.hasStudent(
                    owner,
                    studentId
            )) {

                player.sendSystemMessage(
                        Component.literal(
                                "Student is not summoned"
                        )
                );

                return;
            }

            StudentPresenceState presence =
                    state.getPresence(
                            owner,
                            studentId
                    );

            /*
             * ベッド復活中の生徒は呼び戻さない。
             */
            if (presence == StudentPresenceState.RESPAWNING
                    || presence == StudentPresenceState.SLEEPING) {

                player.sendSystemMessage(
                        Component.literal(
                                "Student is recovering"
                        )
                );

                return;
            }

            BlockPos tabletPosition =
                    payload.tabletPosition();

            /*
             * 1. 全ディメンションから正規Entityを探す。
             */
            if (data.uuid != null) {

                for (ServerLevel searchLevel :
                        server.getAllLevels()) {

                    Entity found =
                            searchLevel.getEntity(
                                    data.uuid
                            );

                    if (!(found instanceof
                            AbstractStudentEntity student)) {

                        continue;
                    }

                    if (!owner.equals(
                            student.getOwnerUuid()
                    )) {

                        continue;
                    }

                    if (student.getStudentId()
                            != studentId) {

                        continue;
                    }

                    if (student.isRemoved()
                            || !student.isAlive()) {

                        continue;
                    }

                    if (student.isLifeLockedForGoal()) {

                        player.sendSystemMessage(
                                Component.literal(
                                        "Student is recovering"
                                )
                        );

                        return;
                    }

                    /*
                     * 旧Entityではなく
                     * 正規世代のみ転送する。
                     */
                    if (student.getCoreGeneration() <= 0L) {

                        student.setCoreGeneration(
                                data.generation
                        );
                    }

                    if (!state.isCurrentEntity(
                            owner,
                            studentId,
                            student.getUUID(),
                            student.getCoreGeneration()
                    )) {

                        continue;
                    }

                    /*
                     * 転送前に召喚演出の軌道を確認する。
                     */
                    StudentSpawnExitAction.Plan spawnPlan =
                            createCallbackSpawnPlan(

                                    level,

                                    studentId,

                                    tabletPosition,

                                    player,

                                    student,

                                    null
                            );

                    if (spawnPlan == null) {

                        player.sendSystemMessage(

                                Component.literal(
                                        "No safe callback exit"
                                )
                        );

                        return;
                    }

                    BlockPos spawnPosition =
                            spawnPlan.spawnPosition();

                    /*
                     * タブレット上部へ転送。
                     */
                    AbstractStudentEntity moved =
                            student.teleportToWorldForCallback(

                                    level,

                                    spawnPosition,

                                    spawnPlan.yaw()
                            );

                    if (moved == null) {

                        player.sendSystemMessage(
                                Component.literal(
                                        "Callback failed"
                                )
                        );

                        return;
                    }

                    /*
                     * 転送後のEntityで登録する。
                     */
                    state.setStudent(
                            studentId,
                            moved.getUUID(),
                            owner,
                            level,
                            spawnPosition
                    );

                    moved.setCoreGeneration(
                            state.getGeneration(
                                    owner,
                                    studentId
                            )
                    );

                    /*
                     * 転送先の実体で召喚演出を開始。
                     */
                    executeSpawnExit(

                            moved,

                            spawnPlan
                    );

                    BlueStudentMod.LOGGER.info(
                            "[STUDENT-LIFE] CALLBACK student={} owner={} uuid={}",
                            studentId.asString(),
                            owner,
                            moved.getUUID()
                    );

                    return;
                }
            }

            /*
             * 2. 未ロードの個体をコアから復元。
             */
            if (data.coreNbt == null
                    || data.health <= 0.0F) {

                player.sendSystemMessage(
                        Component.literal(
                                "No valid student snapshot"
                        )
                );

                return;
            }


            /*
             * コアの世代番号を更新する前に
             * 安全な召喚演出を計算する。
             */
            StudentSpawnExitAction.Plan spawnPlan =
                    createCallbackSpawnPlan(

                            level,

                            studentId,

                            tabletPosition,

                            player,

                            null,

                            data.coreNbt
                    );

            if (spawnPlan == null) {

                player.sendSystemMessage(

                        Component.literal(
                                "No safe callback exit"
                        )
                );

                return;
            }

            BlockPos spawnPosition =
                    spawnPlan.spawnPosition();

            /*
             * 旧チャンクに残っている個体を
             * 世代番号によって無効化する。
             */
            if (presence != StudentPresenceState.PACKED) {

                state.advanceGeneration(
                        owner,
                        studentId
                );

                state.markPacked(
                        owner,
                        studentId,
                        level
                );
            }

            AbstractStudentEntity restored =
                    DimensionTransferHelper.spawnPackedStudent(

                            level,

                            owner,

                            studentId,

                            spawnPosition,

                            spawnPlan.yaw()
                    );

            if (restored == null) {

                player.sendSystemMessage(
                        Component.literal(
                                "Callback restore failed"
                        )
                );

                return;
            }

            state.setStudent(
                    studentId,
                    restored.getUUID(),
                    owner,
                    level,
                    spawnPosition
            );

            restored.setCoreGeneration(
                    state.getGeneration(
                            owner,
                            studentId
                    )
            );

            /*
             * コアから復元した生徒も
             * タブレットから飛び出す。
             */
            executeSpawnExit(

                    restored,

                    spawnPlan
            );

            BlueStudentMod.LOGGER.info(
                    "[STUDENT-LIFE] CALLBACK_RESTORED student={} owner={} uuid={}",
                    studentId.asString(),
                    owner,
                    restored.getUUID()
            );

        } catch (Throwable throwable) {

            BlueStudentMod.LOGGER.error(
                    "[BlueStudent] CALLBACK crashed",
                    throwable
            );

            player.sendSystemMessage(
                    Component.literal(
                            "Callback failed. See log."
                    )
            );
        }
    }

    /*
     * クラフトチャンバーでのクラフト実行。
     */
    public static void handleCraftChamber(
            ServerPlayer player,
            CraftChamberCraftPayload payload
    ) {
        try {
            if (!(player.level()
                    instanceof ServerLevel level)) {
                return;
            }

            BlockPos chamberPosition =
                    payload.chamberPosition();

            double distanceSquared =
                    player.distanceToSqr(
                            chamberPosition.getX() + 0.5D,
                            chamberPosition.getY() + 0.5D,
                            chamberPosition.getZ() + 0.5D
                    );

            if (distanceSquared
                    > MAX_CRAFT_DISTANCE_SQUARED) {
                return;
            }

            if (!(level.getBlockEntity(
                    chamberPosition
            ) instanceof CraftChamberBlockEntity)) {
                return;
            }

            var recipe =
                    CraftChamberRecipes.byIndex(
                            payload.pageIndex()
                    );

            boolean creative =
                    player.getAbilities().instabuild;

            if (!creative) {
                /*
                 * 全素材が揃っているか先に確認。
                 */
                for (var cost : recipe.costs()) {
                    if (countItem(
                            player,
                            cost.item()
                    ) < cost.count()) {

                        player.sendSystemMessage(
                                Component.literal(
                                        "Not enough materials"
                                )
                        );

                        return;
                    }
                }

                /*
                 * 確認完了後に素材を消費。
                 */
                for (var cost : recipe.costs()) {
                    removeItem(
                            player,
                            cost.item(),
                            cost.count()
                    );
                }

                player.containerMenu
                        .broadcastChanges();
            }

            ItemStack output =
                    recipe.output().copy();

            ItemEntity droppedItem =
                    new ItemEntity(
                            level,
                            chamberPosition.getX() + 0.5D,
                            chamberPosition.getY() + 1.1D,
                            chamberPosition.getZ() + 0.5D,
                            output
                    );

            droppedItem.setDefaultPickUpDelay();

            droppedItem.setDeltaMovement(
                    0.0D,
                    0.20D,
                    0.0D
            );

            level.addFreshEntity(
                    droppedItem
            );

            level.playSound(
                    null,
                    chamberPosition,
                    SoundEvents.ANVIL_USE,
                    SoundSource.BLOCKS,
                    0.6F,
                    1.2F
            );
        } catch (Throwable throwable) {
            BlueStudentMod.LOGGER.error(
                    "[BlueStudent] CRAFT_CHAMBER_CRAFT crashed",
                    throwable
            );

            player.sendSystemMessage(
                    Component.literal(
                            "Craft failed. See log."
                    )
            );
        }
    }

    private static Entity createStudent(
            StudentId studentId,
            ServerLevel level
    ) {
        return switch (studentId) {
            case SHIROKO ->
                    new ShirokoEntity(
                            ModStudents.SHIROKO,
                            level
                    );

            case HOSHINO ->
                    new HoshinoEntity(
                            ModStudents.HOSHINO,
                            level
                    );

            case HINA ->
                    new HinaEntity(
                            ModStudents.HINA,
                            level
                    );

            case ALICE ->
                    new AliceEntity(
                            ModStudents.ALICE,
                            level
                    );

            case KISAKI ->
                    new KisakiEntity(
                            ModStudents.KISAKI,
                            level
                    );

            case MARIE ->
                    new MarieEntity(
                            ModStudents.MARIE,
                            level
                    );

            case HIKARI ->
                    new HikariEntity(
                            ModStudents.HIKARI,
                            level
                    );

            case NOZOMI ->
                    new NozomiEntity(
                            ModStudents.NOZOMI,
                            level
                    );
            case MIYU ->
                    new MiyuEntity(
                        ModStudents.MIYU,
                        level
            );
        };
    }

    private static StudentId parseStudentId(
            String value
    ) {
        for (StudentId studentId
                : StudentId.values()) {

            if (studentId.asString()
                    .equalsIgnoreCase(value)) {
                return studentId;
            }

            if (studentId.name()
                    .equalsIgnoreCase(value)) {
                return studentId;
            }
        }

        throw new IllegalArgumentException(
                "Unknown StudentId: " + value
        );
    }

    private static int countItem(
            ServerPlayer player,
            Item item
    ) {
        int total =
                0;

        var inventory =
                player.getInventory();

        for (int slot = 0;
             slot < inventory.getContainerSize();
             slot++) {

            ItemStack stack =
                    inventory.getItem(slot);

            if (!stack.isEmpty()
                    && stack.is(item)) {
                total +=
                        stack.getCount();
            }
        }

        return total;
    }

    private static void removeItem(
            ServerPlayer player,
            Item item,
            int amount
    ) {
        var inventory =
                player.getInventory();

        int remaining =
                amount;

        for (int slot = 0;
             slot < inventory.getContainerSize()
                     && remaining > 0;
             slot++) {

            ItemStack stack =
                    inventory.getItem(slot);

            if (stack.isEmpty()
                    || !stack.is(item)) {
                continue;
            }

            int removed =
                    Math.min(
                            remaining,
                            stack.getCount()
                    );

            stack.shrink(removed);

            remaining -=
                    removed;
        }
    }

    private static boolean consumeSummonCost(
            ServerPlayer player
    ) {
        if (player.getAbilities().instabuild) {
            return true;
        }

        if (consumeCount(
                player,
                ModItems.TICKET,
                1
        )) {
            return true;
        }

        return consumeCount(
                player,
                Items.DIAMOND,
                COST_DIAMOND
        );
    }

    private static boolean consumeCount(
            ServerPlayer player,
            Item item,
            int amount
    ) {
        if (amount <= 0) {
            return true;
        }

        int total =
                countItem(
                        player,
                        item
                );

        if (total < amount) {
            return false;
        }

        removeItem(
                player,
                item,
                amount
        );

        player.containerMenu
                .broadcastChanges();

        return true;
    }

    public static void handleSaveTransceiverSelection(
            ServerPlayer player,
            SaveTransceiverSelectionPayload payload
    ) {
        TransceiverCommandManager.saveSelection(
                player,
                payload.handId(),
                payload.selectedMask(),
                payload.durationTicks()
        );
    }

    public static void handleRequestOpenTransceiver(
            ServerPlayer player,
            RequestOpenTransceiverPayload payload
    ) {
        if (player == null
                || !player.isAlive()
                || player.isSpectator()) {
            return;
        }

        /*
         * メインハンドを優先する。
         */
        if (player.getMainHandItem()
                .is(ModItems.TRANSCEIVER)) {

            TransceiverCommandManager.openSelection(
                    player,
                    InteractionHand.MAIN_HAND
            );

            return;
        }

        /*
         * オフハンドにも対応。
         */
        if (player.getOffhandItem()
                .is(ModItems.TRANSCEIVER)) {

            TransceiverCommandManager.openSelection(
                    player,
                    InteractionHand.OFF_HAND
            );
        }
    }

    public static void handleClearTransceiverTarget(
            ServerPlayer player,
            ClearTransceiverTargetPayload payload
    ) {
        if (player == null
                || !player.isAlive()
                || player.isSpectator()) {
            return;
        }

        boolean hasTransceiver =
                player.getMainHandItem()
                        .is(ModItems.TRANSCEIVER)

                        || player.getOffhandItem()
                        .is(ModItems.TRANSCEIVER);

        if (!hasTransceiver) {
            return;
        }

        TransceiverCommandManager.clearCommandTarget(
                player
        );
    }

    /*
     * 召喚・Callback共通の飛び出し演出。
     */
    private static void executeSpawnExit(

            AbstractStudentEntity student,

            StudentSpawnExitAction.Plan plan

    ) {

        if (student.startSpawnExitAction(plan)) {

            return;
        }

        /*
         * 復元後の身体状態が計画時と異なる場合など、
         * 演出の開始に失敗する可能性がある。
         *
         * その場合は再検証した安全な着地点へ
         * 直接移動する。
         */
        Vec3 landing =
                plan.trajectory().landingPosition();

        if (StudentTerrainUtil.isStableStandingPosition(

                        student,

                        landing

                )) {

            student.setPos(

                    landing.x,

                    landing.y,

                    landing.z
            );

            student.setDeltaMovement(Vec3.ZERO);

            student.getNavigation().stop();

            student.fallDistance = 0.0F;

            student.setYRot(plan.yaw());

            student.setYHeadRot(plan.yaw());

            student.yBodyRot = plan.yaw();

            student.needsSync = true;

            BlueStudentMod.LOGGER.warn(

                    "[STUDENT-SPAWN-EXIT] "
                            + "Fallback landing: {}",

                    student.getName().getString()
            );

            return;
        }

        BlueStudentMod.LOGGER.warn(

                "[STUDENT-SPAWN-EXIT] "
                        + "Exit and fallback unavailable: {}",

                student.getName().getString()
        );
    }

    /*
     * ========================================
     * Callbackの召喚演出を事前計算。
     * ========================================
     *
     * 同一次元・別次元・未ロード状態に対応。
     */
    @Nullable
    private static StudentSpawnExitAction.Plan
    createCallbackSpawnPlan(

            ServerLevel destination,

            StudentId studentId,

            BlockPos tabletPosition,

            ServerPlayer owner,

            @Nullable AbstractStudentEntity source,

            @Nullable CompoundTag storedSnapshot

    ) {

        /*
         * 同じディメンションなら
         * 実際の生徒の身体をそのまま利用可能。
         */
        if (source != null

                && source.level() == destination) {

            return StudentSpawnExitAction.createPlan(

                    source,

                    tabletPosition,

                    owner
            );
        }

        /*
         * 別ディメンションまたは未ロード状態。
         *
         * 転送先に計算用の生徒を作成する。
         */
        AbstractStudentEntity probe =
                DimensionTransferHelper.createStudent(

                        studentId,

                        destination
                );

        if (probe == null) {

            return null;
        }

        try {

            CompoundTag snapshot;

            if (source != null) {

                /*
                 * ロード済み生徒の最新状態。
                 */
                snapshot = new CompoundTag();

                source.saveStudentDataToTagForTransfer(

                        snapshot
                );

            } else if (storedSnapshot != null) {

                /*
                 * 未ロード生徒のコア情報。
                 *
                 * 元の保存データは変更しない。
                 */
                snapshot =
                        storedSnapshot.copy();

            } else {

                return null;
            }

            /*
             * 転送後に近い身体状態を再現する。
             */
            probe.loadStudentDataFromTagForTransfer(

                    snapshot
            );

            return StudentSpawnExitAction.createPlan(

                    probe,

                    tabletPosition,

                    owner
            );

        } finally {

            /*
             * ワールドには登録していない。
             *
             * コア管理処理への誤干渉を防ぐため、
             * 所有者を解除してから破棄する。
             */
            probe.setOwnerUuid(null);

            probe.discard();
        }
    }
}