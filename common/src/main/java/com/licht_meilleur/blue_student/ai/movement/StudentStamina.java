package com.licht_meilleur.blue_student.ai.movement;

public final class StudentStamina {

    public static final float MAX_STAMINA = 100.0F;

    /*
     * スプリント消費量。
     * 100tick（5秒）で使い切る。
     */
    private static final float SPRINT_COST = 1.0F;

    /*
     * 毎tickの自然回復量。
     */
    private static final float RECOVERY_AMOUNT = 0.5F;

    /*
     * スプリント終了後の回復待機時間。
     */
    private static final int RECOVERY_DELAY = 20;

    /*
     * 疲労状態から復帰するための最低残量。
     */
    private static final float RESTART_STAMINA = 30.0F;

    private float stamina = MAX_STAMINA;

    private int recoveryDelayTicks;

    private boolean exhausted;

    public void tick(boolean sprinting) {

        /*
         * スプリント中。
         */
        if (sprinting && canSprint()) {

            stamina = Math.max(
                    0.0F,
                    stamina - SPRINT_COST
            );

            recoveryDelayTicks = RECOVERY_DELAY;

            if (stamina <= 0.0F) {

                exhausted = true;
            }

            return;
        }

        /*
         * スプリント直後の回復待機。
         */
        if (recoveryDelayTicks > 0) {

            recoveryDelayTicks--;

            return;
        }

        /*
         * 自然回復。
         */
        stamina = Math.min(

                MAX_STAMINA,

                stamina + RECOVERY_AMOUNT
        );

        /*
         * 一定量まで回復したら
         * 再びスプリントを許可する。
         */
        if (exhausted
                && stamina >= RESTART_STAMINA) {

            exhausted = false;
        }
    }

    public boolean canSprint() {

        return !exhausted
                && stamina > 0.0F;
    }

    public boolean isExhausted() {

        return exhausted;
    }

    public float getStamina() {

        return stamina;
    }

    public float getRatio() {

        return stamina / MAX_STAMINA;
    }

    public void restore(float amount) {

        stamina = Math.min(

                MAX_STAMINA,

                stamina + Math.max(0.0F, amount)
        );

        if (stamina >= RESTART_STAMINA) {

            exhausted = false;
        }
    }

    public void reset() {

        stamina = MAX_STAMINA;

        exhausted = false;

        recoveryDelayTicks = 0;
    }
}