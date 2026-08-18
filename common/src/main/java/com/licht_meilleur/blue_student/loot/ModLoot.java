package com.licht_meilleur.blue_student.loot;

import com.licht_meilleur.blue_student.BlueStudentMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.Set;

public final class ModLoot {

    public static final ResourceKey<LootTable>
            TICKET_CHEST =
            createKey(
                    "blue_student",
                    "chests/ticket"
            );

    private static final Set<
            ResourceKey<LootTable>
            > TARGET_CHESTS =
            Set.of(
                    createKey(
                            "minecraft",
                            "chests/simple_dungeon"
                    ),
                    createKey(
                            "minecraft",
                            "chests/abandoned_mineshaft"
                    ),
                    createKey(
                            "minecraft",
                            "chests/stronghold_corridor"
                    )
            );

    private ModLoot() {
    }

    public static boolean isTargetChest(
            ResourceKey<LootTable> key
    ) {
        return TARGET_CHESTS.contains(
                key
        );
    }

    private static ResourceKey<LootTable>
    createKey(
            String namespace,
            String path
    ) {
        return ResourceKey.create(
                Registries.LOOT_TABLE,
                Identifier.fromNamespaceAndPath(
                        namespace,
                        path
                )
        );
    }
}