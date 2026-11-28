package com.licht_meilleur.blue_student.state;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class TransceiverWorldState extends SavedData {

    public static final double AREA_RADIUS = 6.0D;

    /*
     * 初期状態では召喚済みの生徒全員が参加する。
     */
    public static final long DEFAULT_SELECTED_MASK = -1L;

    private final Map<String, CommandData> commands;

    private static final Codec<CommandData> COMMAND_CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                            Codec.LONG
                                    .optionalFieldOf(
                                            "selectedMask",
                                            DEFAULT_SELECTED_MASK
                                    )
                                    .forGetter(CommandData::selectedMask),

                            Codec.STRING
                                    .optionalFieldOf("dimension", "")
                                    .forGetter(CommandData::dimension),

                            Codec.LONG
                                    .optionalFieldOf("position")
                                    .forGetter(CommandData::position),

                            Codec.DOUBLE
                                    .optionalFieldOf("forwardX", 0.0D)
                                    .forGetter(CommandData::forwardX),

                            Codec.DOUBLE
                                    .optionalFieldOf("forwardZ", 1.0D)
                                    .forGetter(CommandData::forwardZ),

                            Codec.LONG
                                    .optionalFieldOf("revision", 0L)
                                    .forGetter(CommandData::revision)

                    ).apply(instance, CommandData::new)
            );

    private static final Codec<TransceiverWorldState> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                            Codec.unboundedMap(
                                            Codec.STRING,
                                            COMMAND_CODEC
                                    )
                                    .optionalFieldOf(
                                            "commands",
                                            Map.of()
                                    )
                                    .forGetter(state -> state.commands)

                    ).apply(
                            instance,
                            TransceiverWorldState::new
                    )
            );

    private static final SavedDataType<TransceiverWorldState> TYPE =
            new SavedDataType<>(
                    Identifier.fromNamespaceAndPath(
                            "blue_student",
                            "transceiver_state"
                    ),
                    TransceiverWorldState::new,
                    CODEC,
                    null
            );

    public TransceiverWorldState() {
        this.commands = new HashMap<>();
    }

    private TransceiverWorldState(
            Map<String, CommandData> loadedCommands
    ) {
        this.commands = new HashMap<>(loadedCommands);
    }

    public static TransceiverWorldState get(ServerLevel level) {
        return get(level.getServer());
    }

    public static TransceiverWorldState get(
            MinecraftServer server
    ) {
        return server.overworld()
                .getDataStorage()
                .computeIfAbsent(TYPE);
    }

    public CommandData getCommand(UUID ownerUuid) {
        if (ownerUuid == null) {
            return CommandData.empty();
        }

        return commands.getOrDefault(
                ownerUuid.toString(),
                CommandData.empty()
        );
    }

    public long getSelectedMask(UUID ownerUuid) {
        return getCommand(ownerUuid).selectedMask();
    }

    /**
     * 参加生徒の設定を変更する。
     */
    public void setSelectedMask(
            UUID ownerUuid,
            long selectedMask
    ) {
        CommandData old = getCommand(ownerUuid);

        if (old.selectedMask() == selectedMask) {
            return;
        }

        commands.put(
                ownerUuid.toString(),
                new CommandData(
                        selectedMask,
                        old.dimension(),
                        old.position(),
                        old.forwardX(),
                        old.forwardZ(),
                        old.revision() + 1L
                )
        );

        setDirty();
    }

    /**
     * 指定地点を作成または更新する。
     * プレイヤーごとに一つだけ保持する。
     */
    public void setTarget(
            UUID ownerUuid,
            ServerLevel level,
            BlockPos position,
            double forwardX,
            double forwardZ
    ) {
        CommandData old = getCommand(ownerUuid);

        commands.put(
                ownerUuid.toString(),
                new CommandData(
                        old.selectedMask(),
                        level.dimension()
                                .identifier()
                                .toString(),
                        Optional.of(position.asLong()),
                        forwardX,
                        forwardZ,
                        old.revision() + 1L
                )
        );

        setDirty();
    }

    /**
     * 指定地点のみ解除する。
     * 参加生徒の設定は維持する。
     */
    public void clearTarget(UUID ownerUuid) {
        CommandData old = getCommand(ownerUuid);

        if (!old.hasTarget()) {
            return;
        }

        commands.put(
                ownerUuid.toString(),
                new CommandData(
                        old.selectedMask(),
                        "",
                        Optional.empty(),
                        0.0D,
                        1.0D,
                        old.revision() + 1L
                )
        );

        setDirty();
    }

    public Map<String, CommandData> getAllCommandsView() {
        return Map.copyOf(commands);
    }

    public record CommandData(
            long selectedMask,
            String dimension,
            Optional<Long> position,
            double forwardX,
            double forwardZ,
            long revision
    ) {

        public static CommandData empty() {
            return new CommandData(
                    DEFAULT_SELECTED_MASK,
                    "",
                    Optional.empty(),
                    0.0D,
                    1.0D,
                    0L
            );
        }

        public boolean hasTarget() {
            return position.isPresent()
                    && !dimension.isBlank();
        }

        public BlockPos getTargetPosition() {
            return position
                    .map(BlockPos::of)
                    .orElse(null);
        }

        public boolean isInDimension(ServerLevel level) {
            return hasTarget()
                    && dimension.equals(
                    level.dimension()
                            .identifier()
                            .toString()
            );
        }
    }
}