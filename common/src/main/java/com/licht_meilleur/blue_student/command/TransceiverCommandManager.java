package com.licht_meilleur.blue_student.command;

import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;
import com.licht_meilleur.blue_student.network.BlueStudentNetwork;
import com.licht_meilleur.blue_student.network.OpenTransceiverPayload;
import com.licht_meilleur.blue_student.network.TransceiverTargetSyncPayload;
import com.licht_meilleur.blue_student.registry.ModItems;
import com.licht_meilleur.blue_student.state.StudentWorldState;
import com.licht_meilleur.blue_student.state.TransceiverWorldState;
import com.licht_meilleur.blue_student.student.StudentId;
import com.licht_meilleur.blue_student.student.StudentTacticalRole;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class TransceiverCommandManager {

    private static final String SELECTED_MASK_KEY =
            "BlueStudentTransceiverSelection";

    private static final String DURATION_TICKS_KEY =
            "BlueStudentTransceiverDuration";

    public static final int DEFAULT_DURATION_TICKS = 20 * 60;
    public static final int MIN_DURATION_TICKS = 20 * 10;
    public static final int MAX_DURATION_TICKS = 20 * 60 * 10;

    private TransceiverCommandManager() {
    }

    public static void openSelection(
            ServerPlayer player,
            InteractionHand hand
    ) {
        ItemStack stack =
                player.getItemInHand(hand);

        if (!stack.is(ModItems.TRANSCEIVER)) {
            return;
        }

        long ownedMask = getOwnedMask(player);

        TransceiverWorldState state =
                TransceiverWorldState.get(player.level());

        long selectedMask =
                state.getSelectedMask(player.getUUID())
                        & ownedMask;

        BlueStudentNetwork.sendOpenTransceiver(
                player,
                new OpenTransceiverPayload(
                        ownedMask,
                        selectedMask,
                        hand.ordinal(),
                        DEFAULT_DURATION_TICKS
                )
        );

        syncTargetToClient(player);
    }

    public static void saveSelection(
            ServerPlayer player,
            int handId,
            long requestedMask,
            int requestedDurationTicks
    ) {
        InteractionHand hand = parseHand(handId);

        if (hand == null) {
            return;
        }

        ItemStack stack =
                player.getItemInHand(hand);

        if (!stack.is(ModItems.TRANSCEIVER)) {
            return;
        }

        long sanitizedMask =
                requestedMask & getOwnedMask(player);

        TransceiverWorldState state =
                TransceiverWorldState.get(player.level());

        state.setSelectedMask(
                player.getUUID(),
                sanitizedMask
        );
    }

    public static void commandSelectedTo(
            ServerPlayer player,
            ItemStack stack,
            BlockPos targetPosition
    ) {
        setCommandTarget(
                player,
                stack,
                targetPosition
        );
    }

    public static void cancelSelectedCommand(
            ServerPlayer player,
            long selectedMask
    ) {
        TransceiverWorldState state =
                TransceiverWorldState.get(player.level());

        long currentMask =
                state.getSelectedMask(player.getUUID())
                        & getOwnedMask(player);

        long newMask =
                currentMask & ~selectedMask;

        state.setSelectedMask(
                player.getUUID(),
                newMask
        );
    }

    public static void cancelSelectedCommand(
            ServerPlayer player,
            ItemStack stack
    ) {
        if (!stack.is(ModItems.TRANSCEIVER)) {
            return;
        }

        clearCommandTarget(player);
    }

    public static long getOwnedMask(ServerPlayer player) {
        return StudentWorldState.get(player.level())
                .getOwnedStudentMask(player.getUUID());
    }

    public static void setCommandTarget(
            ServerPlayer player,
            ItemStack stack,
            BlockPos targetPosition
    ) {
        if (!stack.is(ModItems.TRANSCEIVER)
                || targetPosition == null) {
            return;
        }

        Vec3 forward = new Vec3(
                targetPosition.getX() + 0.5D - player.getX(),
                0.0D,
                targetPosition.getZ() + 0.5D - player.getZ()
        );

        if (forward.lengthSqr() < 1.0E-6D) {
            Vec3 look = player.getLookAngle();

            forward = new Vec3(
                    look.x,
                    0.0D,
                    look.z
            );
        }

        forward = forward.lengthSqr() < 1.0E-6D
                ? new Vec3(0.0D, 0.0D, 1.0D)
                : forward.normalize();

        TransceiverWorldState state =
                TransceiverWorldState.get(player.level());

        state.setTarget(
                player.getUUID(),
                player.level(),
                targetPosition,
                forward.x,
                forward.z
        );

        player.level().playSound(
                null,
                player.blockPosition(),
                SoundEvents.NOTE_BLOCK_BIT.value(),
                SoundSource.PLAYERS,
                0.7F,
                1.25F
        );

        player.sendSystemMessage(
                Component.translatable(
                        "message.blue_student.transceiver.target_set",
                        targetPosition.getX(),
                        targetPosition.getY(),
                        targetPosition.getZ()
                ),
                true
        );

        syncTargetToClient(player);
    }

    public static void clearCommandTarget(
            ServerPlayer player
    ) {
        TransceiverWorldState state =
                TransceiverWorldState.get(player.level());

        state.clearTarget(player.getUUID());

        for (ServerLevel level
                : player.level().getServer().getAllLevels()) {

            for (Entity entity : level.getAllEntities()) {
                if (!(entity instanceof AbstractStudentEntity student)) {
                    continue;
                }

                if (!player.getUUID().equals(student.getOwnerUuid())) {
                    continue;
                }

                if (student.hasTransceiverCommand()) {
                    student.cancelTransceiverCommand();
                }
            }
        }

        player.sendSystemMessage(
                Component.translatable(
                        "message.blue_student.transceiver.target_cleared"
                ),
                true
        );

        syncTargetToClient(player);
    }

    private static long readSelectedMask(
            ItemStack stack,
            long defaultMask
    ) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) {
            return defaultMask;
        }

        CompoundTag tag = data.copyTag();
        return tag.getLong(SELECTED_MASK_KEY)
                .orElse(defaultMask)
                & defaultMask;
    }

    private static int readDurationTicks(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) {
            return DEFAULT_DURATION_TICKS;
        }

        int stored = data.copyTag()
                .getInt(DURATION_TICKS_KEY)
                .orElse(DEFAULT_DURATION_TICKS);

        return Math.clamp(
                stored,
                MIN_DURATION_TICKS,
                MAX_DURATION_TICKS
        );
    }

    private static boolean isOwnedBy(
            AbstractStudentEntity student,
            UUID owner
    ) {
        return owner.equals(student.getOwnerUuid())
                && student.isAlive()
                && !student.isLifeLockedForGoal();
    }

    private static double roleDepth(StudentTacticalRole role) {
        return switch (role) {
            case FRONTLINE -> 2.5D;
            case MIDLINE -> 0.0D;
            case BACKLINE -> -3.0D;
            case SUPPORT -> -1.5D;
        };
    }

    private static BlockPos findSafeCommandPosition(
            ServerLevel level,
            BlockPos desired,
            BlockPos fallback
    ) {
        for (int radius = 0; radius <= 2; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (radius > 0
                            && Math.abs(dx) != radius
                            && Math.abs(dz) != radius) {
                        continue;
                    }

                    for (int dy = 2; dy >= -2; dy--) {
                        BlockPos candidate = desired.offset(dx, dy, dz);
                        if (!level.hasChunkAt(candidate)) {
                            continue;
                        }
                        if (isSafeStandingPosition(level, candidate)) {
                            return candidate.immutable();
                        }
                    }
                }
            }
        }

        return fallback != null
                ? fallback.immutable()
                : null;
    }

    private static boolean isSafeStandingPosition(
            ServerLevel level,
            BlockPos feet
    ) {
        return level.getBlockState(feet)
                .getCollisionShape(level, feet).isEmpty()
                && level.getBlockState(feet.above())
                .getCollisionShape(level, feet.above()).isEmpty()
                && !level.getBlockState(feet.below())
                .getCollisionShape(level, feet.below()).isEmpty()
                && level.getFluidState(feet).isEmpty()
                && level.getFluidState(feet.below()).isEmpty();
    }

    public static long bit(StudentId id) {
        return 1L << id.ordinal();
    }

    public static boolean contains(long mask, StudentId id) {
        return (mask & bit(id)) != 0;
    }

    private static InteractionHand parseHand(int handId) {
        InteractionHand[] values = InteractionHand.values();
        if (handId < 0 || handId >= values.length) {
            return null;
        }
        return values[handId];
    }

    public static void syncStudentCommand(
            AbstractStudentEntity student
    ) {
        if (!(student.level() instanceof ServerLevel level)) {
            return;
        }

        UUID ownerUuid = student.getOwnerUuid();

        if (ownerUuid == null
                || !student.isAlive()
                || student.isLifeLockedForGoal()) {

            student.cancelTransceiverCommand();
            return;
        }

        StudentWorldState studentState =
                StudentWorldState.get(level);

        /*
         * 正規個体以外には指示を与えない。
         */
        if (!studentState.isCurrentEntity(
                ownerUuid,
                student.getStudentId(),
                student.getUUID(),
                student.getCoreGeneration()
        )) {
            student.cancelTransceiverCommand();
            return;
        }

        TransceiverWorldState state =
                TransceiverWorldState.get(level);

        TransceiverWorldState.CommandData command =
                state.getCommand(ownerUuid);

        /*
         * 指示が存在しない、生徒が選択されていない、
         * または別ディメンションにいる場合。
         */
        if (!command.hasTarget()
                || !command.isInDimension(level)
                || !contains(
                command.selectedMask(),
                student.getStudentId()
        )) {

            student.cancelTransceiverCommand();
            return;
        }

        /*
         * 同じ指示を既に受けている場合は
         * 再計算しない。
         */
        if (student.hasTransceiverCommand()
                && student.getTransceiverCommandRevision()
                == command.revision()) {
            return;
        }

        BlockPos targetPosition =
                command.getTargetPosition();

        if (targetPosition == null) {
            student.cancelTransceiverCommand();
            return;
        }

        long ownedMask =
                studentState.getOwnedStudentMask(ownerUuid);

        long selectedMask =
                command.selectedMask() & ownedMask;

        if (!contains(
                selectedMask,
                student.getStudentId()
        )) {
            student.cancelTransceiverCommand();
            return;
        }

        BlockPos formationPosition =
                calculateFormationPosition(
                        level,
                        student.getStudentId(),
                        selectedMask,
                        targetPosition,
                        command.forwardX(),
                        command.forwardZ()
                );

        /*
         * 安全な配置場所が見つからない場合は
         * 次回のtickで再試行する。
         */
        if (formationPosition == null) {
            student.cancelTransceiverCommand();
            return;
        }

        student.startTransceiverCommand(
                formationPosition
        );

        student.setTransceiverCommandRevision(
                command.revision()
        );
    }

    public static void syncTargetToClient(
            ServerPlayer player
    ) {
        TransceiverWorldState state =
                TransceiverWorldState.get(
                        player.level()
                );

        TransceiverWorldState.CommandData command =
                state.getCommand(
                        player.getUUID()
                );

        BlockPos position =
                command.getTargetPosition();

        if (!command.hasTarget()
                || position == null) {

            BlueStudentNetwork.sendTransceiverTargetSync(
                    player,
                    TransceiverTargetSyncPayload.empty()
            );

            return;
        }

        BlueStudentNetwork.sendTransceiverTargetSync(
                player,
                new TransceiverTargetSyncPayload(
                        true,
                        command.dimension(),
                        position
                )
        );
    }

    private static BlockPos calculateFormationPosition(
            ServerLevel level,
            StudentId studentId,
            long selectedMask,
            BlockPos targetPosition,
            double forwardX,
            double forwardZ
    ) {
        StudentTacticalRole role =
                studentId.getTacticalRole();

        int count = 0;
        int index = 0;

        for (StudentId id : StudentId.values()) {

            if (!contains(selectedMask, id)) {
                continue;
            }

            if (id.getTacticalRole() != role) {
                continue;
            }

            count++;

            if (id.ordinal() < studentId.ordinal()) {
                index++;
            }
        }

        count = Math.max(1, count);

        Vec3 forward = new Vec3(
                forwardX,
                0.0D,
                forwardZ
        );

        if (forward.lengthSqr() < 1.0E-6D) {
            forward = new Vec3(
                    0.0D,
                    0.0D,
                    1.0D
            );
        } else {
            forward = forward.normalize();
        }

        Vec3 right = new Vec3(
                -forward.z,
                0.0D,
                forward.x
        );

        double sideOffset =
                (index - (count - 1) * 0.5D)
                        * 2.0D;

        double depthOffset = roleDepth(role);

        Vec3 offset = forward.scale(depthOffset)
                .add(right.scale(sideOffset));

        /*
         * 作戦エリアの半径を超えないようにする。
         */
        double maxRadius =
                TransceiverWorldState.AREA_RADIUS - 1.0D;

        if (offset.lengthSqr() > maxRadius * maxRadius) {
            offset = offset.normalize()
                    .scale(maxRadius);
        }

        Vec3 desired =
                Vec3.atBottomCenterOf(targetPosition)
                        .add(offset);

        BlockPos safe = findSafeCommandPosition(
                level,
                BlockPos.containing(desired),
                null
        );

        if (safe != null) {
            return safe;
        }

        /*
         * 隊列位置が塞がれている場合は
         * 作戦地点付近を探す。
         */
        return findSafeCommandPosition(
                level,
                targetPosition,
                null
        );
    }
}