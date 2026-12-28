package com.licht_meilleur.blue_student.ai_archive.movement.graph;

import com.licht_meilleur.blue_student.ai_archive.movement.risk.StudentRiskLevel;
import net.minecraft.core.BlockPos;

public record StudentTerrainEdge(

        BlockPos from,

        BlockPos to,

        Method method,

        StudentRiskLevel risk,

        double estimatedTicks,

        Verification verification

) {

    public enum Method {

        WALK,

        PRECISE_WALK,

        STEP_UP,

        STEP_DOWN,

        JUMP,

        CLIMB,

        DROP
    }

    /*
     * 接続がどこまで確認されているか。
     */
    public enum Verification {

        /*
         * 記憶上の位置関係から推定した候補。
         */
        CANDIDATE,

        /*
         * 記憶地形から接続を確認した。
         *
         * 実際のワールドでの再検証が必要。
         */
        MEMORY_CHECKED,

        /*
         * 身体能力と物理判定を確認した。
         */
        PHYSICS_CHECKED,

        /*
         * 実際に移動して成功した経験がある。
         */
        EXPERIENCED
    }

    public StudentTerrainEdge {

        from = from.immutable();

        to = to.immutable();
    }

    public double cost(
            double riskWeight
    ) {

        if (risk == StudentRiskLevel.FORBIDDEN

                || risk == StudentRiskLevel.UNKNOWN) {

            return Double.POSITIVE_INFINITY;
        }

        double riskCost =

                risk.severity()

                        * risk.severity()

                        * Math.max(0.0D, riskWeight);

        double uncertaintyCost = switch (verification) {

            case CANDIDATE -> 12.0D;

            case MEMORY_CHECKED -> 3.0D;

            case PHYSICS_CHECKED, EXPERIENCED -> 0.0D;
        };

        return estimatedTicks

                + riskCost

                + uncertaintyCost;
    }

    public boolean isSpecialMovement() {

        return method == Method.JUMP

                || method == Method.CLIMB

                || method == Method.DROP

                || method == Method.STEP_UP;
    }

    public boolean requiresVerification() {

        return verification == Verification.CANDIDATE

                || verification == Verification.MEMORY_CHECKED;
    }
}