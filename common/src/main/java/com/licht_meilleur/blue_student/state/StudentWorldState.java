package com.licht_meilleur.blue_student.state;

import com.licht_meilleur.blue_student.student.StudentForm;
import com.licht_meilleur.blue_student.student.StudentId;
import com.licht_meilleur.blue_student.student.StudentPresenceState;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * 全生徒の永続的なコア情報を管理します。
 *
 * <p>実体Entityやチャンクを正本にせず、所有者UUIDとStudentIdの組み合わせを
 * 一意なキーとして、オーバーワールドのSavedDataへ保存します。</p>
 */
public final class StudentWorldState extends SavedData {

    private static final String NAME =
            "blue_student_state";

    /**
     * 0～1: StudentIdだけをキーにした旧形式。
     * 2: owner UUID + StudentIdのコア形式。
     */
    public static final int CURRENT_DATA_VERSION = 2;

    private static final String CORE_KEY_SEPARATOR =
            "|";

    private final Map<String, StudentData> studentByCoreKey;

    private static final Codec<StudentData> STUDENT_DATA_CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                            Codec.STRING
                                    .optionalFieldOf("studentId", "")
                                    .forGetter(data -> safeString(data.studentId)),

                            Codec.STRING
                                    .xmap(UUID::fromString, UUID::toString)
                                    .optionalFieldOf("owner")
                                    .forGetter(data -> Optional.ofNullable(data.owner)),

                            Codec.STRING
                                    .xmap(UUID::fromString, UUID::toString)
                                    .optionalFieldOf("uuid")
                                    .forGetter(data -> Optional.ofNullable(data.uuid)),

                            Codec.STRING
                                    .optionalFieldOf("dimension", "minecraft:overworld")
                                    .forGetter(data -> defaultDimension(data.dimension)),

                            Codec.LONG
                                    .optionalFieldOf("pos")
                                    .forGetter(data -> optionalPos(data.pos)),

                            Codec.LONG
                                    .optionalFieldOf("bed")
                                    .forGetter(data -> optionalPos(data.bed)),

                            Codec.STRING
                                    .optionalFieldOf("form", "normal")
                                    .forGetter(data -> defaultForm(data.form)),

                            Codec.STRING
                                    .optionalFieldOf(
                                            "presence",
                                            StudentPresenceState.UNSUMMONED.asString()
                                    )
                                    .forGetter(data -> defaultPresence(data.presence)),

                            Codec.LONG
                                    .optionalFieldOf("lastSeenGameTime", 0L)
                                    .forGetter(data -> data.lastSeenGameTime),

                            Codec.LONG
                                    .optionalFieldOf("respawnReadyGameTime", 0L)
                                    .forGetter(data -> data.respawnReadyGameTime),

                            Codec.LONG
                                    .optionalFieldOf("generation", 0L)
                                    .forGetter(data -> data.generation),

                            Codec.FLOAT
                                    .optionalFieldOf("health", 20.0F)
                                    .forGetter(data -> data.health),

                            Codec.INT
                                    .optionalFieldOf("aiModeId", 0)
                                    .forGetter(data -> data.aiModeId),

                            CompoundTag.CODEC
                                    .optionalFieldOf("coreNbt")
                                    .forGetter(data ->
                                            data.coreNbt == null
                                                    ? Optional.empty()
                                                    : Optional.of(data.coreNbt)
                                    )
                    ).apply(
                            instance,
                            (
                                    studentId,
                                    owner,
                                    uuid,
                                    dimension,
                                    pos,
                                    bed,
                                    form,
                                    presence,
                                    lastSeen,
                                    respawnReady,
                                    generation,
                                    health,
                                    aiModeId,
                                    coreNbt
                            ) -> new StudentData(
                                    studentId,
                                    owner.orElse(null),
                                    uuid.orElse(null),
                                    dimension,
                                    pos.map(BlockPos::of).orElse(null),
                                    bed.map(BlockPos::of).orElse(null),
                                    form,
                                    presence,
                                    lastSeen,
                                    respawnReady,
                                    generation,
                                    health,
                                    aiModeId,
                                    coreNbt.map(CompoundTag::copy).orElse(null)
                            )
                    )
            );

    /**
     * packedNbtとpackedFlagsは旧ワールド読み込み専用です。
     * 新形式ではStudentData.coreNbtとpresenceへ統合します。
     */
    private static final Codec<StudentWorldState> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                            Codec.INT
                                    .optionalFieldOf("dataVersion", 0)
                                    .forGetter(state -> CURRENT_DATA_VERSION),

                            Codec.unboundedMap(
                                            Codec.STRING,
                                            STUDENT_DATA_CODEC
                                    )
                                    .optionalFieldOf("students", Map.of())
                                    .forGetter(state -> state.studentByCoreKey),

                            Codec.unboundedMap(
                                            Codec.STRING,
                                            CompoundTag.CODEC
                                    )
                                    .optionalFieldOf("packedNbt", Map.of())
                                    .forGetter(state ->
                                            Map.<String, CompoundTag>of()
                                    ),

                            Codec.unboundedMap(
                                            Codec.STRING,
                                            Codec.BOOL
                                    )
                                    .optionalFieldOf("packedFlags", Map.of())
                                    .forGetter(state ->
                                            Map.<String, Boolean>of()
                                    )
                    ).apply(
                            instance,
                            StudentWorldState::new
                    )
            );

    private static final SavedDataType<StudentWorldState> TYPE =
            new SavedDataType<>(
                    Identifier.fromNamespaceAndPath(
                            "blue_student",
                            NAME
                    ),
                    StudentWorldState::new,
                    CODEC,
                    null
            );

    public StudentWorldState() {
        this.studentByCoreKey =
                new HashMap<>();
    }

    private StudentWorldState(
            int loadedDataVersion,
            Map<String, StudentData> loadedStudents,
            Map<String, CompoundTag> legacyPackedNbt,
            Map<String, Boolean> legacyPackedFlags
    ) {
        this.studentByCoreKey =
                new HashMap<>();

        migrateLoadedData(
                loadedDataVersion,
                loadedStudents,
                legacyPackedNbt,
                legacyPackedFlags
        );
    }

    public static StudentWorldState get(
            ServerLevel anyLevel
    ) {
        return get(anyLevel.getServer());
    }

    public static StudentWorldState get(
            MinecraftServer server
    ) {
        return server.overworld()
                .getDataStorage()
                .computeIfAbsent(TYPE);
    }

    /* --------------------------------------------------------------------- */
    /* owner UUID + StudentIdを使用する新しいコアAPI                         */
    /* --------------------------------------------------------------------- */

    public boolean hasStudent(
            UUID ownerUuid,
            StudentId studentId
    ) {

        StudentData data =
                getData(
                        ownerUuid,
                        studentId
                );

        if (data == null) {

            return false;
        }

        return StudentPresenceState.fromKey(
                data.presence
        ) != StudentPresenceState.UNSUMMONED;
    }

    public StudentData getData(
            UUID ownerUuid,
            StudentId studentId
    ) {

        if (ownerUuid == null || studentId == null) {
            return null;
        }

        StudentData data =
                studentByCoreKey.get(
                        coreKey(ownerUuid, studentId)
                );

        if (data == null) {
            return null;
        }

        if (!ownerUuid.equals(data.owner)) {
            return null;
        }

        return data;
    }

    public UUID getStudentUuid(
            UUID ownerUuid,
            StudentId studentId
    ) {
        StudentData data =
                getData(ownerUuid, studentId);

        return data == null
                ? null
                : data.uuid;
    }

    public long getGeneration(
            UUID ownerUuid,
            StudentId studentId
    ) {
        StudentData data =
                getData(ownerUuid, studentId);

        return data == null
                ? 0L
                : data.generation;
    }

    /**
     * 転送や再生成を開始する直前に呼びます。
     * 旧チャンクに残ったEntityは、世代番号が一致しなくなるため無効になります。
     */
    public long advanceGeneration(
            UUID ownerUuid,
            StudentId studentId
    ) {
        StudentData data =
                getOrCreate(ownerUuid, studentId);

        data.generation =
                Math.max(1L, data.generation + 1L);

        setDirty();
        return data.generation;
    }

    public boolean isCurrentEntity(
            UUID ownerUuid,
            StudentId studentId,
            UUID entityUuid,
            long entityGeneration
    ) {
        if (entityUuid == null) {
            return false;
        }

        StudentData data =
                getData(ownerUuid, studentId);

        return data != null
                && data.uuid != null
                && data.uuid.equals(entityUuid)
                && data.generation == entityGeneration;
    }

    public void setStudent(
            StudentId studentId,
            UUID entityUuid,
            UUID ownerUuid,
            ServerLevel level,
            BlockPos position
    ) {
        if (studentId == null
                || ownerUuid == null
                || level == null) {
            return;
        }

        for (StudentData existing : studentByCoreKey.values()) {

            if (!studentId.asString().equals(existing.studentId)) {
                continue;
            }

            if (StudentPresenceState.fromKey(existing.presence)
                    == StudentPresenceState.UNSUMMONED) {

                continue;
            }

            if (!ownerUuid.equals(existing.owner)) {

                System.out.println(
                        "[STUDENT-LIFE] BLOCK_DUPLICATE_REGISTRATION"
                                + " Student=" + studentId.asString()
                                + " ExistingOwner=" + existing.owner
                                + " RequestedOwner=" + ownerUuid
                                + " ExistingUUID=" + existing.uuid
                                + " RequestedUUID=" + entityUuid
                );

                return;
            }
        }

        StudentData data =
                getOrCreate(ownerUuid, studentId);

        data.uuid = entityUuid;
        data.dimension = dimensionId(level);
        data.pos = position;
        data.presence = StudentPresenceState.ACTIVE.asString();
        data.lastSeenGameTime = level.getGameTime();
        data.respawnReadyGameTime = 0L;

        if (data.generation <= 0L) {
            data.generation = 1L;
        }

        setDirty();
    }

    public void updatePos(
            UUID ownerUuid,
            StudentId studentId,
            ServerLevel level,
            BlockPos position
    ) {

        StudentData data =
                getData(
                        ownerUuid,
                        studentId
                );

        if (data == null || level == null) {

            return;
        }

        data.dimension =
                dimensionId(level);

        data.pos = position;

        data.lastSeenGameTime =
                level.getGameTime();

        /*
         * 位置更新によって復活・睡眠状態を
         * 上書きしない。
         */
        StudentPresenceState presence =
                StudentPresenceState.fromKey(
                        data.presence
                );

        if (presence == StudentPresenceState.MISSING) {

            data.presence =
                    StudentPresenceState.ACTIVE.asString();
        }

        setDirty();
    }

    public void updateCoreSnapshot(
            UUID ownerUuid,
            StudentId studentId,
            CompoundTag snapshot,
            float health,
            int aiModeId,
            ServerLevel level,
            BlockPos position
    ) {
        if (ownerUuid == null
                || studentId == null
                || snapshot == null) {
            return;
        }

        StudentData data =
                getData(ownerUuid, studentId);

        if (data == null) {
            return;
        }

        data.coreNbt = snapshot.copy();
        data.health = Math.max(0.0F, health);
        data.aiModeId = aiModeId;

        if (level != null) {
            data.dimension = dimensionId(level);
            data.lastSeenGameTime = level.getGameTime();
        }

        if (position != null) {
            data.pos = position;
        }

        setDirty();
    }

    public CompoundTag getCoreSnapshot(
            UUID ownerUuid,
            StudentId studentId
    ) {
        StudentData data =
                getData(ownerUuid, studentId);

        return data == null || data.coreNbt == null
                ? null
                : data.coreNbt.copy();
    }

    public void markMissing(
            UUID ownerUuid,
            StudentId studentId,
            ServerLevel level
    ) {
        StudentData data =
                getData(ownerUuid, studentId);

        if (data == null || level == null) {
            return;
        }

        data.presence = StudentPresenceState.MISSING.asString();
        data.lastSeenGameTime = level.getGameTime();

        setDirty();
    }

    public void markPacked(
            UUID ownerUuid,
            StudentId studentId,
            ServerLevel level
    ) {
        StudentData data =
                getData(ownerUuid, studentId);

        if (data == null
                || data.coreNbt == null
                || level == null) {
            return;
        }

        data.presence = StudentPresenceState.PACKED.asString();
        data.lastSeenGameTime = level.getGameTime();

        setDirty();
    }

    public void markRespawning(
            UUID ownerUuid,
            StudentId studentId,
            ServerLevel level,
            long delayTicks
    ) {
        StudentData data =
                getData(ownerUuid, studentId);

        if (data == null || level == null) {
            return;
        }

        data.presence = StudentPresenceState.RESPAWNING.asString();
        data.lastSeenGameTime = level.getGameTime();
        data.respawnReadyGameTime =
                level.getGameTime()
                        + Math.max(0L, delayTicks);

        setDirty();
    }

    public void markSleeping(
            UUID ownerUuid,
            StudentId studentId,
            ServerLevel level
    ) {
        StudentData data =
                getData(ownerUuid, studentId);

        if (data == null || level == null) {
            return;
        }

        data.presence = StudentPresenceState.SLEEPING.asString();
        data.lastSeenGameTime = level.getGameTime();

        setDirty();
    }

    public StudentPresenceState getPresence(
            UUID ownerUuid,
            StudentId studentId
    ) {
        StudentData data =
                getData(ownerUuid, studentId);

        return data == null
                ? StudentPresenceState.UNSUMMONED
                : StudentPresenceState.fromKey(data.presence);
    }

    public boolean isRespawnReady(
            UUID ownerUuid,
            StudentId studentId,
            ServerLevel level
    ) {
        StudentData data =
                getData(ownerUuid, studentId);

        return data != null
                && level != null
                && getPresence(ownerUuid, studentId)
                == StudentPresenceState.RESPAWNING
                && level.getGameTime()
                >= data.respawnReadyGameTime;
    }

    public void setBed(
            UUID ownerUuid,
            StudentId studentId,
            BlockPos bedPosition
    ) {
        StudentData data =
                getData(ownerUuid, studentId);

        if (data == null) {
            return;
        }

        data.bed = bedPosition;
        setDirty();
    }

    public BlockPos getBed(
            UUID ownerUuid,
            StudentId studentId
    ) {
        StudentData data =
                getData(ownerUuid, studentId);

        return data == null
                ? null
                : data.bed;
    }

    public void clearBed(
            UUID ownerUuid,
            StudentId studentId
    ) {
        StudentData data =
                getData(ownerUuid, studentId);

        if (data == null) {
            return;
        }

        data.bed = null;
        setDirty();
    }

    public StudentForm getForm(
            UUID ownerUuid,
            StudentId studentId
    ) {
        StudentData data =
                getData(ownerUuid, studentId);

        return data == null
                ? StudentForm.NORMAL
                : StudentForm.fromKey(data.form);
    }

    public void setForm(
            UUID ownerUuid,
            StudentId studentId,
            StudentForm form
    ) {
        StudentData data =
                getData(ownerUuid, studentId);

        if (data == null || form == null) {
            return;
        }

        data.form = form.asString();
        setDirty();
    }

    public boolean isPacked(
            UUID ownerUuid,
            StudentId studentId
    ) {
        StudentData data =
                getData(ownerUuid, studentId);

        return data != null
                && data.coreNbt != null
                && getPresence(ownerUuid, studentId)
                == StudentPresenceState.PACKED;
    }

    public void clearCoreSnapshot(
            UUID ownerUuid,
            StudentId studentId
    ) {
        StudentData data =
                getData(ownerUuid, studentId);

        if (data == null) {
            return;
        }

        data.coreNbt = null;
        setDirty();
    }

    public void clearStudent(
            UUID ownerUuid,
            StudentId studentId
    ) {
        if (ownerUuid == null || studentId == null) {
            return;
        }

        studentByCoreKey.remove(
                coreKey(ownerUuid, studentId)
        );

        setDirty();
    }

    public void clearAll() {
        studentByCoreKey.clear();
        setDirty();
    }

    public Map<String, StudentData> getAllCoresView() {
        return Map.copyOf(studentByCoreKey);
    }

    /* --------------------------------------------------------------------- */
    /* 段階移行用の旧API                                                     */
    /*                                                                       */
    /* 新しい処理では必ずowner UUID付きのAPIを使用してください。             */
    /* --------------------------------------------------------------------- */

    public boolean hasStudent(StudentId studentId) {

        if (studentId == null) {
            return false;
        }

        String id = studentId.asString();

        for (StudentData data : studentByCoreKey.values()) {

            if (!id.equals(data.studentId)) {
                continue;
            }

            if (StudentPresenceState.fromKey(data.presence)
                    != StudentPresenceState.UNSUMMONED) {

                return true;
            }
        }

        return false;
    }


    @Deprecated
    public StudentData getData(StudentId studentId) {
        return findFirst(studentId);
    }

    @Deprecated
    public UUID getStudentUuid(StudentId studentId) {
        StudentData data = findFirst(studentId);
        return data == null ? null : data.uuid;
    }

    @Deprecated
    public void updatePos(
            StudentId studentId,
            ServerLevel level,
            BlockPos position
    ) {
        StudentData data = findFirst(studentId);
        if (data != null) {
            updatePos(data.owner, studentId, level, position);
        }
    }

    @Deprecated
    public void markMissing(
            StudentId studentId,
            ServerLevel level
    ) {
        StudentData data = findFirst(studentId);
        if (data != null) {
            markMissing(data.owner, studentId, level);
        }
    }

    @Deprecated
    public void markPacked(
            StudentId studentId,
            ServerLevel level
    ) {
        StudentData data = findFirst(studentId);
        if (data != null) {
            markPacked(data.owner, studentId, level);
        }
    }

    @Deprecated
    public void markRespawning(
            StudentId studentId,
            ServerLevel level,
            long delayTicks
    ) {
        StudentData data = findFirst(studentId);
        if (data != null) {
            markRespawning(data.owner, studentId, level, delayTicks);
        }
    }

    @Deprecated
    public void markSleeping(
            StudentId studentId,
            ServerLevel level
    ) {
        StudentData data = findFirst(studentId);
        if (data != null) {
            markSleeping(data.owner, studentId, level);
        }
    }

    @Deprecated
    public StudentPresenceState getPresence(
            StudentId studentId
    ) {
        StudentData data = findFirst(studentId);
        return data == null
                ? StudentPresenceState.UNSUMMONED
                : StudentPresenceState.fromKey(data.presence);
    }

    @Deprecated
    public boolean isRespawnReady(
            StudentId studentId,
            ServerLevel level
    ) {
        StudentData data = findFirst(studentId);
        return data != null
                && isRespawnReady(data.owner, studentId, level);
    }

    @Deprecated
    public void setBed(
            StudentId studentId,
            BlockPos bedPosition
    ) {
        StudentData data = findFirst(studentId);
        if (data != null) {
            setBed(data.owner, studentId, bedPosition);
        }
    }

    @Deprecated
    public BlockPos getBed(StudentId studentId) {
        StudentData data = findFirst(studentId);
        return data == null ? null : data.bed;
    }

    @Deprecated
    public void clearBed(StudentId studentId) {
        StudentData data = findFirst(studentId);
        if (data != null) {
            clearBed(data.owner, studentId);
        }
    }

    @Deprecated
    public void clearStudent(StudentId studentId) {
        StudentData data = findFirst(studentId);
        if (data != null && data.owner != null) {
            clearStudent(data.owner, studentId);
        }
    }

    @Deprecated
    public void setPacked(
            StudentId studentId,
            CompoundTag nbt
    ) {
        StudentData data = findFirst(studentId);
        if (data == null || nbt == null) {
            return;
        }

        data.coreNbt = nbt.copy();
        setDirty();
    }

    @Deprecated
    public CompoundTag getPacked(StudentId studentId) {
        StudentData data = findFirst(studentId);
        return data == null || data.coreNbt == null
                ? null
                : data.coreNbt.copy();
    }

    @Deprecated
    public void clearPacked(StudentId studentId) {
        StudentData data = findFirst(studentId);
        if (data != null) {
            data.coreNbt = null;
            setDirty();
        }
    }

    /**
     * falseは定期バックアップ用の旧呼び出しと互換にするため何もしません。
     */
    @Deprecated
    public void setPackedFlag(
            StudentId studentId,
            boolean packed
    ) {
        if (!packed) {
            return;
        }

        StudentData data = findFirst(studentId);
        if (data != null && data.coreNbt != null) {
            data.presence = StudentPresenceState.PACKED.asString();
            setDirty();
        }
    }

    @Deprecated
    public boolean isPacked(StudentId studentId) {
        StudentData data = findFirst(studentId);
        return data != null
                && data.coreNbt != null
                && StudentPresenceState.fromKey(data.presence)
                == StudentPresenceState.PACKED;
    }

    @Deprecated
    public StudentForm getForm(StudentId studentId) {
        StudentData data = findFirst(studentId);
        return data == null
                ? StudentForm.NORMAL
                : StudentForm.fromKey(data.form);
    }

    @Deprecated
    public void setForm(
            StudentId studentId,
            StudentForm form
    ) {
        StudentData data = findFirst(studentId);
        if (data != null && form != null) {
            data.form = form.asString();
            setDirty();
        }
    }

    @Deprecated
    public Map<String, StudentData> getAllStudentsView() {
        return getAllCoresView();
    }

    /* --------------------------------------------------------------------- */
    /* 内部処理                                                              */
    /* --------------------------------------------------------------------- */

    private StudentData getOrCreate(
            UUID ownerUuid,
            StudentId studentId
    ) {
        String key =
                coreKey(ownerUuid, studentId);

        StudentData existing =
                studentByCoreKey.get(key);

        if (existing != null) {
            return existing;
        }

        /*
         * ownerを持たない旧形式データが残っていれば、
         * 新しいowner付きキーへ付け替えます。
         */
        Map.Entry<String, StudentData> legacyEntry =
                findLegacyEntry(studentId);

        if (legacyEntry != null) {
            StudentData legacy = legacyEntry.getValue();
            studentByCoreKey.remove(legacyEntry.getKey());
            legacy.owner = ownerUuid;
            legacy.studentId = studentId.asString();

            if (legacy.generation <= 0L) {
                legacy.generation = 1L;
            }

            studentByCoreKey.put(key, legacy);
            setDirty();
            return legacy;
        }

        StudentData created =
                StudentData.create(
                        ownerUuid,
                        studentId
                );

        studentByCoreKey.put(key, created);
        setDirty();
        return created;
    }

    private StudentData findFirst(
            StudentId studentId
    ) {
        if (studentId == null) {
            return null;
        }

        String id = studentId.asString();

        for (StudentData data : studentByCoreKey.values()) {
            if (id.equals(data.studentId)) {
                return data;
            }
        }

        return null;
    }

    private Map.Entry<String, StudentData> findLegacyEntry(
            StudentId studentId
    ) {
        String id = studentId.asString();

        for (Map.Entry<String, StudentData> entry
                : studentByCoreKey.entrySet()) {
            StudentData data = entry.getValue();

            if (id.equals(data.studentId)
                    && data.owner == null) {
                return entry;
            }
        }

        return null;
    }

    private void migrateLoadedData(
            int loadedDataVersion,
            Map<String, StudentData> loadedStudents,
            Map<String, CompoundTag> legacyPackedNbt,
            Map<String, Boolean> legacyPackedFlags
    ) {
        boolean changed =
                loadedDataVersion < CURRENT_DATA_VERSION;

        for (Map.Entry<String, StudentData> entry
                : loadedStudents.entrySet()) {
            String loadedKey = entry.getKey();
            StudentData data = entry.getValue();

            if (data.studentId == null
                    || data.studentId.isBlank()) {
                data.studentId = studentIdFromLoadedKey(loadedKey);
                changed = true;
            }

            CompoundTag legacyNbt =
                    legacyPackedNbt.get(data.studentId);

            if (data.coreNbt == null
                    && legacyNbt != null) {
                data.coreNbt = legacyNbt.copy();
                changed = true;
            }

            if (Boolean.TRUE.equals(
                    legacyPackedFlags.get(data.studentId)
            )) {
                data.presence = StudentPresenceState.PACKED.asString();
                changed = true;
            }

            if (data.generation <= 0L
                    && data.uuid != null) {
                data.generation = 1L;
                changed = true;
            }

            String migratedKey =
                    data.owner == null
                            ? legacyKey(data.studentId)
                            : coreKey(data.owner, data.studentId);

            studentByCoreKey.put(migratedKey, data);
        }

        if (changed) {
            setDirty();
        }
    }

    private static String coreKey(
            UUID ownerUuid,
            StudentId studentId
    ) {
        return coreKey(
                ownerUuid,
                studentId.asString()
        );
    }

    private static String coreKey(
            UUID ownerUuid,
            String studentId
    ) {
        return ownerUuid
                + CORE_KEY_SEPARATOR
                + studentId;
    }

    private static String legacyKey(
            String studentId
    ) {
        return "legacy"
                + CORE_KEY_SEPARATOR
                + studentId;
    }

    private static String studentIdFromLoadedKey(
            String loadedKey
    ) {
        int separator =
                loadedKey.lastIndexOf(
                        CORE_KEY_SEPARATOR
                );

        return separator >= 0
                ? loadedKey.substring(separator + 1)
                : loadedKey;
    }

    private static Optional<Long> optionalPos(
            BlockPos position
    ) {
        return position == null
                ? Optional.empty()
                : Optional.of(position.asLong());
    }

    private static String safeString(String value) {
        return value == null ? "" : value;
    }

    private static String defaultDimension(String value) {
        return value == null || value.isBlank()
                ? "minecraft:overworld"
                : value;
    }

    private static String defaultForm(String value) {
        return value == null || value.isBlank()
                ? "normal"
                : value;
    }

    private static String defaultPresence(String value) {
        return value == null || value.isBlank()
                ? StudentPresenceState.UNSUMMONED.asString()
                : value;
    }

    private static String dimensionId(
            ServerLevel level
    ) {
        return level.dimension()
                .identifier()
                .toString();
    }

    public static final class StudentData {

        public String studentId;
        public UUID owner;
        public UUID uuid;
        public String dimension;
        public BlockPos pos;
        public BlockPos bed;
        public String form;
        public String presence;
        public long lastSeenGameTime;
        public long respawnReadyGameTime;

        /** 現在有効なEntityの世代番号。 */
        public long generation;

        /** Entityが未ロードでも保持する体力。 */
        public float health;

        /** StudentAiMode.idを保存します。 */
        public int aiModeId;

        /** インベントリ・装備・弾数などを含むEntity復元用スナップショット。 */
        public CompoundTag coreNbt;

        public StudentData(
                String studentId,
                UUID owner,
                UUID uuid,
                String dimension,
                BlockPos pos,
                BlockPos bed,
                String form,
                String presence,
                long lastSeenGameTime,
                long respawnReadyGameTime,
                long generation,
                float health,
                int aiModeId,
                CompoundTag coreNbt
        ) {
            this.studentId = safeString(studentId);
            this.owner = owner;
            this.uuid = uuid;
            this.dimension = defaultDimension(dimension);
            this.pos = pos;
            this.bed = bed;
            this.form = defaultForm(form);
            this.presence = defaultPresence(presence);
            this.lastSeenGameTime = lastSeenGameTime;
            this.respawnReadyGameTime = respawnReadyGameTime;
            this.generation = Math.max(0L, generation);
            this.health = Math.max(0.0F, health);
            this.aiModeId = aiModeId;
            this.coreNbt = coreNbt == null
                    ? null
                    : coreNbt.copy();
        }

        private static StudentData create(
                UUID ownerUuid,
                StudentId studentId
        ) {
            return new StudentData(
                    studentId.asString(),
                    ownerUuid,
                    null,
                    "minecraft:overworld",
                    null,
                    null,
                    "normal",
                    StudentPresenceState.UNSUMMONED.asString(),
                    0L,
                    0L,
                    0L,
                    20.0F,
                    0,
                    null
            );
        }
    }

    /**
     * 指定プレイヤーが召喚済みの生徒を取得する。
     * チャンクの読み込み状態には依存しない。
     */
    public long getOwnedStudentMask(UUID ownerUuid) {
        if (ownerUuid == null) {
            return 0L;
        }

        long mask = 0L;

        for (StudentData data : studentByCoreKey.values()) {
            if (!ownerUuid.equals(data.owner)) {
                continue;
            }

            StudentPresenceState presence =
                    StudentPresenceState.fromKey(data.presence);

            if (presence == StudentPresenceState.UNSUMMONED
                    || presence == StudentPresenceState.PACKED) {
                continue;
            }

            for (StudentId id : StudentId.values()) {
                if (id.asString().equals(data.studentId)) {
                    mask |= 1L << id.ordinal();
                    break;
                }
            }
        }

        return mask;
    }


    /**
     * 開発・管理者用。
     *
     * 指定した生徒の全所有者のコアを削除する。
     */
    public int resetStudentCores(
            StudentId studentId
    ) {

        if (studentId == null) {

            return 0;
        }

        int before =
                studentByCoreKey.size();

        String id =
                studentId.asString();

        studentByCoreKey.entrySet().removeIf(

                entry -> id.equals(
                        entry.getValue().studentId
                )
        );

        int removed =

                before - studentByCoreKey.size();

        if (removed > 0) {

            setDirty();
        }

        return removed;
    }
}