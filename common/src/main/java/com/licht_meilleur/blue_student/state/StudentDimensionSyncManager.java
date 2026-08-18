package com.licht_meilleur.blue_student.state;

import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;
import com.licht_meilleur.blue_student.student.StudentAiMode;
import com.licht_meilleur.blue_student.student.StudentId;
import com.licht_meilleur.blue_student.student.StudentPresenceState;
import com.licht_meilleur.blue_student.util.DimensionTransferHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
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

        for (ServerPlayer owner
                : server.getPlayerList()
                .getPlayers()) {

            for (StudentId studentId
                    : StudentId.values()) {

                StudentWorldState.StudentData data =
                        state.getData(studentId);

                if (data == null) {
                    continue;
                }

                if (data.owner == null
                        || !data.owner.equals(
                        owner.getUUID()
                )) {
                    continue;
                }

                StudentPresenceState presence =
                        state.getPresence(studentId);

                /*
                 * 復活待ちと睡眠中の生徒は、
                 * プレイヤーに追従して別次元へ移動しない。
                 */
                if (presence
                        == StudentPresenceState.RESPAWNING
                        || presence
                        == StudentPresenceState.SLEEPING) {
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
        ServerLevel ownerLevel =
                owner.level();

        String ownerDimension =
                dimensionId(ownerLevel);

        /*
         * 記録上すでに同じディメンションなら、
         * 次元間転送は必要ない。
         */
        if (ownerDimension.equals(
                data.dimension
        )) {
            return;
        }

        BlockPos spawnPosition =
                DimensionTransferHelper.findSafeNear(
                        ownerLevel,
                        owner.blockPosition()
                );

        /*
         * 1. 旧ディメンションに実体がロード済みなら、
         *    同じ個体の転送を優先する。
         */
        AbstractStudentEntity found =
                findLoadedStudent(
                        server,
                        data
                );

        if (found != null
                && found.isAlive()) {

            /*
             * FOLLOWの生徒だけが次元追従処理を通る。
             */
            if (found.getAiMode()
                    == StudentAiMode.FOLLOW
                    && !found.isLifeLockedForGoal()) {

                moveFollowStudent(
                        server,
                        owner,
                        studentId,
                        found,
                        ownerLevel,
                        spawnPosition,
                        state
                );
            }

            return;
        }

        /*
         * 2. 保存済みpackedデータがあるなら、
         *    プレイヤーのいるディメンションで復元する。
         */
        if (state.isPacked(studentId)
                || state.getPacked(
                studentId
        ) != null) {

            AbstractStudentEntity spawned =
                    DimensionTransferHelper
                            .spawnPackedStudent(
                                    ownerLevel,
                                    studentId,
                                    spawnPosition,
                                    owner.getYRot()
                            );

            if (spawned != null) {
                resetAfterTransfer(spawned);

                cleanupDuplicates(
                        server,
                        studentId,
                        owner.getUUID(),
                        spawned
                );

                state.setStudent(
                        studentId,
                        spawned.getUUID(),
                        owner.getUUID(),
                        ownerLevel,
                        spawnPosition
                );

                return;
            }
        }

        /*
         * 3. 実体もpackedデータも見つからない場合。
         */
        state.markMissing(
                studentId,
                ownerLevel
        );
    }


    private static void moveFollowStudent(
            MinecraftServer server,
            ServerPlayer owner,
            StudentId studentId,
            AbstractStudentEntity sourceStudent,
            ServerLevel destinationLevel,
            BlockPos destinationPosition,
            StudentWorldState state
    ) {
        if (server == null
                || owner == null
                || studentId == null
                || sourceStudent == null
                || destinationLevel == null
                || destinationPosition == null
                || state == null) {
            return;
        }

        if (!(sourceStudent.level()
                instanceof ServerLevel sourceLevel)) {
            return;
        }

        /*
         * このメソッド自体でもFOLLOWを確認する。
         * 呼び出し側が将来変更されても、
         * FOLLOW以外が誤って転送されないようにする。
         */
        if (sourceStudent.getAiMode()
                != StudentAiMode.FOLLOW) {
            return;
        }

        if (sourceStudent.isLifeLockedForGoal()) {
            return;
        }

        /*
         * 1. 元個体の状態をNBTへ保存する。
         */
        CompoundTag packedData =
                new CompoundTag();

        sourceStudent
                .saveStudentDataToTagForTransfer(
                        packedData
                );

        /*
         * 2. ワールド共通状態へ保存する。
         *
         * 生成に失敗してもpackedDataが残るため、
         * 次回の同期tickで再試行できる。
         */
        state.setPacked(
                studentId,
                packedData
        );

        state.markPacked(
                studentId,
                sourceLevel
        );

        /*
         * 3. 元個体を安全に停止する。
         */
        sourceStudent.stopRiding();
        sourceStudent.ejectPassengers();

        sourceStudent.getNavigation()
                .stop();

        sourceStudent.setDeltaMovement(
                Vec3.ZERO
        );

        sourceStudent.fallDistance =
                0.0F;

        /*
         * discardによってStudentWorldStateが
         * MISSINGへ変更されないようにする。
         */
        sourceStudent.setPackedForDimTransfer(
                true
        );

        /*
         * 4. 元ディメンションから完全に削除する。
         *
         * 新個体を生成する前にdiscardするため、
         * 同じUUIDのEntityが別次元に並存しない。
         */
        sourceStudent.discard();

        /*
         * 5. 移動先でpacked NBTから復元する。
         */
        AbstractStudentEntity spawned =
                DimensionTransferHelper
                        .spawnPackedStudent(
                                destinationLevel,
                                studentId,
                                destinationPosition,
                                owner.getYRot()
                        );

        /*
         * 生成失敗時はpackedを消さない。
         * 次回のStudentDimensionSyncManager#tickで
         * もう一度復元を試みる。
         */
        if (spawned == null) {
            return;
        }

        spawned.setOwnerUuid(
                owner.getUUID()
        );

        resetAfterTransfer(
                spawned
        );

        /*
         * 6. 正規個体を新個体へ更新する。
         */
        state.setStudent(
                studentId,
                spawned.getUUID(),
                owner.getUUID(),
                destinationLevel,
                destinationPosition
        );

        /*
         * 新個体の生成に成功したため、
         * 転送用NBTを削除する。
         */
        state.clearPacked(
                studentId
        );

        /*
         * 過去の不具合による既存重複も整理する。
         */
        cleanupDuplicates(
                server,
                studentId,
                owner.getUUID(),
                spawned
        );
    }


    private static void resetAfterTransfer(
            AbstractStudentEntity student
    ) {
        student.setDeltaMovement(
                Vec3.ZERO
        );

        student.getNavigation().stop();
        student.fallDistance = 0.0F;
        student.noFallTicks =
                Math.max(
                        student.noFallTicks,
                        20
                );
    }


    private static AbstractStudentEntity
    findLoadedStudent(
            MinecraftServer server,
            StudentWorldState.StudentData data
    ) {
        if (data == null
                || data.uuid == null
                || data.dimension == null
                || data.dimension.isBlank()) {
            return null;
        }

        Identifier dimensionIdentifier;

        try {
            dimensionIdentifier =
                    Identifier.parse(
                            data.dimension
                    );
        } catch (Exception ignored) {
            return null;
        }

        ResourceKey<Level> dimensionKey =
                ResourceKey.create(
                        Registries.DIMENSION,
                        dimensionIdentifier
                );

        ServerLevel level =
                server.getLevel(
                        dimensionKey
                );

        if (level == null) {
            return null;
        }

        Entity entity =
                level.getEntity(
                        data.uuid
                );

        return entity
                instanceof AbstractStudentEntity student
                ? student
                : null;
    }


    private static String dimensionId(
            ServerLevel level
    ) {
        /*
         * ResourceKey#toString()は、
         *
         * ResourceKey[minecraft:dimension /
         * minecraft:overworld]
         *
         * のようなデバッグ用文字列になる場合があるため、
         * Identifierだけを保存・比較する。
         */
        return level.dimension()
                .identifier()
                .toString();
    }


    private static void cleanupDuplicates(
            MinecraftServer server,
            StudentId studentId,
            UUID ownerUuid,
            AbstractStudentEntity keepStudent
    ) {
        if (server == null
                || studentId == null
                || keepStudent == null) {
            return;
        }

        List<AbstractStudentEntity> duplicates =
                new ArrayList<>();

        for (ServerLevel level
                : server.getAllLevels()) {

            for (Entity entity
                    : level.getAllEntities()) {

                if (!(entity
                        instanceof AbstractStudentEntity student)) {
                    continue;
                }

                /*
                 * UUIDでは判定しない。
                 * 次元転送前後で同じUUIDを持つため、
                 * 実際に残すEntityインスタンスで判定する。
                 */
                if (student == keepStudent) {
                    continue;
                }

                if (student.getStudentId()
                        != studentId) {
                    continue;
                }

                UUID candidateOwner =
                        student.getOwnerUuid();

                if (ownerUuid != null
                        && candidateOwner != null
                        && !ownerUuid.equals(
                        candidateOwner
                )) {
                    continue;
                }

                duplicates.add(
                        student
                );
            }
        }

        for (AbstractStudentEntity duplicate
                : duplicates) {

            /*
             * discard時にStudentWorldStateを
             * 削除しないための保護。
             */
            duplicate.setPackedForDimTransfer(
                    true
            );

            duplicate.stopRiding();
            duplicate.ejectPassengers();

            duplicate.getNavigation()
                    .stop();

            duplicate.setDeltaMovement(
                    Vec3.ZERO
            );

            duplicate.discard();
        }
    }


    private StudentDimensionSyncManager() {
    }
}