package com.licht_meilleur.blue_student.ai.goal;

import com.licht_meilleur.blue_student.ai.movement.StudentMovementMode;

import com.licht_meilleur.blue_student.ai_archive.movement.StudentMovementBrain;
import com.licht_meilleur.blue_student.ai_archive.movement.StudentFlightMovement;
import com.licht_meilleur.blue_student.ai_archive.movement.StudentMovementPurpose;
import com.licht_meilleur.blue_student.ai_archive.movement.StudentMovementRequest;

import com.licht_meilleur.blue_student.entity.AbstractStudentEntity;
import com.licht_meilleur.blue_student.entity.HinaEntity;

import com.licht_meilleur.blue_student.student.IStudentEntity;
import com.licht_meilleur.blue_student.student.StudentAiMode;
import com.licht_meilleur.blue_student.student.StudentForm;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

public class StudentSecurityGoal extends Goal {

    private final PathfinderMob mob;

    private final ISecurityPosProvider security;

    private final IStudentEntity student;

    private final double speed;

    /*
     * 新しい経路移動システムを使用するか。
     */
    private final boolean useRouteExecutor;


    private int repathCooldown = 0;

    private BlockPos lastDestination;

    private static final int REPATH_INTERVAL = 10;

    private static final double RETURN_DIST = 3.0D;

    private static final double COMMAND_RETURN_DIST = 1.0D;




    public interface ISecurityPosProvider {

        BlockPos getSecurityPos();

        void setSecurityPos(BlockPos pos);
    }

    /*
     * 既存コンストラクタ。
     */
    public StudentSecurityGoal(

            AbstractStudentEntity entity,

            double speed

    ) {

        this(
                entity,
                speed,
                false
        );
    }

    /*
     * 新方式を選択できるコンストラクタ。
     */
    public StudentSecurityGoal(

            AbstractStudentEntity entity,

            double speed,

            boolean useRouteExecutor

    ) {

        this(

                entity,

                entity,

                new ISecurityPosProvider() {

                    @Override
                    public BlockPos getSecurityPos() {

                        return entity.getSecurityPos();
                    }

                    @Override
                    public void setSecurityPos(
                            BlockPos pos
                    ) {

                        entity.setSecurityPos(pos);
                    }
                },

                speed,

                useRouteExecutor
        );
    }

    /*
     * 既存コンストラクタとの互換性。
     */
    public StudentSecurityGoal(

            PathfinderMob mob,

            IStudentEntity student,

            ISecurityPosProvider security,

            double speed

    ) {

        this(

                mob,

                student,

                security,

                speed,

                false
        );
    }

    public StudentSecurityGoal(

            PathfinderMob mob,

            IStudentEntity student,

            ISecurityPosProvider security,

            double speed,

            boolean useRouteExecutor

    ) {

        this.mob = mob;

        this.student = student;

        this.security = security;

        this.speed = speed;

        this.useRouteExecutor =
                useRouteExecutor;


        if (useRouteExecutor) {

            this.setFlags(

                    EnumSet.of(

                            Flag.MOVE,

                            Flag.LOOK,

                            Flag.JUMP
                    )
            );

        } else {

            this.setFlags(
                    EnumSet.of(Flag.MOVE)
            );
        }
    }

    private boolean isCommanded() {

        return mob instanceof AbstractStudentEntity se

                && se.hasTransceiverCommand();
    }

    private StudentAiMode getEffectiveMode() {

        if (mob instanceof AbstractStudentEntity se) {

            return se.getEffectiveAiMode();
        }

        return student.getAiMode();
    }

    private BlockPos getDestination() {

        if (mob instanceof AbstractStudentEntity se

                && se.hasTransceiverCommand()) {

            return se.getTransceiverTargetPos();
        }

        return security.getSecurityPos();
    }

    private double getReturnDistance() {

        return isCommanded()

                ? COMMAND_RETURN_DIST

                : RETURN_DIST;
    }

    private boolean canUseRouteExecutor() {

        if (!useRouteExecutor) {

            return false;
        }

        /*
         * BR専用移動には干渉しない。
         */
        if (mob instanceof AbstractStudentEntity se

                && se.getForm() == StudentForm.BR) {

            return false;
        }

        if (StudentFlightMovement.isFlying(mob)) {

            return false;
        }

        if (mob.isInLiquid()

                || mob.isPassenger()

                || mob.isNoGravity()) {

            return false;
        }

        return true;
    }

    private boolean canRunSecurity() {

        if (mob instanceof AbstractStudentEntity se

                && se.isLifeLockedForGoal()) {

            return false;
        }

        if (!mob.isAlive()) {

            return false;
        }

        if (getEffectiveMode()
                != StudentAiMode.SECURITY) {

            return false;
        }

        LivingEntity target =
                mob.getTarget();

        return target == null

                || !target.isAlive();
    }

    @Override
    public boolean canUse() {

        if (!canRunSecurity()) {

            return false;
        }

        BlockPos pos =
                getDestination();

        if (pos == null) {

            return !isCommanded();
        }

        double distance =
                getReturnDistance();

        Vec3 destination =
                StudentFlightMovement.getDestination(

                        mob,

                        pos
                );

        return mob.distanceToSqr(destination)

                > distance * distance;
    }

    @Override
    public boolean canContinueToUse() {

        StudentMovementBrain movementBrain =
                getMovementBrain();

        /*
         * 特殊移動中は着地・登攀を優先する。
         */
        if (canRunSecurity()

                && movementBrain != null

                && movementBrain.isTerrainMoving()) {

            return true;
        }

        return canUse();
    }

    @Override
    public boolean requiresUpdateEveryTick() {

        return useRouteExecutor;
    }

    @Override
    public void start() {

        repathCooldown = 0;

        lastDestination = null;
    }

    @Override
    public void stop() {

        StudentMovementBrain movementBrain =
                getMovementBrain();

        if (movementBrain != null) {

            movementBrain.stopImmediately();
        }

        StudentFlightMovement.stop(mob);

        repathCooldown = 0;

        lastDestination = null;
    }

    @Override
    public void tick() {

        StudentMovementBrain movementBrain =
                getMovementBrain();

        BlockPos pos =
                getDestination();

        /*
         * 警備地点が存在しない場合。
         */
        if (pos == null) {

            if (movementBrain != null) {

                movementBrain.requestStop();

                /*
                 * 特殊移動中の停止要求は
                 * 完了までtickを継続する。
                 */
                if (movementBrain.isTerrainMoving()) {

                    movementBrain.tick();

                    return;
                }
            }

            if (!isCommanded()) {

                security.setSecurityPos(
                        mob.blockPosition()
                );
            }

            return;
        }

        double distance =
                getReturnDistance();

        Vec3 destination =
                StudentFlightMovement.getDestination(

                        mob,

                        pos
                );

        /*
         * ヒナの着地処理。
         */
        if (mob instanceof HinaEntity hina

                && hina.isFlyLanding()) {

            if (movementBrain != null) {

                movementBrain.stopImmediately();
            }

            mob.getNavigation().stop();

            return;
        }

        /*
         * 飛行中は既存の飛行移動を使用する。
         */
        if (StudentFlightMovement.isFlying(mob)) {

            if (movementBrain != null) {

                movementBrain.stopImmediately();
            }

            if (mob.distanceToSqr(destination)

                    <= distance * distance) {

                StudentFlightMovement.stop(mob);

                return;
            }

            StudentFlightMovement.moveToward(

                    mob,

                    destination
            );

            return;
        }

        /*
         * ========================================
         * 共通移動思考による地上移動。
         * ========================================
         */
        if (canUseRouteExecutor()

                && movementBrain != null) {

            StudentMovementPurpose purpose =

                    isCommanded()

                            ? StudentMovementPurpose.RALLY

                            : StudentMovementPurpose.RETURN;

            StudentMovementMode mode =

                    speed <= 1.0D

                            ? StudentMovementMode.WALK

                            : StudentMovementMode.RUN;

            /*
             * 警備思考は目的地と目的を決定するだけ。
             *
             * 具体的な移動方法は
             * MovementBrainへ任せる。
             */
            StudentMovementRequest request =

                    StudentMovementRequest.moveTo(

                            purpose,

                            destination,

                            distance,

                            mode
                    );

            movementBrain.submit(request);

            movementBrain.tick();

            lastDestination = pos.immutable();

            return;
        }

        /*
         * ========================================
         * 従来の地上移動。
         *
         * 未移行の生徒やBRなどに使用する。
         * ========================================
         */
        if (movementBrain != null) {

            movementBrain.stopImmediately();
        }

        if (!pos.equals(lastDestination)) {

            lastDestination = pos.immutable();

            repathCooldown = 0;

            mob.getNavigation().stop();
        }

        double dist2 =
                mob.distanceToSqr(destination);

        if (dist2 <= distance * distance) {

            StudentFlightMovement.stop(mob);

            return;
        }

        if (repathCooldown > 0) {

            repathCooldown--;

            return;
        }

        repathCooldown =
                REPATH_INTERVAL;

        mob.getNavigation().moveTo(

                destination.x,

                destination.y,

                destination.z,

                speed
        );
    }

    @org.jetbrains.annotations.Nullable
    private StudentMovementBrain getMovementBrain() {

        if (!useRouteExecutor) {

            return null;
        }

        if (mob instanceof AbstractStudentEntity se) {

            return se.getMovementBrain();
        }

        return null;
    }
}