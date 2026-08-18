package com.licht_meilleur.blue_student.network;

import com.licht_meilleur.blue_student.BlueStudentMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.List;

public record ShotFxPayload(
        int shooterEntityId,
        Vec3 start,
        int fxTypeOrdinal,
        float fxWidth,
        float travelDist,
        Vec3[] dirs
) implements CustomPacketPayload {

    private static final int MAX_DIRECTIONS = 64;

    public static final Type<ShotFxPayload> TYPE =
            new Type<>(
                    BlueStudentMod.id(
                            "s2c_shot_fx"
                    )
            );

    private static final StreamCodec<
            RegistryFriendlyByteBuf,
            Vec3
            > VEC3_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.DOUBLE,
                    Vec3::x,

                    ByteBufCodecs.DOUBLE,
                    Vec3::y,

                    ByteBufCodecs.DOUBLE,
                    Vec3::z,

                    Vec3::new
            );

    public static final StreamCodec<
            RegistryFriendlyByteBuf,
            ShotFxPayload
            > STREAM_CODEC =
            StreamCodec.of(
                    ShotFxPayload::encode,
                    ShotFxPayload::decode
            );

    /*
     * 古いコードがCODECを参照していても動くように
     * 互換用として残しておく。
     */
    public static final StreamCodec<
            RegistryFriendlyByteBuf,
            ShotFxPayload
            > CODEC = STREAM_CODEC;

    public ShotFxPayload {
        start =
                start == null
                        ? Vec3.ZERO
                        : start;

        fxWidth =
                Math.max(
                        0.0F,
                        fxWidth
                );

        travelDist =
                Math.max(
                        0.0F,
                        travelDist
                );

        dirs =
                dirs == null
                        ? new Vec3[0]
                        : Arrays.stream(dirs)
                        .filter(direction ->
                                direction != null
                                && direction.lengthSqr()
                                   > 1.0E-8D
                        )
                        .limit(MAX_DIRECTIONS)
                        .toArray(Vec3[]::new);
    }

    private static void encode(
            RegistryFriendlyByteBuf buffer,
            ShotFxPayload payload
    ) {
        buffer.writeVarInt(
                payload.shooterEntityId()
        );

        VEC3_CODEC.encode(
                buffer,
                payload.start()
        );

        buffer.writeVarInt(
                payload.fxTypeOrdinal()
        );

        buffer.writeFloat(
                payload.fxWidth()
        );

        buffer.writeFloat(
                payload.travelDist()
        );

        Vec3[] directions =
                payload.dirs();

        int directionCount =
                Math.min(
                        directions.length,
                        MAX_DIRECTIONS
                );

        buffer.writeVarInt(
                directionCount
        );

        for (int index = 0;
             index < directionCount;
             index++) {

            VEC3_CODEC.encode(
                    buffer,
                    directions[index]
            );
        }
    }

    private static ShotFxPayload decode(
            RegistryFriendlyByteBuf buffer
    ) {
        int shooterEntityId =
                buffer.readVarInt();

        Vec3 start =
                VEC3_CODEC.decode(
                        buffer
                );

        int fxTypeOrdinal =
                buffer.readVarInt();

        float fxWidth =
                buffer.readFloat();

        float travelDist =
                buffer.readFloat();

        int directionCount =
                Math.clamp(
                        buffer.readVarInt(),
                        0,
                        MAX_DIRECTIONS
                );

        Vec3[] directions =
                new Vec3[directionCount];

        for (int index = 0;
             index < directionCount;
             index++) {

            directions[index] =
                    VEC3_CODEC.decode(
                            buffer
                    );
        }

        return new ShotFxPayload(
                shooterEntityId,
                start,
                fxTypeOrdinal,
                fxWidth,
                travelDist,
                directions
        );
    }

    public List<Vec3> directionList() {
        return List.copyOf(
                Arrays.asList(
                        this.dirs
                )
        );
    }

    @Override
    public Vec3[] dirs() {
        return this.dirs.clone();
    }

    @Override
    public Type<
            ? extends CustomPacketPayload
            > type() {
        return TYPE;
    }
}