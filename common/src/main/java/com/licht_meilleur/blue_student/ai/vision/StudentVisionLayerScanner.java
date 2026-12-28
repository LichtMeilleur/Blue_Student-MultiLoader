package com.licht_meilleur.blue_student.ai.vision;

import com.licht_meilleur.blue_student.ai.vision.spatial.StudentBlockClassifier;
import com.licht_meilleur.blue_student.ai.vision.spatial.StudentBlockFlags;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class StudentVisionLayerScanner {

    private static final double EPSILON =
            1.0E-9D;

    public StudentVisionSnapshot scan(

            LivingEntity observer,

            StudentVisionProfile profile

    ) {

        long started =
                System.nanoTime();

        Level level =
                observer.level();

        Vec3 eye =
                observer.getEyePosition();

        /*
         * 身体ではなく頭の向きを使用する。
         */
        double yaw = Math.toRadians(
                observer.getYHeadRot()
        );

        double pitch = Math.toRadians(
                observer.getXRot()
        );

        /*
         * 視線の前方向。
         */
        Vec3 forward = new Vec3(

                -Math.sin(yaw) * Math.cos(pitch),

                -Math.sin(pitch),

                Math.cos(yaw) * Math.cos(pitch)
        ).normalize();

        /*
         * 視線に対する右方向。
         */
        Vec3 right = new Vec3(

                -Math.cos(yaw),

                0.0D,

                -Math.sin(yaw)
        );

        /*
         * 視線に対する上方向。
         */
        Vec3 up =
                right.cross(forward)
                        .normalize();

        int width =
                profile.horizontalResolution();

        int height =
                profile.verticalResolution();

        int pixelCount =
                profile.pixelCount();

        double horizontalScale =
                Math.tan(

                        Math.toRadians(
                                profile.horizontalFov()
                        ) / 2.0D
                );

        double verticalScale =
                Math.tan(

                        Math.toRadians(
                                profile.verticalFov()
                        ) / 2.0D
                );

        StudentVisibilityMask mask =
                new StudentVisibilityMask(

                        width,

                        height
                );

        /*
         * チャンク未ロードなどで
         * 認識を終了した方向。
         *
         * 遮蔽物による終了とは区別する。
         */
        BitSet unknownDirections =
                new BitSet(pixelCount);

        /*
         * 調査済みブロック。
         *
         * 認識結果の保存と
         * 分類結果のキャッシュを兼ねる。
         */
        Map<BlockPos, Short> observed =
                new HashMap<>();

        List<StudentVisionLayer> layers =
                new ArrayList<>();

        /*
         * 全方向区画の走査状態を準備。
         *
         * 方向は最後まで変化させない。
         */
        RayCursor[] rays =
                new RayCursor[pixelCount];

        for (int y = 0; y < height; y++) {

            for (int x = 0; x < width; x++) {

                double screenX =

                        ((x + 0.5D)
                                / width * 2.0D
                                - 1.0D)

                                * horizontalScale;

                double screenY =

                        (1.0D
                                - (y + 0.5D)
                                / height * 2.0D)

                                * verticalScale;

                /*
                 * normalizeしないことが重要。
                 *
                 * 全方向の前方成分を1に保つことで
                 * 奥行きごとの平面を構成できる。
                 */
                Vec3 direction =

                        forward

                                .add(
                                        right.scale(screenX)
                                )

                                .add(
                                        up.scale(screenY)
                                );

                int index =
                        y * width + x;

                rays[index] =
                        new RayCursor(

                                eye,

                                direction
                        );
            }
        }

        long voxelChecks = 0L;

        /*
         * ========================================
         * 手前から奥へレイヤーを作成。
         * ========================================
         */
        for (int depth = 1;
             depth <= profile.depth();
             depth++) {

            StudentVisionLayer layer =
                    new StudentVisionLayer(

                            depth,

                            width,

                            height
                    );

            double layerStart =
                    depth - 1.0D;

            double layerEnd =
                    depth;

            for (int index = 0;
                 index < pixelCount;
                 index++) {

                /*
                 * 手前で遮断された方向は
                 * ワールドを調査しない。
                 */
                if (!mask.isActive(index)) {

                    if (!unknownDirections.get(index)) {

                        layer.markOccluded(index);
                    }

                    continue;
                }

                RayCursor ray =
                        rays[index];

                /*
                 * レイヤー開始境界まで進める。
                 */
                while (ray.nextBoundary()
                        <= layerStart + EPSILON) {

                    ray.advance();
                }

                short representative =
                        StudentBlockFlags.UNKNOWN;

                /*
                 * レイヤーの内部を
                 * ブロック境界単位で調査する。
                 */
                while (true) {

                    BlockPos pos =
                            ray.blockPosition();

                    voxelChecks++;

                    /*
                     * 既に調査済みなら再利用する。
                     */
                    Short cached =
                            observed.get(pos);

                    short flags;

                    if (cached != null) {

                        flags = cached;

                    } else {

                        flags =
                                StudentBlockClassifier.classify(

                                        level,

                                        pos
                                );

                        if (StudentBlockFlags.isKnown(
                                flags
                        )) {

                            observed.put(

                                    pos,

                                    flags
                            );
                        }
                    }

                    /*
                     * 未ロードチャンクなど。
                     */
                    if (!StudentBlockFlags.isKnown(
                            flags
                    )) {

                        unknownDirections.set(
                                index
                        );

                        mask.block(index);

                        break;
                    }

                    /*
                     * 同一レイヤー内で複数のブロックを
                     * 通った場合は重要なものを代表にする。
                     */
                    if (getPriority(flags)
                            > getPriority(representative)) {

                        representative =
                                flags;
                    }

                    /*
                     * 完全遮蔽物に到達。
                     *
                     * このブロックまでは認識するが、
                     * これより奥は調べない。
                     */
                    if (StudentBlockFlags.isOccluder(
                            flags
                    )) {

                        representative =
                                flags;

                        mask.block(index);

                        break;
                    }

                    /*
                     * 次のブロックが
                     * 次レイヤーにある場合。
                     */
                    if (ray.nextBoundary()
                            >= layerEnd - EPSILON) {

                        break;
                    }

                    /*
                     * 次のブロックへ進む。
                     */
                    ray.advance();
                }

                layer.setCell(

                        index,

                        representative
                );
            }

            /*
             * このレイヤーから
             * 次レイヤーへ伝播するマスク。
             */
            layer.setOutgoingMask(
                    mask.copyBits()
            );

            layers.add(layer);
        }

        return new StudentVisionSnapshot(

                eye,

                forward,

                profile,

                level.getGameTime(),

                layers,

                observed,

                pixelCount,

                voxelChecks,

                System.nanoTime() - started
        );
    }

    /*
     * レイヤー画像に表示する代表属性の優先度。
     *
     * 実際に観測された全ブロックは
     * observedBlocksに別途保存される。
     */
    private static int getPriority(short flags) {

        if (!StudentBlockFlags.isKnown(flags)) {

            return 0;
        }

        if (StudentBlockFlags.isOccluder(flags)) {

            return 7;
        }

        if (StudentBlockFlags.has(

                flags,

                StudentBlockFlags.DANGEROUS

        )) {

            return 6;
        }

        if (StudentBlockFlags.has(

                flags,

                StudentBlockFlags.CLIMBABLE

        )) {

            return 5;
        }

        if (StudentBlockFlags.has(

                flags,

                StudentBlockFlags.FLUID

        )) {

            return 4;
        }

        if (StudentBlockFlags.has(

                flags,

                StudentBlockFlags.COLLIDABLE

        )) {

            return 3;
        }

        if (!StudentBlockFlags.isAir(flags)) {

            return 2;
        }

        return 1;
    }

    /*
     * ========================================
     * DDAによるブロック境界走査。
     * ========================================
     *
     * 視線が次にX/Y/Zのどの境界を
     * 横切るか計算する。
     */
    private static final class RayCursor {

        private int x;

        private int y;

        private int z;

        private final int stepX;

        private final int stepY;

        private final int stepZ;

        private final double deltaX;

        private final double deltaY;

        private final double deltaZ;

        private double nextX;

        private double nextY;

        private double nextZ;

        private RayCursor(

                Vec3 origin,

                Vec3 direction

        ) {

            x = (int) Math.floor(origin.x);

            y = (int) Math.floor(origin.y);

            z = (int) Math.floor(origin.z);

            stepX = getStep(direction.x);

            stepY = getStep(direction.y);

            stepZ = getStep(direction.z);

            deltaX = getDelta(direction.x);

            deltaY = getDelta(direction.y);

            deltaZ = getDelta(direction.z);

            nextX = firstBoundary(

                    origin.x,

                    x,

                    direction.x,

                    stepX
            );

            nextY = firstBoundary(

                    origin.y,

                    y,

                    direction.y,

                    stepY
            );

            nextZ = firstBoundary(

                    origin.z,

                    z,

                    direction.z,

                    stepZ
            );
        }

        private static int getStep(
                double direction
        ) {

            if (direction > EPSILON) {

                return 1;
            }

            if (direction < -EPSILON) {

                return -1;
            }

            return 0;
        }

        private static double getDelta(
                double direction
        ) {

            if (Math.abs(direction) < EPSILON) {

                return Double.POSITIVE_INFINITY;
            }

            return Math.abs(
                    1.0D / direction
            );
        }

        private static double firstBoundary(

                double origin,

                int block,

                double direction,

                int step

        ) {

            if (step == 0) {

                return Double.POSITIVE_INFINITY;
            }

            double boundary =

                    step > 0

                            ? block + 1.0D

                            : block;

            return Math.max(

                    0.0D,

                    (boundary - origin)
                            / direction
            );
        }

        public double nextBoundary() {

            return Math.min(

                    nextX,

                    Math.min(nextY, nextZ)
            );
        }

        public void advance() {

            double boundary =
                    nextBoundary();

            /*
             * 複数軸の境界を同時に通過する場合は
             * まとめて座標を更新する。
             */
            if (nextX <= boundary + EPSILON) {

                x += stepX;

                nextX += deltaX;
            }

            if (nextY <= boundary + EPSILON) {

                y += stepY;

                nextY += deltaY;
            }

            if (nextZ <= boundary + EPSILON) {

                z += stepZ;

                nextZ += deltaZ;
            }
        }

        public BlockPos blockPosition() {

            return new BlockPos(

                    x,

                    y,

                    z
            );
        }
    }
}