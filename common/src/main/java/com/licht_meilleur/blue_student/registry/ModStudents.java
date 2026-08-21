package com.licht_meilleur.blue_student.registry;

import com.licht_meilleur.blue_student.BlueStudentMod;
import com.licht_meilleur.blue_student.entity.*;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class ModStudents {

    public static final ResourceKey<EntityType<?>> SHIROKO_KEY =
            createKey("shiroko");

    public static final ResourceKey<EntityType<?>> HOSHINO_KEY =
            createKey("hoshino");

    public static final ResourceKey<EntityType<?>> HINA_KEY =
            createKey("hina");

    public static final ResourceKey<EntityType<?>> KISAKI_KEY =
            createKey("kisaki");

    public static final ResourceKey<EntityType<?>> ALICE_KEY =
            createKey("alice");

    public static final ResourceKey<EntityType<?>> MARIE_KEY =
            createKey("marie");

    public static final ResourceKey<EntityType<?>> HIKARI_KEY =
            createKey("hikari");

    public static final ResourceKey<EntityType<?>> NOZOMI_KEY =
            createKey("nozomi");

    public static final ResourceKey<EntityType<?>> MIYU_KEY =
            createKey("miyu");


    public static EntityType<ShirokoEntity> SHIROKO;
    public static EntityType<HoshinoEntity> HOSHINO;
    public static EntityType<HinaEntity> HINA;
    public static EntityType<KisakiEntity> KISAKI;
    public static EntityType<AliceEntity> ALICE;
    public static EntityType<MarieEntity> MARIE;
    public static EntityType<HikariEntity> HIKARI;
    public static EntityType<NozomiEntity> NOZOMI;
    public static EntityType<MiyuEntity> MIYU;

    private static boolean fabricRegistered;
    private static boolean bound;


    public static void registerFabric() {
        if (fabricRegistered) {
            return;
        }

        fabricRegistered = true;

        SHIROKO = Registry.register(
                BuiltInRegistries.ENTITY_TYPE,
                SHIROKO_KEY.identifier(),
                EntityType.Builder.of(
                                ShirokoEntity::new,
                                MobCategory.CREATURE
                        )
                        .sized(0.6F, 1.95F)
                        .build(SHIROKO_KEY)
        );

        HOSHINO = Registry.register(
                BuiltInRegistries.ENTITY_TYPE,
                HOSHINO_KEY.identifier(),
                EntityType.Builder.of(
                                HoshinoEntity::new,
                                MobCategory.CREATURE
                        )
                        .sized(0.6F, 1.95F)
                        .build(HOSHINO_KEY)
        );

        HINA = Registry.register(
                BuiltInRegistries.ENTITY_TYPE,
                HINA_KEY.identifier(),
                EntityType.Builder.of(
                                HinaEntity::new,
                                MobCategory.CREATURE
                        )
                        .sized(0.6F, 1.95F)
                        .build(HINA_KEY)
        );

        KISAKI = Registry.register(
                BuiltInRegistries.ENTITY_TYPE,
                KISAKI_KEY.identifier(),
                EntityType.Builder.of(
                                KisakiEntity::new,
                                MobCategory.CREATURE
                        )
                        .sized(0.6F, 1.95F)
                        .build(KISAKI_KEY)
        );

        ALICE = Registry.register(
                BuiltInRegistries.ENTITY_TYPE,
                ALICE_KEY.identifier(),
                EntityType.Builder.of(
                                AliceEntity::new,
                                MobCategory.CREATURE
                        )
                        .sized(0.6F, 1.95F)
                        .build(ALICE_KEY)
        );

        MARIE = Registry.register(
                BuiltInRegistries.ENTITY_TYPE,
                MARIE_KEY.identifier(),
                EntityType.Builder.of(
                                MarieEntity::new,
                                MobCategory.CREATURE
                        )
                        .sized(0.6F, 1.95F)
                        .build(MARIE_KEY)
        );

        HIKARI = Registry.register(
                BuiltInRegistries.ENTITY_TYPE,
                HIKARI_KEY.identifier(),
                EntityType.Builder.of(
                                HikariEntity::new,
                                MobCategory.CREATURE
                        )
                        .sized(0.6F, 1.95F)
                        .build(HIKARI_KEY)
        );

        NOZOMI = Registry.register(
                BuiltInRegistries.ENTITY_TYPE,
                NOZOMI_KEY.identifier(),
                EntityType.Builder.of(
                                NozomiEntity::new,
                                MobCategory.CREATURE
                        )
                        .sized(0.6F, 1.95F)
                        .build(NOZOMI_KEY)
        );

        MIYU = Registry.register(
                BuiltInRegistries.ENTITY_TYPE,
                MIYU_KEY.identifier(),
                EntityType.Builder.of(
                                MiyuEntity::new,
                                MobCategory.CREATURE
                        )
                        .sized(0.6F, 1.95F)
                        .build(MIYU_KEY)
        );

        bound = true;
    }


    public static void bindNeoForge(
            EntityType<ShirokoEntity> shiroko,
            EntityType<HoshinoEntity> hoshino,
            EntityType<HinaEntity> hina,
            EntityType<KisakiEntity> kisaki,
            EntityType<AliceEntity> alice,
            EntityType<MarieEntity> marie,
            EntityType<HikariEntity> hikari,
            EntityType<NozomiEntity> nozomi,
            EntityType<MiyuEntity> miyu
    ) {
        if (bound) {
            throw new IllegalStateException(
                    "Blue Student student entity types are already bound"
            );
        }

        SHIROKO = shiroko;
        HOSHINO = hoshino;
        HINA = hina;
        KISAKI = kisaki;
        ALICE = alice;
        MARIE = marie;
        HIKARI = hikari;
        NOZOMI = nozomi;
        MIYU = miyu;
        bound = true;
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


    private ModStudents() {
    }
}