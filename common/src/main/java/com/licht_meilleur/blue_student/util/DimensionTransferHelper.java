package com.licht_meilleur.blue_student.util;

import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;
import com.licht_meilleur.blue_student.registry.ModStudents;
import com.licht_meilleur.blue_student.state.StudentWorldState;
import com.licht_meilleur.blue_student.student.StudentId;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public final class DimensionTransferHelper {

    private static final String CORE_GENERATION_TAG =
            "CoreGeneration";

    private static final String HEALTH_TAG =
            "Health";

    private DimensionTransferHelper() {
    }

    /**
     * 同一次元なら通常テレポート、別次元なら
     * コアへ保存 → 旧実体を破棄 → 新実体を復元します。
     */
    @Nullable
    public static AbstractStudentEntity transferStudent(
            AbstractStudentEntity entity,
            ServerLevel destination,
            BlockPos position,
            float yaw
    ) {
        if (entity == null
                || destination == null
                || position == null
                || !(entity.level() instanceof ServerLevel source)) {
            return null;
        }

        if (source == destination) {
            resetPosition(
                    entity,
                    position,
                    yaw,
                    entity.getXRot()
            );
            return entity;
        }

        UUID ownerUuid = entity.getOwnerUuid();
        StudentId studentId = entity.getStudentId();

        if (ownerUuid == null || studentId == null) {
            return null;
        }

        StudentWorldState state =
                StudentWorldState.get(source.getServer());

        CompoundTag snapshot =
                createSnapshot(entity);

        /*
         * 先に世代を進めます。
         * この時点で旧チャンク側のEntityは論理的に旧世代になります。
         */
        long generation =
                state.advanceGeneration(
                        ownerUuid,
                        studentId
                );

        snapshot.putLong(
                CORE_GENERATION_TAG,
                generation
        );

        state.updateCoreSnapshot(
                ownerUuid,
                studentId,
                snapshot,
                entity.getHealth(),
                entity.getAiMode().id,
                source,
                entity.blockPosition()
        );

        state.markPacked(
                ownerUuid,
                studentId,
                source
        );

        prepareForRemoval(entity);
        entity.setPackedForDimTransfer(true);
        entity.discard();

        return spawnPackedStudent(
                destination,
                ownerUuid,
                studentId,
                position,
                yaw
        );
    }

    public static BlockPos findSafeNear(
            ServerLevel world,
            BlockPos base
    ) {
        BlockPos.MutableBlockPos mutable =
                new BlockPos.MutableBlockPos();

        for (int radius = 0; radius <= 2; radius++) {
            for (int offsetY = -2; offsetY <= 2; offsetY++) {
                for (int offsetX = -radius;
                     offsetX <= radius;
                     offsetX++) {
                    for (int offsetZ = -radius;
                         offsetZ <= radius;
                         offsetZ++) {

                        mutable.set(
                                base.getX() + offsetX,
                                base.getY() + offsetY,
                                base.getZ() + offsetZ
                        );

                        if (isSafeStandPos(world, mutable)) {
                            return mutable.immutable();
                        }
                    }
                }
            }
        }

        return base.above();
    }

    /**
     * Entityをコアへ退避して破棄します。
     */
    public static void packStudent(
            AbstractStudentEntity entity,
            ServerLevel currentWorld
    ) {
        if (entity == null
                || currentWorld == null
                || entity.level().isClientSide()
                || entity.isPackedForDimTransfer()) {
            return;
        }

        UUID ownerUuid = entity.getOwnerUuid();
        StudentId studentId = entity.getStudentId();

        if (ownerUuid == null || studentId == null) {
            return;
        }

        StudentWorldState state =
                StudentWorldState.get(
                        currentWorld.getServer()
                );

        CompoundTag snapshot =
                createSnapshot(entity);

        long generation =
                state.advanceGeneration(
                        ownerUuid,
                        studentId
                );

        snapshot.putLong(
                CORE_GENERATION_TAG,
                generation
        );

        state.updateCoreSnapshot(
                ownerUuid,
                studentId,
                snapshot,
                entity.getHealth(),
                entity.getAiMode().id,
                currentWorld,
                entity.blockPosition()
        );

        state.markPacked(
                ownerUuid,
                studentId,
                currentWorld
        );

        prepareForRemoval(entity);
        entity.setPackedForDimTransfer(true);
        entity.discard();
    }

    /**
     * owner UUID付きコアから復元します。
     * コアNBTは復元後も定期バックアップとして保持します。
     */
    @Nullable
    public static AbstractStudentEntity spawnPackedStudent(
            ServerLevel destination,
            UUID ownerUuid,
            StudentId studentId,
            BlockPos spawnPosition,
            float yaw
    ) {
        if (destination == null
                || ownerUuid == null
                || studentId == null
                || spawnPosition == null) {
            return null;
        }

        StudentWorldState state =
                StudentWorldState.get(
                        destination.getServer()
                );

        CompoundTag snapshot =
                state.getCoreSnapshot(
                        ownerUuid,
                        studentId
                );

        if (snapshot == null) {
            return null;
        }

        long generation =
                Math.max(
                        1L,
                        state.getGeneration(
                                ownerUuid,
                                studentId
                        )
                );

        snapshot.putLong(
                CORE_GENERATION_TAG,
                generation
        );

        AbstractStudentEntity student =
                createStudent(
                        studentId,
                        destination
                );

        if (student == null) {
            return null;
        }

        student.loadStudentDataFromTagForTransfer(
                snapshot
        );

        /*
         * 古いNBTにOwnerが無い場合も必ず正しい所有者を設定します。
         */
        if (student.getOwnerUuid() == null) {
            student.setOwnerUuid(ownerUuid);
        }

        if (!ownerUuid.equals(student.getOwnerUuid())) {
            return null;
        }

        float storedHealth =
                snapshot.getFloat(HEALTH_TAG)
                        .orElse(
                                state.getData(
                                        ownerUuid,
                                        studentId
                                ).health
                        );

        student.setHealth(
                Math.max(
                        0.01F,
                        Math.min(
                                storedHealth,
                                student.getMaxHealth()
                        )
                )
        );

        resetPosition(
                student,
                spawnPosition,
                yaw,
                0.0F
        );

        if (!destination.addFreshEntity(student)) {
            return null;
        }

        student.setPackedForDimTransfer(false);

        state.setStudent(
                studentId,
                student.getUUID(),
                ownerUuid,
                destination,
                spawnPosition
        );

        state.updateCoreSnapshot(
                ownerUuid,
                studentId,
                snapshot,
                student.getHealth(),
                student.getAiMode().id,
                destination,
                spawnPosition
        );

        return student;
    }

    /**
     * 旧呼び出し箇所を段階移行するための互換オーバーロードです。
     */
    @Deprecated
    @Nullable
    public static AbstractStudentEntity spawnPackedStudent(
            ServerLevel destination,
            StudentId studentId,
            BlockPos spawnPosition,
            float yaw
    ) {
        StudentWorldState.StudentData data =
                StudentWorldState.get(
                        destination.getServer()
                ).getData(studentId);

        if (data == null || data.owner == null) {
            return null;
        }

        return spawnPackedStudent(
                destination,
                data.owner,
                studentId,
                spawnPosition,
                yaw
        );
    }

    /**
     * 生存中Entityの内容をコアへ更新します。
     */
    public static void updateCoreSnapshot(
            AbstractStudentEntity entity,
            ServerLevel level
    ) {
        if (entity == null
                || level == null
                || entity.getOwnerUuid() == null) {
            return;
        }

        StudentWorldState state =
                StudentWorldState.get(level);

        CompoundTag snapshot =
                createSnapshot(entity);

        snapshot.putLong(
                CORE_GENERATION_TAG,
                state.getGeneration(
                        entity.getOwnerUuid(),
                        entity.getStudentId()
                )
        );

        state.updateCoreSnapshot(
                entity.getOwnerUuid(),
                entity.getStudentId(),
                snapshot,
                entity.getHealth(),
                entity.getAiMode().id,
                level,
                entity.blockPosition()
        );
    }

    @Nullable
    public static AbstractStudentEntity createStudent(
            StudentId id,
            ServerLevel destination
    ) {
        Entity raw = switch (id) {
            case SHIROKO -> ModStudents.SHIROKO.create(
                    destination,
                    EntitySpawnReason.LOAD
            );
            case HOSHINO -> ModStudents.HOSHINO.create(
                    destination,
                    EntitySpawnReason.LOAD
            );
            case HINA -> ModStudents.HINA.create(
                    destination,
                    EntitySpawnReason.LOAD
            );
            case ALICE -> ModStudents.ALICE.create(
                    destination,
                    EntitySpawnReason.LOAD
            );
            case KISAKI -> ModStudents.KISAKI.create(
                    destination,
                    EntitySpawnReason.LOAD
            );
            case MARIE -> ModStudents.MARIE.create(
                    destination,
                    EntitySpawnReason.LOAD
            );
            case HIKARI -> ModStudents.HIKARI.create(
                    destination,
                    EntitySpawnReason.LOAD
            );
            case NOZOMI -> ModStudents.NOZOMI.create(
                    destination,
                    EntitySpawnReason.LOAD
            );
            case MIYU -> ModStudents.MIYU.create(
                    destination,
                    EntitySpawnReason.LOAD
            );
        };

        return raw instanceof AbstractStudentEntity student
                ? student
                : null;
    }

    private static CompoundTag createSnapshot(
            AbstractStudentEntity entity
    ) {
        CompoundTag snapshot =
                new CompoundTag();

        entity.saveStudentDataToTagForTransfer(
                snapshot
        );

        snapshot.putFloat(
                HEALTH_TAG,
                entity.getHealth()
        );

        return snapshot;
    }

    private static void prepareForRemoval(
            AbstractStudentEntity entity
    ) {
        entity.stopRiding();
        entity.ejectPassengers();
        entity.getNavigation().stop();
        entity.setDeltaMovement(Vec3.ZERO);
        entity.fallDistance = 0.0F;
    }

    private static void resetPosition(
            AbstractStudentEntity entity,
            BlockPos position,
            float yaw,
            float pitch
    ) {
        entity.setPos(
                position.getX() + 0.5D,
                position.getY(),
                position.getZ() + 0.5D
        );
        entity.setYRot(yaw);
        entity.setXRot(pitch);
        entity.setDeltaMovement(Vec3.ZERO);
        entity.getNavigation().stop();
        entity.fallDistance = 0.0F;
        entity.noFallTicks =
                Math.max(
                        entity.noFallTicks,
                        20
                );
    }

    private static boolean isSafeStandPos(
            ServerLevel world,
            BlockPos position
    ) {
        BlockPos below = position.below();

        if (world.getBlockState(below).isAir()) {
            return false;
        }

        if (world.getBlockState(below)
                .getCollisionShape(world, below)
                .isEmpty()) {
            return false;
        }

        if (!world.getFluidState(below).isEmpty()) {
            return false;
        }

        if (!world.getBlockState(position)
                .getCollisionShape(world, position)
                .isEmpty()) {
            return false;
        }

        return world.getBlockState(position.above())
                .getCollisionShape(world, position.above())
                .isEmpty();
    }
}