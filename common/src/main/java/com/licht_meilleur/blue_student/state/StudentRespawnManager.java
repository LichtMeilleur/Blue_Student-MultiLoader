package com.licht_meilleur.blue_student.state;

import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;
import com.licht_meilleur.blue_student.student.StudentId;
import com.licht_meilleur.blue_student.student.StudentPresenceState;
import com.licht_meilleur.blue_student.util.DimensionTransferHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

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

        if (overworld == null) {
            return;
        }

        /*
         * 1秒に1回だけ確認する。
         */
        if (overworld.getGameTime()
                % CHECK_INTERVAL != 0L) {
            return;
        }

        StudentWorldState state =
                StudentWorldState.get(server);

        for (StudentId studentId
                : StudentId.values()) {

            if (state.getPresence(studentId)
                    != StudentPresenceState.RESPAWNING) {
                continue;
            }

            if (!state.isRespawnReady(
                    studentId,
                    overworld
            )) {
                continue;
            }

            StudentWorldState.StudentData data =
                    state.getData(studentId);

            if (data == null) {
                continue;
            }

            BlockPos bedPosition =
                    state.getBed(studentId);

            if (bedPosition == null) {
                state.markMissing(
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

            AbstractStudentEntity spawned =
                    DimensionTransferHelper
                            .spawnPackedStudent(
                                    overworld,
                                    studentId,
                                    spawnPosition,
                                    0.0F
                            );

            if (spawned == null) {
                state.markMissing(
                        studentId,
                        overworld
                );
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
                    spawned.getOwnerUuid(),
                    overworld,
                    spawnPosition
            );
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

        for (int radius = 0;
             radius <= 3;
             radius++) {

            for (int offsetX = -radius;
                 offsetX <= radius;
                 offsetX++) {

                for (int offsetZ = -radius;
                     offsetZ <= radius;
                     offsetZ++) {

                    mutablePosition.set(
                            basePosition.getX()
                                    + offsetX,
                            basePosition.getY(),
                            basePosition.getZ()
                                    + offsetZ
                    );

                    if (isSafeStandPosition(
                            level,
                            mutablePosition
                    )) {
                        return mutablePosition
                                .immutable();
                    }
                }
            }
        }

        /*
         * 安全な場所が見つからなかった場合は、
         * 最低限ベッドの1ブロック上へ復活させる。
         */
        return basePosition;
    }


    private static boolean isSafeStandPosition(
            ServerLevel level,
            BlockPos position
    ) {
        BlockPos belowPosition =
                position.below();

        /*
         * 足元に立てるブロックが必要。
         */
        if (level.getBlockState(
                belowPosition
        ).isAir()) {
            return false;
        }

        if (level.getBlockState(
                        belowPosition
                )
                .getCollisionShape(
                        level,
                        belowPosition
                )
                .isEmpty()) {
            return false;
        }

        if (!level.getFluidState(
                belowPosition
        ).isEmpty()) {
            return false;
        }

        /*
         * 本体と頭の位置には空間が必要。
         */
        if (!level.getBlockState(
                        position
                )
                .getCollisionShape(
                        level,
                        position
                )
                .isEmpty()) {
            return false;
        }

        return level.getBlockState(
                        position.above()
                )
                .getCollisionShape(
                        level,
                        position.above()
                )
                .isEmpty();
    }


    private StudentRespawnManager() {
    }
}