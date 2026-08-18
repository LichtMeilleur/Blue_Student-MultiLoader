package com.licht_meilleur.blue_student.network;

import com.licht_meilleur.blue_student.weapon.WeaponSpec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;

public final class ServerFx {

    private ServerFx() {
    }

    public static void sendShotFx(
            ServerLevel level,
            int shooterEntityId,
            Vec3 start,
            WeaponSpec.FxType fxType,
            float fxWidth,
            Vec3[] dirs,
            float travelDist
    ) {
        if (level == null
                || start == null
                || fxType == null
                || dirs == null
                || dirs.length == 0) {
            return;
        }

        /*
         * ネットワークIDから発射Entityを取得する。
         */
        Entity shooter =
                level.getEntity(
                        shooterEntityId
                );

        if (shooter == null
                || shooter.isRemoved()) {
            return;
        }

        /*
         * 実際のFabric/NeoForge送信処理は
         * BlueStudentNetworkに任せる。
         */
        BlueStudentNetwork.sendShotFx(
                shooter,
                start,
                fxType.ordinal(),
                fxWidth,
                travelDist,
                Arrays.asList(
                        dirs
                )
        );
    }

    public static void sendShotFx(
            ServerLevel level,
            int shooterEntityId,
            Vec3 start,
            WeaponSpec.FxType fxType,
            float fxWidth,
            Vec3 dir,
            float travelDist
    ) {
        if (dir == null) {
            return;
        }

        sendShotFx(
                level,
                shooterEntityId,
                start,
                fxType,
                fxWidth,
                new Vec3[]{
                        dir
                },
                travelDist
        );
    }
}