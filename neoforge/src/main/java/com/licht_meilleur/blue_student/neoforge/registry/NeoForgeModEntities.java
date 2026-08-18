package com.licht_meilleur.blue_student.neoforge.registry;

import com.licht_meilleur.blue_student.entity.GunTrainEntity;
import com.licht_meilleur.blue_student.entity.KisakiDragonEntity;
import com.licht_meilleur.blue_student.entity.ShirokoDroneEntity;
import com.licht_meilleur.blue_student.entity.TrainEntity;
import com.licht_meilleur.blue_student.entity.go_go_train.GoGoGunTrainEntity;
import com.licht_meilleur.blue_student.entity.go_go_train.GoGoTrainEntity;
import com.licht_meilleur.blue_student.entity.projectile.GunTrainShellEntity;
import com.licht_meilleur.blue_student.entity.projectile.HyperCannonEntity;
import com.licht_meilleur.blue_student.entity.projectile.SonicBeamEntity;
import com.licht_meilleur.blue_student.entity.projectile.StudentBulletEntity;
import com.licht_meilleur.blue_student.neoforge.NeoForgeBlueStudentMod;
import com.licht_meilleur.blue_student.registry.ModEntities;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class NeoForgeModEntities {

    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(
                    Registries.ENTITY_TYPE,
                    NeoForgeBlueStudentMod.MOD_ID
            );


    public static final DeferredHolder<
            EntityType<?>,
            EntityType<StudentBulletEntity>
            > STUDENT_BULLET =
            ENTITY_TYPES.register(
                    "student_bullet",
                    () ->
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
                                    .build(
                                            ModEntities.STUDENT_BULLET_KEY
                                    )
            );

    public static final DeferredHolder<
            EntityType<?>,
            EntityType<TrainEntity>
            > TRAIN =
            ENTITY_TYPES.register(
                    "train",
                    () -> EntityType.Builder.of(
                                    TrainEntity::new,
                                    MobCategory.MISC
                            )
                            .sized(1.2F, 1.1F)
                            .clientTrackingRange(64)
                            .updateInterval(1)
                            .build(ModEntities.TRAIN_KEY)
            );

    public static final DeferredHolder<
            EntityType<?>,
            EntityType<GunTrainEntity>
            > GUN_TRAIN =
            ENTITY_TYPES.register(
                    "gun_train",
                    () -> EntityType.Builder.of(
                                    GunTrainEntity::new,
                                    MobCategory.MISC
                            )
                            .sized(1.2F, 1.1F)
                            .clientTrackingRange(64)
                            .updateInterval(1)
                            .build(ModEntities.GUN_TRAIN_KEY)
            );

    public static final DeferredHolder<
            EntityType<?>,
            EntityType<GoGoTrainEntity>
            > GO_GO_TRAIN =
            ENTITY_TYPES.register(
                    "go_go_train",
                    () -> EntityType.Builder.of(
                                    GoGoTrainEntity::new,
                                    MobCategory.MISC
                            )
                            .sized(1.2F, 1.1F)
                            .clientTrackingRange(64)
                            .updateInterval(1)
                            .build(ModEntities.GO_GO_TRAIN_KEY)
            );

    public static final DeferredHolder<
            EntityType<?>,
            EntityType<GoGoGunTrainEntity>
            > GO_GO_GUN_TRAIN =
            ENTITY_TYPES.register(
                    "go_go_gun_train",
                    () -> EntityType.Builder.of(
                                    GoGoGunTrainEntity::new,
                                    MobCategory.MISC
                            )
                            .sized(1.2F, 1.1F)
                            .clientTrackingRange(64)
                            .updateInterval(1)
                            .build(ModEntities.GO_GO_GUN_TRAIN_KEY)
            );

    public static final DeferredHolder<
            EntityType<?>,
            EntityType<SonicBeamEntity>
            > SONIC_BEAM =
            ENTITY_TYPES.register(
                    "sonic_beam",
                    () -> EntityType.Builder.of(
                                    SonicBeamEntity::new,
                                    MobCategory.MISC
                            )
                            .sized(0.1F, 0.1F)
                            .clientTrackingRange(64)
                            .updateInterval(1)
                            .build(ModEntities.SONIC_BEAM_KEY)
            );

    public static final DeferredHolder<
            EntityType<?>,
            EntityType<GunTrainShellEntity>
            > GUN_TRAIN_SHELL =
            ENTITY_TYPES.register(
                    "gun_train_shell",
                    () -> EntityType.Builder.of(
                                    GunTrainShellEntity::new,
                                    MobCategory.MISC
                            )
                            .sized(0.25F, 0.25F)
                            .clientTrackingRange(64)
                            .updateInterval(1)
                            .build(ModEntities.GUN_TRAIN_SHELL_KEY)
            );

    public static final DeferredHolder<
            EntityType<?>,
            EntityType<KisakiDragonEntity>
            > KISAKI_DRAGON =
            ENTITY_TYPES.register(
                    "kisaki_dragon",
                    () ->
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
                                            ModEntities.KISAKI_DRAGON_KEY
                                    )
            );

    public static final DeferredHolder<
            EntityType<?>,
            EntityType<ShirokoDroneEntity>
            > SHIROKO_DRONE =
            ENTITY_TYPES.register(
                    "shiroko_drone",
                    () ->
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
                                            ModEntities.SHIROKO_DRONE_KEY
                                    )
            );

    public static void register(
            IEventBus modBus
    ) {
        ENTITY_TYPES.register(modBus);
    }

    /**
     * DeferredRegisterの処理完了後に呼び出す。
     */
    public static void bindCommonReferences() {
        ModEntities.bindNeoForge(
                STUDENT_BULLET.get(),
                TRAIN.get(),
                GUN_TRAIN.get(),
                GO_GO_TRAIN.get(),
                GO_GO_GUN_TRAIN.get(),
                SONIC_BEAM.get(),
                GUN_TRAIN_SHELL.get(),
                KISAKI_DRAGON.get(),
                SHIROKO_DRONE.get()
        );
    }

    private NeoForgeModEntities() {
    }
}