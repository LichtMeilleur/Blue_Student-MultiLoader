package com.licht_meilleur.blue_student.state;

import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;
import com.licht_meilleur.blue_student.student.StudentAiMode;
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

public final class StudentDimensionSyncManager {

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

        TransceiverWorldState transceiverState =
                TransceiverWorldState.get(server);

        for (ServerPlayer owner
                : server.getPlayerList().getPlayers()) {

            UUID ownerUuid = owner.getUUID();

            for (StudentId studentId
                    : StudentId.values()) {

                StudentWorldState.StudentData data =
                        state.getData(
                                ownerUuid,
                                studentId
                        );

                if (data == null) {
                    continue;
                }

                StudentPresenceState presence =
                        state.getPresence(
                                ownerUuid,
                                studentId
                        );

                if (presence == StudentPresenceState.RESPAWNING
                        || presence == StudentPresenceState.SLEEPING
                        || presence == StudentPresenceState.UNSUMMONED) {
                    continue;
                }

                /*
                 * トランシーバーの指示を受けている生徒は
                 * オーナーへの自動転送を行わない。
                 *
                 * Entityが未ロードの場合もSavedDataから判定する。
                 */
                TransceiverWorldState.CommandData command =
                        transceiverState.getCommand(ownerUuid);

                long studentBit = 1L << studentId.ordinal();

                if (command.hasTarget()
                        && (command.selectedMask() & studentBit) != 0L
                        && command.dimension().equals(data.dimension)) {

                    continue;
                }

                syncOne(
                        server,
                        owner,
                        studentId,
                        data,
                        state
                );
            }
        }
    }

    private static void syncOne(
            MinecraftServer server,
            ServerPlayer owner,
            StudentId studentId,
            StudentWorldState.StudentData data,
            StudentWorldState state
    ) {
        UUID ownerUuid = owner.getUUID();
        ServerLevel ownerLevel = owner.level();

        /*
         * UUID検索は記録された1次元だけに限定しません。
         * ロード済みの全次元を調べるため、dimension記録が一時的に
         * 古くても正規個体を発見できます。
         */
        AbstractStudentEntity current =
                findLoadedStudentAcrossDimensions(
                        server,
                        data.uuid
                );

        /*
         * data.dimensionは補助情報です。
         * 削除待ち旧個体や保存タイミングによって一時的に古くなる可能性があるため、
         * 正規UUIDの実体がロード済みなら実際のServerLevelを優先します。
         */
        if (current != null
                && current.level() == ownerLevel) {

            state.updatePos(
                    ownerUuid,
                    studentId,
                    ownerLevel,
                    current.blockPosition()
            );

            cleanupDuplicatesAcrossDimensions(
                    server,
                    studentId,
                    ownerUuid,
                    current
            );
            return;
        }

        BlockPos spawnPosition =
                DimensionTransferHelper.findSafeNear(
                        ownerLevel,
                        owner.blockPosition()
                );

        if (current != null && current.isAlive()) {
            if (current.isLifeLockedForGoal()) {
                return;
            }

            /*
             * 旧getOwnerPlayer実装によって別次元の所有者をオフラインと誤認し、
             * 一時的にSECURITYへ変更された個体をFOLLOWへ戻します。
             */
            if (current.getAiMode() != StudentAiMode.FOLLOW) {
                if (!current.isSecurityForcedBecauseOwnerOffline()) {
                    return;
                }

                current.setAiMode(StudentAiMode.FOLLOW);
            }

            AbstractStudentEntity moved =
                    DimensionTransferHelper.transferStudent(
                            current,
                            ownerLevel,
                            spawnPosition,
                            owner.getYRot()
                    );

            if (moved == null) {
                return;
            }

            resetAfterTransfer(moved);

            cleanupDuplicatesAcrossDimensions(
                    server,
                    studentId,
                    ownerUuid,
                    moved
            );

            return;
        }

        /*
         * 実体が未ロードでもコアに保存されたAIモードを参照します。
         * FOLLOW以外の生徒を別次元へ勝手に生成しません。
         */
        CompoundTag coreSnapshot =
                state.getCoreSnapshot(
                        ownerUuid,
                        studentId
                );

        if (coreSnapshot == null) {
            state.markMissing(
                    ownerUuid,
                    studentId,
                    ownerLevel
            );
            return;
        }

        boolean forcedSecurity =
                coreSnapshot.getBoolean(
                        "ForcedSecurityOffline"
                ).orElse(false);

        if (StudentAiMode.fromId(data.aiModeId)
                != StudentAiMode.FOLLOW
                && !forcedSecurity) {
            return;
        }

        if (forcedSecurity) {
            coreSnapshot.putBoolean(
                    "ForcedSecurityOffline",
                    false
            );
            coreSnapshot.putInt(
                    "AiMode",
                    StudentAiMode.FOLLOW.id
            );

            state.updateCoreSnapshot(
                    ownerUuid,
                    studentId,
                    coreSnapshot,
                    data.health,
                    StudentAiMode.FOLLOW.id,
                    null,
                    data.pos
            );
        }

        /*
         * ACTIVEのまま旧Entityを発見できなかった場合は、
         * 旧世代を無効化してからコアをPACKEDへ遷移させます。
         * 既にPACKEDなら、生成失敗後の再試行なので世代は進めません。
         */
        if (state.getPresence(ownerUuid, studentId)
                != StudentPresenceState.PACKED) {

            state.advanceGeneration(
                    ownerUuid,
                    studentId
            );

            state.markPacked(
                    ownerUuid,
                    studentId,
                    ownerLevel
            );
        }

        AbstractStudentEntity spawned =
                DimensionTransferHelper.spawnPackedStudent(
                        ownerLevel,
                        ownerUuid,
                        studentId,
                        spawnPosition,
                        owner.getYRot()
                );

        if (spawned == null) {
            return;
        }

        resetAfterTransfer(spawned);

        cleanupDuplicatesAcrossDimensions(
                server,
                studentId,
                ownerUuid,
                spawned
        );
    }

    private static void resetAfterTransfer(
            AbstractStudentEntity student
    ) {
        student.setDeltaMovement(Vec3.ZERO);
        student.getNavigation().stop();
        student.fallDistance = 0.0F;
        student.noFallTicks =
                Math.max(
                        student.noFallTicks,
                        20
                );
    }

    private static AbstractStudentEntity
    findLoadedStudentAcrossDimensions(
            MinecraftServer server,
            UUID entityUuid
    ) {
        if (server == null || entityUuid == null) {
            return null;
        }

        for (ServerLevel level
                : server.getAllLevels()) {

            Entity entity =
                    level.getEntity(entityUuid);

            if (entity instanceof AbstractStudentEntity student) {
                return student;
            }
        }

        return null;
    }

    /**
     * ロード済みの全次元を横断して重複を除去します。
     */
    private static void cleanupDuplicatesAcrossDimensions(
            MinecraftServer server,
            StudentId studentId,
            UUID ownerUuid,
            AbstractStudentEntity keepStudent
    ) {
        if (server == null
                || studentId == null
                || ownerUuid == null
                || keepStudent == null) {
            return;
        }

        List<AbstractStudentEntity> duplicates =
                new ArrayList<>();

        for (ServerLevel level
                : server.getAllLevels()) {

            for (Entity entity
                    : level.getAllEntities()) {

                if (!(entity instanceof AbstractStudentEntity student)
                        || student == keepStudent
                        || student.getStudentId() != studentId
                        || !ownerUuid.equals(student.getOwnerUuid())) {
                    continue;
                }

                duplicates.add(student);
            }
        }

        for (AbstractStudentEntity duplicate
                : duplicates) {

            duplicate.setPackedForDimTransfer(true);
            duplicate.stopRiding();
            duplicate.ejectPassengers();
            duplicate.getNavigation().stop();
            duplicate.setDeltaMovement(Vec3.ZERO);
            duplicate.discard();
        }
    }

    private StudentDimensionSyncManager() {
    }
}