package com.licht_meilleur.blue_student.neoforge.registry;

import com.licht_meilleur.blue_student.entity.*;
import com.licht_meilleur.blue_student.neoforge.NeoForgeBlueStudentMod;
import com.licht_meilleur.blue_student.registry.ModStudents;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class NeoForgeModStudents {

    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(
                    Registries.ENTITY_TYPE,
                    NeoForgeBlueStudentMod.MOD_ID
            );


    public static final DeferredHolder<
            EntityType<?>,
            EntityType<ShirokoEntity>
            > SHIROKO =
            ENTITY_TYPES.register(
                    "shiroko",
                    () -> EntityType.Builder.of(
                                    ShirokoEntity::new,
                                    MobCategory.CREATURE
                            )
                            .sized(0.6F, 1.95F)
                            .build(ModStudents.SHIROKO_KEY)
            );


    public static final DeferredHolder<
            EntityType<?>,
            EntityType<HoshinoEntity>
            > HOSHINO =
            ENTITY_TYPES.register(
                    "hoshino",
                    () -> EntityType.Builder.of(
                                    HoshinoEntity::new,
                                    MobCategory.CREATURE
                            )
                            .sized(0.6F, 1.95F)
                            .build(ModStudents.HOSHINO_KEY)
            );


    public static final DeferredHolder<
            EntityType<?>,
            EntityType<HinaEntity>
            > HINA =
            ENTITY_TYPES.register(
                    "hina",
                    () -> EntityType.Builder.of(
                                    HinaEntity::new,
                                    MobCategory.CREATURE
                            )
                            .sized(0.6F, 1.95F)
                            .build(ModStudents.HINA_KEY)
            );


    public static final DeferredHolder<
            EntityType<?>,
            EntityType<KisakiEntity>
            > KISAKI =
            ENTITY_TYPES.register(
                    "kisaki",
                    () -> EntityType.Builder.of(
                                    KisakiEntity::new,
                                    MobCategory.CREATURE
                            )
                            .sized(0.6F, 1.95F)
                            .build(ModStudents.KISAKI_KEY)
            );


    public static final DeferredHolder<
            EntityType<?>,
            EntityType<AliceEntity>
            > ALICE =
            ENTITY_TYPES.register(
                    "alice",
                    () -> EntityType.Builder.of(
                                    AliceEntity::new,
                                    MobCategory.CREATURE
                            )
                            .sized(0.6F, 1.95F)
                            .build(ModStudents.ALICE_KEY)
            );


    public static final DeferredHolder<
            EntityType<?>,
            EntityType<MarieEntity>
            > MARIE =
            ENTITY_TYPES.register(
                    "marie",
                    () -> EntityType.Builder.of(
                                    MarieEntity::new,
                                    MobCategory.CREATURE
                            )
                            .sized(0.6F, 1.95F)
                            .build(ModStudents.MARIE_KEY)
            );


    public static final DeferredHolder<
            EntityType<?>,
            EntityType<HikariEntity>
            > HIKARI =
            ENTITY_TYPES.register(
                    "hikari",
                    () -> EntityType.Builder.of(
                                    HikariEntity::new,
                                    MobCategory.CREATURE
                            )
                            .sized(0.6F, 1.95F)
                            .build(ModStudents.HIKARI_KEY)
            );


    public static final DeferredHolder<
            EntityType<?>,
            EntityType<NozomiEntity>
            > NOZOMI =
            ENTITY_TYPES.register(
                    "nozomi",
                    () -> EntityType.Builder.of(
                                    NozomiEntity::new,
                                    MobCategory.CREATURE
                            )
                            .sized(0.6F, 1.95F)
                            .build(ModStudents.NOZOMI_KEY)
            );



    public static final DeferredHolder<
            EntityType<?>,
            EntityType<MiyuEntity>
            > MIYU =
            ENTITY_TYPES.register(
                    "miyu",
                    () -> EntityType.Builder.of(
                                    MiyuEntity::new,
                                    MobCategory.CREATURE
                            )
                            .sized(0.6F, 1.95F)
                            .build(ModStudents.MIYU_KEY)
            );


    public static void register(
            IEventBus modBus
    ) {
        ENTITY_TYPES.register(modBus);
    }


    public static void bindCommonReferences() {
        ModStudents.bindNeoForge(
                SHIROKO.get(),
                HOSHINO.get(),
                HINA.get(),
                KISAKI.get(),
                ALICE.get(),
                MARIE.get(),
                HIKARI.get(),
                NOZOMI.get(),
                MIYU.get()
        );
    }


    private NeoForgeModStudents() {
    }
}