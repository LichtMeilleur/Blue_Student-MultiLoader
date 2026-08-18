package com.licht_meilleur.blue_student.registry;

import com.licht_meilleur.blue_student.BlueStudentMod;
import com.licht_meilleur.blue_student.entity.GunTrainEntity;
import com.licht_meilleur.blue_student.entity.KisakiDragonEntity;
import com.licht_meilleur.blue_student.entity.ShirokoDroneEntity;
import com.licht_meilleur.blue_student.entity.TrainEntity;
import com.licht_meilleur.blue_student.entity.go_go_train.GoGoGunTrainEntity;
import com.licht_meilleur.blue_student.entity.go_go_train.GoGoTrainEntity;
import com.licht_meilleur.blue_student.entity.projectile.GunTrainShellEntity;
import com.licht_meilleur.blue_student.entity.projectile.SonicBeamEntity;
import com.licht_meilleur.blue_student.entity.projectile.StudentBulletEntity;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class ModEntities {

    /*
     * EntityType用ResourceKey
     */

    public static final ResourceKey<EntityType<?>> STUDENT_BULLET_KEY =
            ResourceKey.create(
                    Registries.ENTITY_TYPE,
                    BlueStudentMod.id("student_bullet")
            );

    public static final ResourceKey<EntityType<?>> TRAIN_KEY =
            createKey("train");

    public static final ResourceKey<EntityType<?>> GUN_TRAIN_KEY =
            createKey("gun_train");

    public static final ResourceKey<EntityType<?>> GO_GO_TRAIN_KEY =
            createKey("go_go_train");

    public static final ResourceKey<EntityType<?>> GO_GO_GUN_TRAIN_KEY =
            createKey("go_go_gun_train");

    public static final ResourceKey<EntityType<?>> SONIC_BEAM_KEY =
            createKey("sonic_beam");

    public static final ResourceKey<EntityType<?>> GUN_TRAIN_SHELL_KEY =
            createKey("gun_train_shell");

    public static final ResourceKey<EntityType<?>> KISAKI_DRAGON_KEY =
            createKey("kisaki_dragon");

    public static final ResourceKey<EntityType<?>> SHIROKO_DRONE_KEY =
            createKey("shiroko_drone");


    /*
     * 各ローダーの登録処理によって代入される共通参照。
     *
     * Fabric:
     * registerFabric()で直接登録して代入。
     *
     * NeoForge:
     * NeoForgeModEntitiesでDeferredRegisterした後、
     * bindNeoForge()から代入。
     */
    public static EntityType<StudentBulletEntity> STUDENT_BULLET;

    public static EntityType<TrainEntity> TRAIN;

    public static EntityType<GunTrainEntity> GUN_TRAIN;

    public static EntityType<GoGoTrainEntity> GO_GO_TRAIN;

    public static EntityType<GoGoGunTrainEntity>
            GO_GO_GUN_TRAIN;

    public static EntityType<SonicBeamEntity> SONIC_BEAM;

    public static EntityType<GunTrainShellEntity>
            GUN_TRAIN_SHELL;

    public static EntityType<KisakiDragonEntity>
            KISAKI_DRAGON;

    public static EntityType<ShirokoDroneEntity>
            SHIROKO_DRONE;

    private static boolean fabricRegistered;
    private static boolean bound;


    private ModEntities() {
    }


    /**
     * Fabric専用の直接登録。
     *
     * NeoForgeからは呼び出さない。
     */
    public static void registerFabric() {
        if (fabricRegistered) {
            return;
        }

        fabricRegistered = true;


        STUDENT_BULLET =
                Registry.register(
                        BuiltInRegistries.ENTITY_TYPE,
                        STUDENT_BULLET_KEY.identifier(),
                        EntityType.Builder
                                .<StudentBulletEntity>of(
                                        StudentBulletEntity::new,
                                        MobCategory.MISC
                                )
                                .sized(
                                        0.2F,
                                        0.2F
                                )
                                .clientTrackingRange(64)
                                .updateInterval(1)
                                .build(STUDENT_BULLET_KEY)
                );

        TRAIN =
                Registry.register(
                        BuiltInRegistries.ENTITY_TYPE,
                        TRAIN_KEY.identifier(),
                        EntityType.Builder.of(
                                        TrainEntity::new,
                                        MobCategory.MISC
                                )
                                .sized(
                                        1.2F,
                                        1.1F
                                )
                                .clientTrackingRange(64)
                                .updateInterval(1)
                                .build(TRAIN_KEY)
                );

        GUN_TRAIN =
                Registry.register(
                        BuiltInRegistries.ENTITY_TYPE,
                        GUN_TRAIN_KEY.identifier(),
                        EntityType.Builder.of(
                                        GunTrainEntity::new,
                                        MobCategory.MISC
                                )
                                .sized(
                                        1.2F,
                                        1.1F
                                )
                                .clientTrackingRange(64)
                                .updateInterval(1)
                                .build(GUN_TRAIN_KEY)
                );

        GO_GO_TRAIN =
                Registry.register(
                        BuiltInRegistries.ENTITY_TYPE,
                        GO_GO_TRAIN_KEY.identifier(),
                        EntityType.Builder.of(
                                        GoGoTrainEntity::new,
                                        MobCategory.MISC
                                )
                                .sized(
                                        1.2F,
                                        1.1F
                                )
                                .clientTrackingRange(64)
                                .updateInterval(1)
                                .build(GO_GO_TRAIN_KEY)
                );

        GO_GO_GUN_TRAIN =
                Registry.register(
                        BuiltInRegistries.ENTITY_TYPE,
                        GO_GO_GUN_TRAIN_KEY.identifier(),
                        EntityType.Builder.of(
                                        GoGoGunTrainEntity::new,
                                        MobCategory.MISC
                                )
                                .sized(
                                        1.2F,
                                        1.1F
                                )
                                .clientTrackingRange(64)
                                .updateInterval(1)
                                .build(
                                        GO_GO_GUN_TRAIN_KEY
                                )
                );

        SONIC_BEAM =
                Registry.register(
                        BuiltInRegistries.ENTITY_TYPE,
                        SONIC_BEAM_KEY.identifier(),
                        EntityType.Builder.of(
                                        SonicBeamEntity::new,
                                        MobCategory.MISC
                                )
                                .sized(
                                        0.1F,
                                        0.1F
                                )
                                .clientTrackingRange(64)
                                .updateInterval(1)
                                .build(SONIC_BEAM_KEY)
                );

        GUN_TRAIN_SHELL =
                Registry.register(
                        BuiltInRegistries.ENTITY_TYPE,
                        GUN_TRAIN_SHELL_KEY.identifier(),
                        EntityType.Builder.of(
                                        GunTrainShellEntity::new,
                                        MobCategory.MISC
                                )
                                .sized(
                                        0.25F,
                                        0.25F
                                )
                                .clientTrackingRange(64)
                                .updateInterval(1)
                                .build(
                                        GUN_TRAIN_SHELL_KEY
                                )
                );

        KISAKI_DRAGON =
                Registry.register(
                        BuiltInRegistries.ENTITY_TYPE,
                        KISAKI_DRAGON_KEY.identifier(),
                        EntityType.Builder.of(
                                        KisakiDragonEntity::new,
                                        MobCategory.MISC
                                )
                                .sized(
                                        0.8F,
                                        0.8F
                                )
                                .clientTrackingRange(64)
                                .updateInterval(1)
                                .build(
                                        KISAKI_DRAGON_KEY
                                )
                );

        SHIROKO_DRONE =
                Registry.register(
                        BuiltInRegistries.ENTITY_TYPE,
                        SHIROKO_DRONE_KEY.identifier(),
                        EntityType.Builder
                                .<ShirokoDroneEntity>of(
                                        ShirokoDroneEntity::new,
                                        MobCategory.MISC
                                )
                                .sized(
                                        0.8F,
                                        0.5F
                                )
                                .clientTrackingRange(64)
                                .updateInterval(1)
                                .build(
                                        SHIROKO_DRONE_KEY
                                )
                );

        bound = true;

        BlueStudentMod.LOGGER.info(
                "Registered Blue Student entity types for Fabric"
        );
    }


    /**
     * NeoForge側で登録されたEntityTypeをcommonへ渡す。
     */
    public static void bindNeoForge(
            EntityType<StudentBulletEntity> studentBullet,
            EntityType<TrainEntity> train,
            EntityType<GunTrainEntity> gunTrain,
            EntityType<GoGoTrainEntity> goGoTrain,
            EntityType<GoGoGunTrainEntity> goGoGunTrain,
            EntityType<SonicBeamEntity> sonicBeam,
            EntityType<GunTrainShellEntity> gunTrainShell,
            EntityType<KisakiDragonEntity> kisakiDragon,
            EntityType<ShirokoDroneEntity> shirokoDrone
    ) {
        if (bound) {
            throw new IllegalStateException(
                    "Blue Student entity types are already bound"
            );
        }

        STUDENT_BULLET = studentBullet;
        TRAIN = train;
        GUN_TRAIN = gunTrain;
        GO_GO_TRAIN = goGoTrain;
        GO_GO_GUN_TRAIN = goGoGunTrain;
        SONIC_BEAM = sonicBeam;
        GUN_TRAIN_SHELL = gunTrainShell;
        KISAKI_DRAGON = kisakiDragon;
        SHIROKO_DRONE = shirokoDrone;

        bound = true;

        BlueStudentMod.LOGGER.info(
                "Bound NeoForge entity types to common registry references"
        );
    }


    public static boolean isBound() {
        return bound;
    }


    private static ResourceKey<EntityType<?>> createKey(
            String name
    ) {
        return ResourceKey.create(
                Registries.ENTITY_TYPE,
                BlueStudentMod.id(name)
        );
    }
}