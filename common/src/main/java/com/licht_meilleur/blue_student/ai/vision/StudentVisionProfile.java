package com.licht_meilleur.blue_student.ai.vision;

public record StudentVisionProfile(

        int depth,

        int horizontalResolution,

        int verticalResolution,

        double horizontalFov,

        double verticalFov

) {

    public StudentVisionProfile {

        if (depth < 1 || depth > 32) {

            throw new IllegalArgumentException(
                    "Invalid vision depth"
            );
        }

        if (horizontalResolution < 1
                || horizontalResolution > 128

                || verticalResolution < 1
                || verticalResolution > 128) {

            throw new IllegalArgumentException(
                    "Invalid vision resolution"
            );
        }

        if (!(horizontalFov > 0.0D
                && horizontalFov < 180.0D)

                || !(verticalFov > 0.0D
                && verticalFov < 180.0D)) {

            throw new IllegalArgumentException(
                    "Invalid vision FOV"
            );
        }
    }

    public static StudentVisionProfile normal() {

        return new StudentVisionProfile(
                24,
                32,
                24,
                120.0D,
                90.0D
        );
    }

    public static StudentVisionProfile lowResolution() {

        return new StudentVisionProfile(

                16,

                16,

                16,

                120.0D,

                90.0D
        );
    }

    public static StudentVisionProfile detailed() {

        return new StudentVisionProfile(

                16,

                64,

                48,

                120.0D,

                90.0D
        );
    }

    public int pixelCount() {

        return horizontalResolution
                * verticalResolution;
    }
}