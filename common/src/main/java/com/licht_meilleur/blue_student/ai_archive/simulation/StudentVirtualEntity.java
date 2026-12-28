package com.licht_meilleur.blue_student.ai_archive.simulation;

import com.licht_meilleur.blue_student.ai.terrain.jump.StudentJumpProfile;

import com.licht_meilleur.blue_student.ai_archive.vision.memory.StudentSpatialMemory;
import com.licht_meilleur.blue_student.ai.vision.spatial.StudentBlockClassifier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class StudentVirtualEntity {

    /*
     * シミュレーション開始時の身体情報。
     */
    private final Vec3 origin;

    private final AABB originalBoundingBox;

    private final StudentJumpProfile profile;

    /*
     * 仮想身体の現在状態。
     */
    private Vec3 position;

    private Vec3 velocity = Vec3.ZERO;

    private boolean onGround;

    private boolean climbing;

    private boolean swimming;

    /*
     * 移動経験の評価用。
     */
    private double traveledDistance;

    private double totalDescent;

    private double lowestY;

    private double highestY;

    private int simulatedTicks;

    private final PathfinderMob source;

    public StudentVirtualEntity(PathfinderMob source) {


        this.source = source;

        this.origin = source.position();

        this.position = origin;

        this.originalBoundingBox =
                source.getBoundingBox();

        this.profile =
                StudentJumpProfile.capture(source);

        this.onGround =
                source.onGround();

        this.climbing =
                source.onClimbable();

        this.swimming =
                source.isInWater();

        this.lowestY = origin.y;

        this.highestY = origin.y;
    }

    /*
     * 仮想身体を移動させる。
     *
     * 実際のEntityやワールドには影響しない。
     */
    public void moveTo(
            Vec3 target,
            int elapsedTicks
    ) {

        Vec3 difference =
                target.subtract(position);

        traveledDistance +=
                difference.length();

        if (difference.y < 0.0D) {

            totalDescent += -difference.y;
        }

        int ticks =
                Math.max(1, elapsedTicks);

        velocity =
                difference.scale(1.0D / ticks);

        position = target;

        simulatedTicks += ticks;

        lowestY =
                Math.min(lowestY, position.y);

        highestY =
                Math.max(highestY, position.y);
    }

    /*
     * 仮想身体の衝突範囲。
     */
    public AABB getBoundingBox() {

        return getBoundingBoxAt(position);
    }

    public AABB getBoundingBoxAt(
            Vec3 target
    ) {

        return originalBoundingBox.move(

                target.subtract(origin)
        );
    }

    public void setGroundState(
            boolean onGround,
            boolean climbing,
            boolean swimming
    ) {

        this.onGround = onGround;

        this.climbing = climbing;

        this.swimming = swimming;
    }



    public PathfinderMob getSource() {

        return source;
    }

    /*
     * 仮想身体を停止させる。
     */
    public void halt() {

        velocity = Vec3.ZERO;
    }

    /*
     * ========================================
     * 身体情報。
     * ========================================
     */

    public Vec3 getOrigin() {

        return origin;
    }

    public Vec3 getPosition() {

        return position;
    }

    public Vec3 getVelocity() {

        return velocity;
    }

    public StudentJumpProfile getProfile() {

        return profile;
    }

    public double getWidth() {

        return originalBoundingBox.maxX
                - originalBoundingBox.minX;
    }

    public double getHeight() {

        return originalBoundingBox.maxY
                - originalBoundingBox.minY;
    }

    public boolean isOnGround() {

        return onGround;
    }

    public boolean isClimbing() {

        return climbing;
    }

    public boolean isSwimming() {

        return swimming;
    }

    public double getTraveledDistance() {

        return traveledDistance;
    }

    public double getTotalDescent() {

        return totalDescent;
    }

    public double getLowestY() {

        return lowestY;
    }

    public double getHighestY() {

        return highestY;
    }

    public double getNetDescent() {

        return Math.max(

                0.0D,

                origin.y - position.y
        );
    }

    public int getSimulatedTicks() {

        return simulatedTicks;
    }

    /*
     * ========================================
     * 実体生徒の身体周辺の認識。
     * ========================================
     *
     * 視覚では認識しづらい自身の身体空間、
     * 足元、直近の周辺空間を確認する。
     */
    public static void recognizeBodyEnvironment(

            PathfinderMob source,

            StudentSpatialMemory memory

    ) {

        Level level = source.level();

        long now = level.getGameTime();

        /*
         * 身体から1マス以内の局所的な範囲。
         */
        AABB box = source.getBoundingBox()
                .inflate(1.0D, 0.0D, 1.0D);

        BlockPos min = BlockPos.containing(

                box.minX,

                box.minY - 1.0D,

                box.minZ
        );

        BlockPos max = BlockPos.containing(

                box.maxX,

                box.maxY + 0.1D,

                box.maxZ
        );

        int recognized = 0;

        for (BlockPos pos :

                BlockPos.betweenClosed(min, max)) {

            if (!level.hasChunkAt(pos)

                    || level.isOutsideBuildHeight(pos)) {

                continue;
            }

            short flags =
                    StudentBlockClassifier.classify(

                            level,

                            pos
                    );

            memory.rememberBlock(

                    pos,

                    flags,

                    now
            );

            recognized++;
        }

        System.out.println(

                "[VIRTUAL-STUDENT] BODY_RECOGNITION"

                        + " Position=" + source.position()

                        + " Blocks=" + recognized
        );
    }
}