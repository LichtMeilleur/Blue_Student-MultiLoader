package com.licht_meilleur.blue_student.state;

import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;
import com.licht_meilleur.blue_student.student.StudentId;
import com.licht_meilleur.blue_student.student.StudentPresenceState;
import com.licht_meilleur.blue_student.util.DimensionTransferHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class StudentRespawnManager {

    private static final long CHECK_INTERVAL =
            20L;

    public static void tick(
            MinecraftServer server
    ) {
        if (server == null) {
            return;
        }

        ServerLevel overworld =
                server.overworld();

        if (overworld == null
                || overworld.getGameTime()
                % CHECK_INTERVAL != 0L) {
            return;
        }

        StudentWorldState state =
                StudentWorldState.get(server);

        /*
         * 復活は所有者がオンラインのときだけ行います。
         * 同じStudentIdを持つ別プレイヤーのコアを混同しません。
         */
        for (ServerPlayer owner
                : server.getPlayerList().getPlayers()) {

            UUID ownerUuid = owner.getUUID();

            for (StudentId studentId
                    : StudentId.values()) {

                if (state.getPresence(
                        ownerUuid,
                        studentId
                ) != StudentPresenceState.RESPAWNING) {
                    continue;
                }

                if (!state.isRespawnReady(
                        ownerUuid,
                        studentId,
                        overworld
                )) {
                    continue;
                }

                StudentWorldState.StudentData data =
                        state.getData(
                                ownerUuid,
                                studentId
                        );

                if (data == null) {
                    continue;
                }

                BlockPos bedPosition =
                        state.getBed(
                                ownerUuid,
                                studentId
                        );

                if (bedPosition == null) {
                    state.markMissing(
                            ownerUuid,
                            studentId,
                            overworld
                    );
                    continue;
                }

                CompoundTag snapshot =
                        state.getCoreSnapshot(
                                ownerUuid,
                                studentId
                        );

                if (snapshot == null) {
                    state.markMissing(
                            ownerUuid,
                            studentId,
                            overworld
                    );
                    continue;
                }

                BlockPos spawnPosition =
                        findSafeRespawnPosNearBed(
                                overworld,
                                bedPosition
                        );

                /*
                 * 旧次元に遅れて読み込まれるEntityを無効化してから復元します。
                 */
                state.advanceGeneration(
                        ownerUuid,
                        studentId
                );

                discardLoadedInstances(
                        server,
                        ownerUuid,
                        studentId
                );

                AbstractStudentEntity spawned =
                        DimensionTransferHelper
                                .spawnPackedStudent(
                                        overworld,
                                        ownerUuid,
                                        studentId,
                                        spawnPosition,
                                        owner.getYRot()
                                );

                if (spawned == null) {
                    /*
                     * RESPWANINGとコアNBTは残るため、
                     * 次の確認時に再試行されます。
                     */
                    continue;
                }

                spawned.setHealth(1.0F);
                spawned.setDeltaMovement(Vec3.ZERO);
                spawned.getNavigation().stop();
                spawned.fallDistance = 0.0F;
                spawned.noFallTicks =
                        Math.max(
                                spawned.noFallTicks,
                                20
                        );

                state.setStudent(
                        studentId,
                        spawned.getUUID(),
                        ownerUuid,
                        overworld,
                        spawnPosition
                );

                /*
                 * 復活後の体力1も正本コアへ反映します。
                 */
                DimensionTransferHelper
                        .updateCoreSnapshot(
                                spawned,
                                overworld
                        );
            }
        }
    }

    private static BlockPos findSafeRespawnPosNearBed(
            ServerLevel level,
            BlockPos bedFootPosition
    ) {
        BlockPos basePosition =
                bedFootPosition.above();

        BlockPos.MutableBlockPos mutablePosition =
                new BlockPos.MutableBlockPos();

        for (int radius = 0; radius <= 3; radius++) {
            for (int offsetX = -radius;
                 offsetX <= radius;
                 offsetX++) {
                for (int offsetZ = -radius;
                     offsetZ <= radius;
                     offsetZ++) {

                    mutablePosition.set(
                            basePosition.getX() + offsetX,
                            basePosition.getY(),
                            basePosition.getZ() + offsetZ
                    );

                    if (isSafeStandPosition(
                            level,
                            mutablePosition
                    )) {
                        return mutablePosition.immutable();
                    }
                }
            }
        }

        return basePosition;
    }

    /**
     * 復活先を生成する前に、ロード済みの旧個体を全次元から除去します。
     */
    private static void discardLoadedInstances(
            MinecraftServer server,
            UUID ownerUuid,
            StudentId studentId
    ) {
        List<AbstractStudentEntity> loadedInstances =
                new ArrayList<>();

        for (ServerLevel level
                : server.getAllLevels()) {

            for (Entity entity
                    : level.getAllEntities()) {

                if (!(entity instanceof AbstractStudentEntity student)
                        || student.getStudentId() != studentId
                        || !ownerUuid.equals(student.getOwnerUuid())) {
                    continue;
                }

                loadedInstances.add(student);
            }
        }

        for (AbstractStudentEntity student
                : loadedInstances) {
            student.setPackedForDimTransfer(true);
            student.stopRiding();
            student.ejectPassengers();
            student.getNavigation().stop();
            student.setDeltaMovement(Vec3.ZERO);
            student.discard();
        }
    }

    private static boolean isSafeStandPosition(
            ServerLevel level,
            BlockPos position
    ) {
        BlockPos belowPosition =
                position.below();

        if (level.getBlockState(belowPosition).isAir()) {
            return false;
        }

        if (level.getBlockState(belowPosition)
                .getCollisionShape(level, belowPosition)
                .isEmpty()) {
            return false;
        }

        if (!level.getFluidState(belowPosition).isEmpty()) {
            return false;
        }

        if (!level.getBlockState(position)
                .getCollisionShape(level, position)
                .isEmpty()) {
            return false;
        }

        return level.getBlockState(position.above())
                .getCollisionShape(level, position.above())
                .isEmpty();
    }

    private StudentRespawnManager() {
    }
}