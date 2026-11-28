package com.licht_meilleur.blue_student.network;

import com.licht_meilleur.blue_student.BlueStudentMod;
import com.licht_meilleur.blue_student.block.entity.CraftChamberBlockEntity;
import com.licht_meilleur.blue_student.command.TransceiverCommandManager;
import com.licht_meilleur.blue_student.craft_chamber.CraftChamberRecipes;
import com.licht_meilleur.blue_student.entity.*;
import com.licht_meilleur.blue_student.registry.ModItems;
import com.licht_meilleur.blue_student.registry.ModStudents;
import com.licht_meilleur.blue_student.state.StudentWorldState;
import com.licht_meilleur.blue_student.student.IStudentEntity;
import com.licht_meilleur.blue_student.student.StudentAiMode;
import com.licht_meilleur.blue_student.student.StudentId;
import com.licht_meilleur.blue_student.util.DimensionTransferHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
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

            if (!(raw instanceof IStudentEntity student)) {
                player.sendSystemMessage(
                        Component.literal(
                                "Spawn failed (type mismatch)"
                        )
                );

                return;
            }

            BlockPos spawnPosition =
                    tabletPosition.above();

            raw.setPos(
                    spawnPosition.getX() + 0.5D,
                    spawnPosition.getY(),
                    spawnPosition.getZ() + 0.5D
            );

            raw.setYRot(
                    player.getYRot()
            );

            raw.setXRot(
                    0.0F
            );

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
            if (!(player.level()
                    instanceof ServerLevel level)) {
                return;
            }

            MinecraftServer server =
                    level.getServer();

            if (server == null) {
                return;
            }

            StudentWorldState state =
                    StudentWorldState.get(level);

            StudentId studentId =
                    parseStudentId(
                            payload.studentId()
                    );

            StudentWorldState.StudentData data =
                    state.getData(studentId);

            if (data == null) {
                return;
            }

            BlockPos spawnPosition =
                    payload.tabletPosition().above();

            /*
             * 1. 同じディメンションに読み込まれている個体。
             */
            if (data.uuid != null) {
                Entity found =
                        level.getEntity(
                                data.uuid
                        );

                if (found
                        instanceof AbstractStudentEntity student
                        && student.isAlive()) {

                    student.teleportToWorldForCallback(
                            level,
                            spawnPosition,
                            player.getYRot()
                    );

                    state.setStudent(
                            studentId,
                            student.getUUID(),
                            player.getUUID(),
                            level,
                            spawnPosition
                    );

                    return;
                }
            }

            /*
             * 2. 記録されている別ディメンションの個体。
             */
            if (data.dimension != null
                    && data.uuid != null) {

                ServerLevel oldLevel =
                        server.getLevel(
                                ResourceKey.create(
                                        Registries.DIMENSION,
                                        Identifier.parse(
                                                data.dimension
                                        )
                                )
                        );

                if (oldLevel != null) {
                    Entity other =
                            oldLevel.getEntity(
                                    data.uuid
                            );

                    if (other
                            instanceof AbstractStudentEntity student
                            && student.isAlive()) {

                        student.teleportToWorldForCallback(
                                level,
                                spawnPosition,
                                player.getYRot()
                        );

                        state.setStudent(
                                studentId,
                                student.getUUID(),
                                player.getUUID(),
                                level,
                                spawnPosition
                        );

                        return;
                    }
                }
            }

            /*
             * 3. packedデータから復元。
             */
            AbstractStudentEntity restored =
                    DimensionTransferHelper
                            .spawnPackedStudent(
                                    level,
                                    studentId,
                                    spawnPosition,
                                    player.getYRot()
                            );

            if (restored != null) {
                state.setStudent(
                        studentId,
                        restored.getUUID(),
                        player.getUUID(),
                        level,
                        spawnPosition
                );

                return;
            }

            /*
             * 4. 最終fallbackとして新規生成。
             */
            AbstractStudentEntity fallback =
                    DimensionTransferHelper
                            .createStudent(
                                    studentId,
                                    level
                            );

            if (fallback == null) {
                return;
            }

            fallback.setPos(
                    spawnPosition.getX() + 0.5D,
                    spawnPosition.getY(),
                    spawnPosition.getZ() + 0.5D
            );

            fallback.setYRot(
                    player.getYRot()
            );

            fallback.setXRot(
                    0.0F
            );

            fallback.setOwnerUuid(
                    player.getUUID()
            );

            boolean added =
                    level.addFreshEntity(
                            fallback
                    );

            if (!added) {
                return;
            }

            state.setStudent(
                    studentId,
                    fallback.getUUID(),
                    player.getUUID(),
                    level,
                    spawnPosition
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
}