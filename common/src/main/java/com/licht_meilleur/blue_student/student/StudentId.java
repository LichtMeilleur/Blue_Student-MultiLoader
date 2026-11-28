package com.licht_meilleur.blue_student.student;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.phys.Vec3;

public enum StudentId implements StringRepresentable {
    SHIROKO("shiroko", StudentTacticalRole.MIDLINE, 35, 20,
            new StudentAiMode[]{StudentAiMode.FOLLOW, StudentAiMode.SECURITY},
            "textures/gui/shiroko_face.png",
            new Vec3(0.0, -0.5, 1.0)),
    HOSHINO("hoshino", StudentTacticalRole.FRONTLINE, 40, 20,
            new StudentAiMode[]{StudentAiMode.FOLLOW, StudentAiMode.SECURITY},
            "textures/gui/hoshino_face.png",
            new Vec3(0.0, -0.80, 1.00)),
    HINA("hina", StudentTacticalRole.BACKLINE, 40, 20,
            new StudentAiMode[]{StudentAiMode.FOLLOW, StudentAiMode.SECURITY},
            "textures/gui/hina_face.png",
            new Vec3(0.0, -0.8, 1.00)),
    ALICE("alice", StudentTacticalRole.BACKLINE, 30, 20,
            new StudentAiMode[]{StudentAiMode.FOLLOW, StudentAiMode.SECURITY},
            "textures/gui/alice_face.png",
            new Vec3(0.0, -0.50, 1.00)),
    KISAKI("kisaki", StudentTacticalRole.SUPPORT, 28, 18,
            new StudentAiMode[]{StudentAiMode.FOLLOW, StudentAiMode.SECURITY},
            "textures/gui/kisaki_face.png",
            new Vec3(0.0, -0.50, 1.00)),
    MARIE("marie", StudentTacticalRole.SUPPORT, 25, 18,
            new StudentAiMode[]{StudentAiMode.FOLLOW, StudentAiMode.SECURITY},
            "textures/gui/marie_face.png",
            new Vec3(0.0, -0.50, 1.00)),
    HIKARI("hikari", StudentTacticalRole.MIDLINE, 25, 18,
            new StudentAiMode[]{StudentAiMode.FOLLOW, StudentAiMode.SECURITY},
            "textures/gui/hikari_face.png",
            new Vec3(0.0, -0.50, 1.00)),
    NOZOMI("nozomi", StudentTacticalRole.MIDLINE, 25, 18,
            new StudentAiMode[]{StudentAiMode.FOLLOW, StudentAiMode.SECURITY},
            "textures/gui/nozomi_face.png",
            new Vec3(0.0, -0.50, 1.00)),
    MIYU("miyu", StudentTacticalRole.BACKLINE, 24, 15,
            new StudentAiMode[]{StudentAiMode.FOLLOW, StudentAiMode.SECURITY},
            "textures/gui/miyu_face.png",
            new Vec3(0.0, -0.55, 1.30));

    private static final String MOD_ID = "blue_student";

    private final String key;
    private final StudentTacticalRole tacticalRole;
    private final int baseMaxHp;
    private final int baseDefense;
    private final StudentAiMode[] allowedAis;
    private final String faceTexturePath;
    private final Vec3 muzzleOffset;

    StudentId(String key, StudentTacticalRole tacticalRole, int baseMaxHp, int baseDefense, StudentAiMode[] allowedAis, String faceTexturePath, Vec3 muzzleOffset) {
        this.key = key;
        this.tacticalRole = tacticalRole;
        this.baseMaxHp = baseMaxHp;
        this.baseDefense = baseDefense;
        this.allowedAis = allowedAis;
        this.faceTexturePath = faceTexturePath;
        this.muzzleOffset = muzzleOffset;
    }

    @Override
    public String getSerializedName() {
        return key;
    }

    public String asString() {
        return key;
    }

    public StudentTacticalRole getTacticalRole() {
        return tacticalRole;
    }

    public int getBaseMaxHp() {
        return baseMaxHp;
    }

    public int getBaseDefense() {
        return baseDefense;
    }

    public StudentAiMode[] getAllowedAis() {
        return allowedAis;
    }

    public Identifier getFaceTexture() {
        return Identifier.fromNamespaceAndPath(MOD_ID, faceTexturePath);
    }

    public Component getNameText() {
        return Component.translatable("student.blue_student." + key);
    }

    public Component getOnlySkillText() {
        return Component.translatable("skill.blue_student." + key + ".only");
    }

    public Component getWeaponText() {
        return Component.translatable("weapon.blue_student." + key);
    }

    public Vec3 getMuzzleOffset() {
        return muzzleOffset;
    }

    public static StudentId fromKey(String key) {
        for (StudentId id : values()) {
            if (id.key.equals(key)) {
                return id;
            }
        }
        return SHIROKO;
    }

    public boolean hasBrForm() {
        return switch (this) {
            case HOSHINO, ALICE -> true;
            default -> false;
        };
    }
}
