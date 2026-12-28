package com.licht_meilleur.blue_student.ai.vision.spatial;

public final class StudentBlockFlags {

    private StudentBlockFlags() {
    }

    public static final short UNKNOWN = 0;

    public static final short KNOWN = 1;

    public static final short AIR = 1 << 1;

    public static final short COLLIDABLE = 1 << 2;

    public static final short SUPPORT = 1 << 3;

    public static final short OCCLUDER = 1 << 4;

    public static final short CLIMBABLE = 1 << 5;

    public static final short FLUID = 1 << 6;

    public static final short DANGEROUS = 1 << 7;

    public static final short SLOWING = 1 << 8;

    public static final short INTERACTIVE = 1 << 9;

    public static final short PARTIAL_SHAPE = 1 << 10;

    /*
     * 機能別フィルター用の追加属性。
     */
    public static final short SWIMMABLE_FLUID = 1 << 11;

    public static final short DANGEROUS_FLUID = 1 << 12;

    public static final short STAIR = 1 << 13;

    public static final short RAIL = 1 << 14;

    /*
     * 機能別フィルターレイヤー。
     *
     * 列挙順は分析時の優先順位。
     * 移動時の安全性とは別に扱う。
     */
    public enum Filter {

        CLIMBING,

        SWIMMABLE_FLUID,

        DANGEROUS_FLUID,

        DANGEROUS_BLOCK,

        TERRAIN
    }

    public static boolean has(short flags, int property) {

        return (flags & property) != 0;
    }

    public static boolean isKnown(short flags) {

        return has(flags, KNOWN);
    }

    public static boolean isAir(short flags) {

        return has(flags, AIR);
    }

    public static boolean isOccluder(short flags) {

        return has(flags, OCCLUDER);
    }

    public static boolean isDangerous(short flags) {

        return has(flags, DANGEROUS)

                || has(flags, DANGEROUS_FLUID);
    }

    public static boolean isClimbingStructure(short flags) {

        return has(flags, CLIMBABLE)

                || has(flags, STAIR);
    }

    public static boolean isSwimmableFluid(short flags) {

        return has(flags, SWIMMABLE_FLUID)

                && !has(flags, DANGEROUS_FLUID);
    }

    public static boolean isDangerousFluid(short flags) {

        return has(flags, DANGEROUS_FLUID);
    }

    /*
     * 指定されたフィルターに所属するか。
     *
     * 一つのブロックが複数のフィルターに
     * 所属してもよい。
     */
    public static boolean matchesFilter(

            short flags,

            Filter filter

    ) {

        if (!isKnown(flags)) {

            return false;
        }

        return switch (filter) {

            case CLIMBING ->

                    isClimbingStructure(flags);

            case SWIMMABLE_FLUID ->

                    isSwimmableFluid(flags);

            case DANGEROUS_FLUID ->

                    isDangerousFluid(flags);

            case DANGEROUS_BLOCK ->

                    has(flags, DANGEROUS)

                            && !isDangerousFluid(flags);

            case TERRAIN ->

                    true;
        };
    }
}