package com.licht_meilleur.blue_student.client.network;

import com.licht_meilleur.blue_student.client.screen.TransceiverScreen;
import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;
import com.licht_meilleur.blue_student.network.OpenTransceiverPayload;
import com.licht_meilleur.blue_student.client.transceiver.TransceiverClientState;
import com.licht_meilleur.blue_student.network.TransceiverTargetSyncPayload;
import com.licht_meilleur.blue_student.weapon.WeaponSpec;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.TrailParticleOption;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public final class ClientPackets {
    private ClientPackets() {
    }

    /*
     * サーバーから受信した内容で
     * トランシーバー画面を開く。
     */
    public static void handleOpenTransceiver(
            OpenTransceiverPayload payload
    ) {
        Minecraft.getInstance()
                .setScreen(
                        new TransceiverScreen(
                                payload.ownedMask(),
                                payload.selectedMask(),
                                payload.handId(),
                                payload.durationTicks()
                        )
                );
    }

    public static void handleShotFx(
            int shooterEntityId,
            Vec3 packetStart,
            List<Vec3> dirs,
            int fxTypeOrdinal,
            float fxWidth,
            float travelDist
    ) {
        ClientLevel level =
                Minecraft.getInstance().level;

        if (level == null) {
            return;
        }

        Vec3 start = packetStart;

        Entity shooter =
                level.getEntity(shooterEntityId);

        if (shooter instanceof AbstractStudentEntity student) {
            start =
                    student.getClientMuzzleWorldPosOrApprox();
        }

        WeaponSpec.FxType[] fxTypes =
                WeaponSpec.FxType.values();

        if (fxTypeOrdinal < 0
                || fxTypeOrdinal >= fxTypes.length) {
            return;
        }

        WeaponSpec.FxType fxType =
                fxTypes[fxTypeOrdinal];

        switch (fxType) {
            case BULLET -> {
                if (!dirs.isEmpty()) {
                    spawnOneTracer(
                            level,
                            start,
                            dirs.getFirst()
                    );
                }
            }

            case SHOTGUN -> {
                for (Vec3 dir : dirs) {
                    spawnOneTracer(
                            level,
                            start,
                            dir
                    );
                }
            }

            case RAILGUN -> {
                if (!dirs.isEmpty()) {
                    spawnRailShot(
                            level,
                            start,
                            dirs.getFirst(),
                            fxWidth,
                            travelDist
                    );
                }
            }

            case RAILGUN_HYPER -> {
                if (!dirs.isEmpty()) {
                    spawnHyperRailShot(
                            level,
                            start,
                            dirs.getFirst(),
                            fxWidth,
                            travelDist
                    );
                }
            }

            case SNIPER -> {
                if (!dirs.isEmpty()) {
                    spawnSniperTracer(
                            level,
                            start,
                            dirs.getFirst(),
                            travelDist
                    );
                }
            }
        }
    }

    private static void spawnOneTracer(ClientLevel level, Vec3 start, Vec3 dir) {
        Vec3 d = dir.normalize();
        Vec3 v = d.scale(3.2);

        level.addParticle(ParticleTypes.END_ROD, true, false, start.x, start.y, start.z, v.x, v.y, v.z);
        level.addParticle(ParticleTypes.CRIT, true, false, start.x, start.y, start.z, v.x * 0.6, v.y * 0.6, v.z * 0.6);
        level.addParticle(ParticleTypes.SMOKE, true, false, start.x, start.y, start.z, v.x * 0.15, v.y * 0.15, v.z * 0.15);
    }

    private static void spawnRailShot(ClientLevel level, Vec3 start, Vec3 dir, float fxWidth, float travelDist) {
        Vec3 d = dir.normalize();

        for (int i = 0; i < 6; i++) {
            Vec3 pos = start.add(d.scale(0.2 * i));

            level.addParticle(ParticleTypes.SOUL_FIRE_FLAME, true, false,
                    pos.x, pos.y, pos.z,
                    d.x * 4.0, d.y * 4.0, d.z * 4.0);

            level.addParticle(ParticleTypes.END_ROD, true, false,
                    pos.x, pos.y, pos.z,
                    d.x * 4.0, d.y * 4.0, d.z * 4.0);
        }

        level.playLocalSound(
                start.x, start.y, start.z,
                SoundEvents.BEACON_POWER_SELECT,
                SoundSource.PLAYERS,
                0.9f,
                0.7f,
                false
        );
    }

    private static void spawnHyperRailShot(ClientLevel level, Vec3 start, Vec3 dir, float fxWidth, float travelDist) {
        Vec3 d = dir.normalize();
        RandomSource random = level.getRandom();

        for (int i = 0; i < 5; i++) {
            Vec3 s = start.add(d.scale(0.45 * i));
            Vec3 vel = d.scale(2.8);

            for (int j = 0; j < 12; j++) {
                double ox = (random.nextDouble() - 0.5) * fxWidth * 0.4;
                double oy = (random.nextDouble() - 0.5) * fxWidth * 0.4;
                double oz = (random.nextDouble() - 0.5) * fxWidth * 0.4;

                level.addParticle(ParticleTypes.SOUL_FIRE_FLAME, true, false,
                        s.x + ox, s.y + oy, s.z + oz,
                        vel.x, vel.y, vel.z);

                level.addParticle(ParticleTypes.END_ROD, true, false,
                        s.x + ox, s.y + oy, s.z + oz,
                        vel.x, vel.y, vel.z);
            }
        }
    }

    private static void spawnSniperTracer(
            ClientLevel level,
            Vec3 start,
            Vec3 direction,
            float travelDist
    ) {
        if (direction.lengthSqr() < 1.0E-8D) {
            return;
        }

        Vec3 normalized =
                direction.normalize();

        double distance =
                Mth.clamp(
                        travelDist,
                        0.5F,
                        64.0F
                );

        Vec3 impactPosition =
                start.add(
                        normalized.scale(distance)
                );

        /*
         * 約8ブロック/tickで移動。
         *
         * 短距離でも最低2tick表示し、
         * 長距離でも8tick以内に到達させる。
         */
        int duration =
                Mth.clamp(
                        Mth.ceil(
                                distance / 8.0D
                        ),
                        2,
                        8
                );

        /*
         * 同じ速度で移動するTrailを
         * 射線方向に並べて横長にする。
         */
        int particleCount = 9;
        double spacing = 0.10D;

        for (int index = 0;
             index < particleCount;
             index++) {

            double offset =
                    (
                            index
                                    - (particleCount - 1)
                                    * 0.5D
                    ) * spacing;

            Vec3 particleStart =
                    start.add(
                            normalized.scale(offset)
                    );

            Vec3 particleTarget =
                    impactPosition.add(
                            normalized.scale(offset)
                    );

            /*
             * 中心部分を白に近い黄色、
             * 外側を濃い黄色にする。
             */
            int color;

            if (index >= 3
                    && index <= 5) {

                color = 0xFFF7A0;
            } else {
                color = 0xFFE600;
            }

            level.addParticle(
                    new TrailParticleOption(
                            particleTarget,
                            color,
                            duration
                    ),
                    true,
                    false,
                    particleStart.x,
                    particleStart.y,
                    particleStart.z,
                    0.0D,
                    0.0D,
                    0.0D
            );
        }

        level.playLocalSound(
                start.x,
                start.y,
                start.z,
                SoundEvents.FIREWORK_ROCKET_BLAST,
                SoundSource.PLAYERS,
                0.55F,
                1.45F,
                false
        );
    }

    public static void handleTransceiverTargetSync(
            TransceiverTargetSyncPayload payload
    ) {
        TransceiverClientState.apply(payload);
    }
}