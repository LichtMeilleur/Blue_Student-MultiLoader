package com.licht_meilleur.blue_student.neoforge.state;

import com.licht_meilleur.blue_student.state
        .StudentDimensionSyncManager;
import com.licht_meilleur.blue_student.state
        .StudentRespawnManager;
import net.neoforged.neoforge.event.tick
        .ServerTickEvent;

public final class NeoForgeStudentStateManagers {

    public static void onServerTick(
            ServerTickEvent.Post event
    ) {
        StudentRespawnManager.tick(
                event.getServer()
        );

        StudentDimensionSyncManager.tick(
                event.getServer()
        );
    }


    private NeoForgeStudentStateManagers() {
    }
}