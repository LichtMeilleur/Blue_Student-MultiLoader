package com.licht_meilleur.blue_student.fabric.state;

import com.licht_meilleur.blue_student.state
        .StudentDimensionSyncManager;
import com.licht_meilleur.blue_student.state
        .StudentRespawnManager;
import net.fabricmc.fabric.api.event.lifecycle.v1
        .ServerTickEvents;

public final class FabricStudentStateManagers {

    private static boolean registered;


    public static void register() {
        if (registered) {
            return;
        }

        registered = true;

        ServerTickEvents.END_SERVER_TICK.register(
                server -> {
                    StudentRespawnManager.tick(
                            server
                    );

                    StudentDimensionSyncManager.tick(
                            server
                    );
                }
        );
    }


    private FabricStudentStateManagers() {
    }
}