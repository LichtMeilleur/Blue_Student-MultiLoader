package com.licht_meilleur.blue_student.student;

import net.minecraft.network.chat.Component;

public enum StudentTacticalRole {
    FRONTLINE("frontline"),
    MIDLINE("midline"),
    BACKLINE("backline"),
    SUPPORT("support");

    private final String key;

    StudentTacticalRole(String key) {
        this.key = key;
    }

    public String asString() {
        return key;
    }

    public Component getText() {
        return Component.translatable(
                "role.blue_student." + key
        );
    }
}