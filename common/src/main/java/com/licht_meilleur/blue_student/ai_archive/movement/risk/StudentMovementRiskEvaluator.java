package com.licht_meilleur.blue_student.ai_archive.movement.risk;

public final class StudentMovementRiskEvaluator {

    public enum Method {

        WALK,

        PRECISE_WALK,

        JUMP,

        CLIMB,

        DROP
    }

    /*
     * ========================================
     * 評価に利用する情報。
     * ========================================
     */

    public record Context(

            Method method,

            boolean destinationKnown,

            boolean movementPathKnown,

            boolean destinationSafe,

            boolean physicallyPossible,

            boolean narrowLanding,

            boolean fallHazard,

            boolean continuationKnown,

            boolean continuationPossible,

            boolean returnRouteKnown,

            boolean returnRoutePossible,

            int previousFailures

    ) {
    }

    public record Evaluation(

            StudentRiskLevel level,

            String reason

    ) {

        public boolean isExecutable() {

            return level.isExecutable();
        }
    }

    private StudentMovementRiskEvaluator() {
    }

    /*
     * ========================================
     * 危険度評価。
     * ========================================
     */

    public static Evaluation evaluate(
            Context context
    ) {

        /*
         * 危険と確認できた移動先。
         */
        if (context.destinationKnown()

                && !context.destinationSafe()) {

            return new Evaluation(

                    StudentRiskLevel.FORBIDDEN,

                    "unsafe_destination"
            );
        }

        /*
         * 衝突などによって物理的に実行不能。
         */
        if (context.movementPathKnown()

                && !context.physicallyPossible()) {

            return new Evaluation(

                    StudentRiskLevel.FORBIDDEN,

                    "physically_impossible"
            );
        }

        /*
         * 地形情報・物理判定が不足している。
         */
        if (!context.destinationKnown()

                || !context.movementPathKnown()) {

            return new Evaluation(

                    StudentRiskLevel.UNKNOWN,

                    "insufficient_terrain_information"
            );
        }

        /*
         * 到達後に先へ進めず、
         * 元の経路にも戻れない。
         *
         * 通常移動での中継地点を想定。
         */
        if (context.continuationKnown()

                && !context.continuationPossible()

                && context.returnRouteKnown()

                && !context.returnRoutePossible()) {

            return new Evaluation(

                    StudentRiskLevel.CRITICAL,

                    "confirmed_dead_end"
            );
        }

        /*
         * 移動方法ごとの基礎危険度。
         */
        StudentRiskLevel risk = switch (

                context.method()

                ) {

            case WALK ->

                    StudentRiskLevel.SAFE;

            case PRECISE_WALK ->

                    StudentRiskLevel.LOW;

            case JUMP, CLIMB, DROP ->

                    StudentRiskLevel.MODERATE;
        };

        String reason = "base_movement_risk";

        /*
         * 着地余裕の少ない足場。
         */
        if (context.narrowLanding()) {

            StudentRiskLevel narrowRisk =

                    context.method() == Method.PRECISE_WALK

                            ? StudentRiskLevel.LOW

                            : StudentRiskLevel.HIGH;

            if (narrowRisk.severity() > risk.severity()) {

                risk = narrowRisk;

                reason = "narrow_landing";
            }
        }

        /*
         * 転落すると危険な地形。
         */
        if (context.fallHazard()) {

            StudentRiskLevel fallRisk =

                    context.method() == Method.PRECISE_WALK

                            ? StudentRiskLevel.MODERATE

                            : StudentRiskLevel.HIGH;

            if (fallRisk.severity() > risk.severity()) {

                risk = fallRisk;

                reason = "fall_hazard";
            }
        }

        /*
         * その先の経路が未確認。
         */
        if (!context.continuationKnown()) {

            if (risk.severity()

                    < StudentRiskLevel.MODERATE.severity()) {

                risk = StudentRiskLevel.MODERATE;

                reason = "continuation_unconfirmed";
            }

        } else if (!context.continuationPossible()) {

            risk = StudentRiskLevel.max(

                    risk,

                    StudentRiskLevel.HIGH
            );

            reason = "continuation_unavailable";
        }

        /*
         * 復帰経路が存在しない、または未確認。
         */
        if (context.fallHazard()

                && (

                !context.returnRouteKnown()

                        || !context.returnRoutePossible()

        )) {

            risk = StudentRiskLevel.max(

                    risk,

                    StudentRiskLevel.HIGH
            );

            reason = "recovery_route_unconfirmed";
        }

        /*
         * 過去の失敗経験を反映する。
         *
         * 失敗履歴は同じ地形・同じ移動条件のものを
         * 呼び出し側から渡す。
         */
        if (context.previousFailures() >= 2) {

            risk = StudentRiskLevel.max(

                    risk,

                    StudentRiskLevel.HIGH
            );

            reason = "repeated_movement_failure";
        }

        if (context.previousFailures() >= 4) {

            risk = StudentRiskLevel.max(

                    risk,

                    StudentRiskLevel.CRITICAL
            );

            reason = "repeated_critical_failure";
        }

        return new Evaluation(

                risk,

                reason
        );
    }
}