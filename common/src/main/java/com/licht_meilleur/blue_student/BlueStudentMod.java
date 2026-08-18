package com.licht_meilleur.blue_student;

import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class BlueStudentMod {

    public static final String MOD_ID =
            "blue_student";

    public static final Logger LOGGER =
            LoggerFactory.getLogger(MOD_ID);


    public static Identifier id(
            String path
    ) {
        return Identifier.fromNamespaceAndPath(
                MOD_ID,
                path
        );
    }


    private BlueStudentMod() {
    }
}