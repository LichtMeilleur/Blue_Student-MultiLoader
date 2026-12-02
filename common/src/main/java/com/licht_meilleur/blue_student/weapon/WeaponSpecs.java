package com.licht_meilleur.blue_student.weapon;

import com.licht_meilleur.blue_student.student.IStudentEntity;
import com.licht_meilleur.blue_student.student.StudentForm;
import com.licht_meilleur.blue_student.student.StudentId;

public class WeaponSpecs {

    // ========================================
    // 通常形態
    // ========================================

    /*
     * シロコ：アサルトライフル
     *
     * 標準的な射程・威力・連射性能。
     */
    private static final WeaponSpec SHIROKO_MAIN =
            WeaponSpec.projectile(
                    16, 2, 3.5f,
                    3.0f, 0.04f, 1,
                    0.0f, true,
                    5.0, 14.0,
                    30, 20, 0, 3.5, false,
                    WeaponSpec.FxType.BULLET,
                    1.0f, 6,
                    WeaponSpec.MuzzleLocator.MUZZLE
            );

    /*
     * ホシノ：ショットガン
     *
     * 近距離での高火力と制圧力。
     * ノックバックによる距離確保を重視。
     */
    private static final WeaponSpec HOSHINO_MAIN =
            WeaponSpec.projectile(
                    10, 15, 4.0f,
                    2.0f, 0.25f, 8,
                    3.0f, true,
                    2.0, 8.0,
                    5, 43, 0, 1.5, false,
                    WeaponSpec.FxType.SHOTGUN,
                    3.0f, 12,
                    WeaponSpec.MuzzleLocator.MUZZLE
            );

    /*
     * ヒナ：マシンガン
     *
     * 高火力・大容量マガジン。
     * 継続的な射撃による制圧。
     */
    private static final WeaponSpec HINA_MAIN =
            WeaponSpec.projectile(
                    16, 2, 4.0f,
                    3.0f, 0.04f, 1,
                    0.0f, true,
                    7.0, 16.0,
                    100, 24, 0, 3.5, false,
                    WeaponSpec.FxType.BULLET,
                    1.0f, 6,
                    WeaponSpec.MuzzleLocator.MUZZLE
            );

    /*
     * キサキ：支援用武器
     *
     * 支援役として十分な自衛能力を持つ。
     */
    private static final WeaponSpec KISAKI_MAIN =
            WeaponSpec.projectile(
                    16, 2, 2.5f,
                    3.0f, 0.04f, 1,
                    0.0f, true,
                    4.0, 10.0,
                    50, 37, 0, 3.5, false,
                    WeaponSpec.FxType.BULLET,
                    1.0f, 6,
                    WeaponSpec.MuzzleLocator.MUZZLE
            );

    /*
     * アリス：レールガン
     *
     * 長射程・高威力。
     * 既存性能を維持。
     */
    private static final WeaponSpec ALICE_MAIN =
            WeaponSpec.hitscan(
                    40, 20, 18.0f,
                    0.0f, 0.0f, 1,
                    1.5f, true,
                    8.0, 18.0,
                    1, 20, 0, 3.5, true,
                    WeaponSpec.FxType.RAILGUN,
                    2.0f, 18,
                    WeaponSpec.MuzzleLocator.MUZZLE
            );

    /*
     * マリー：デザートイーグル
     *
     * 大口径ハンドガンとしての威力を維持。
     */
    public static final WeaponSpec MARIE_MAIN =
            WeaponSpec.hitscan(
                    16, 3, 5.0f,
                    3.0f, 0.04f, 1,
                    1.0f, true,
                    4.0, 10.0,
                    9, 20, 0, 3.5, false,
                    WeaponSpec.FxType.BULLET,
                    1.0f, 6,
                    WeaponSpec.MuzzleLocator.MUZZLE
            );

    /*
     * ヒカリ：通常武器
     */
    public static final WeaponSpec HIKARI_MAIN =
            WeaponSpec.hitscan(
                    16, 2, 3.0f,
                    3.0f, 0.04f, 1,
                    0.0f, true,
                    4.0, 10.0,
                    9, 20, 0, 3.5, false,
                    WeaponSpec.FxType.BULLET,
                    1.0f, 6,
                    WeaponSpec.MuzzleLocator.MUZZLE
            );

    /*
     * ノゾミ：通常武器
     */
    public static final WeaponSpec NOZOMI_MAIN =
            WeaponSpec.hitscan(
                    16, 2, 3.0f,
                    3.0f, 0.04f, 1,
                    0.0f, true,
                    4.0, 10.0,
                    9, 20, 0, 3.5, false,
                    WeaponSpec.FxType.BULLET,
                    1.0f, 6,
                    WeaponSpec.MuzzleLocator.MUZZLE
            );

    /*
     * ミユ：スナイパーライフル
     *
     * 連射性能よりも一発の威力を重視。
     */
    public static final WeaponSpec MIYU_MAIN =
            WeaponSpec.hitscan(
                    25, 20, 10.0f,
                    5.0f, 0.04f, 1,
                    0.5f, true,
                    4.0, 25.0,
                    9, 20, 0, 3.5, false,
                    WeaponSpec.FxType.SNIPER,
                    1.0f, 12,
                    WeaponSpec.MuzzleLocator.MUZZLE
            );


    // ========================================
    // 特殊武器
    // ========================================

    /*
     * アリス：HYPER
     *
     * 既存性能を維持。
     */
    public static final WeaponSpec ALICE_HYPER =
            WeaponSpec.hitscan(
                    48, 80, 14.0f,
                    0.0f, 0.0f, 1,
                    0.0f, true,
                    0.0, 48.0,
                    1, 1, 0, 0.0, true,
                    WeaponSpec.FxType.RAILGUN_HYPER,
                    1.0f, 20,
                    WeaponSpec.MuzzleLocator.MUZZLE
            );


    // ========================================
    // BR形態：ホシノ
    // ========================================

    /*
     * ホシノBR：メインショットガン
     *
     * 既存性能を維持。
     */
    private static final WeaponSpec HOSHINO_BR_MAIN =
            WeaponSpec.projectile(
                    12, 10, 3.5f,
                    2.2f, 0.22f, 8,
                    2.5f, true,
                    2.5, 8.0,
                    16, 35, 0, 4.0, false,
                    WeaponSpec.FxType.SHOTGUN,
                    3.0f, 12,
                    WeaponSpec.MuzzleLocator.MUZZLE
            );

    /*
     * ホシノBR：サブハンドガン
     */
    private static final WeaponSpec HOSHINO_BR_SUB =
            WeaponSpec.hitscan(
                    16, 0, 1.4f,
                    0.0f, 0.04f, 1,
                    0.0f, true,
                    1.5, 14.0,
                    15, 25, 0, 3.5, true,
                    WeaponSpec.FxType.BULLET,
                    1.0f, 2,
                    WeaponSpec.MuzzleLocator.SUB_MUZZLE
            );


    // ========================================
    // BR形態：アリス
    // ========================================

    /*
     * アリスBR：メイン武器
     */
    private static final WeaponSpec ALICE_BR_MAIN =
            WeaponSpec.projectile(
                    16, 2, 2.5f,
                    2.2f, 0.22f, 8,
                    0.5f, true,
                    2.5, 12.0,
                    5, 35, 0, 4.0, false,
                    WeaponSpec.FxType.RAILGUN,
                    3.0f, 12,
                    WeaponSpec.MuzzleLocator.MUZZLE
            );

    /*
     * アリスBR：左サブ武器
     */
    private static final WeaponSpec ALICE_BR_SUB_L =
            WeaponSpec.hitscan(
                    18, 30, 5.0f,
                    0.0f, 0.04f, 1,
                    0.0f, true,
                    1.5, 14.0,
                    15, 25, 0, 3.5, true,
                    WeaponSpec.FxType.BULLET,
                    1.5f, 8,
                    WeaponSpec.MuzzleLocator.LEFT_SUB_MUZZLE
            );

    /*
     * アリスBR：右サブ武器
     */
    private static final WeaponSpec ALICE_BR_SUB_R =
            WeaponSpec.hitscan(
                    18, 30, 5.0f,
                    0.0f, 0.04f, 1,
                    0.0f, true,
                    1.5, 14.0,
                    15, 25, 0, 3.5, true,
                    WeaponSpec.FxType.BULLET,
                    1.5f, 8,
                    WeaponSpec.MuzzleLocator.RIGHT_SUB_MUZZLE
            );


    // ========================================
    // 列車スキル
    // ========================================

    /*
     * 左側機銃
     */
    public static WeaponSpec forGunTrainLeft() {

        return WeaponSpec.projectile(
                30.0, 2, 5.0f,
                2.6f, 0.01f, 1,
                0.2f, false,
                3.0, 24.0,
                999, 0, 0, 2.0, true,
                WeaponSpec.FxType.BULLET,
                0.04f, 4,
                WeaponSpec.MuzzleLocator.LEFT_SUB_MUZZLE
        );
    }

    /*
     * 右側機銃
     */
    public static WeaponSpec forGunTrainRight() {

        return WeaponSpec.projectile(
                30.0, 2, 5.0f,
                2.6f, 0.01f, 1,
                0.2f, false,
                3.0, 24.0,
                999, 0, 0, 2.0, true,
                WeaponSpec.FxType.BULLET,
                0.04f, 4,
                WeaponSpec.MuzzleLocator.RIGHT_SUB_MUZZLE
        );
    }


    // ========================================
    // 通常フォーム用API
    // ========================================

    public static WeaponSpec forStudent(StudentId id) {

        return switch (id) {

            case SHIROKO -> SHIROKO_MAIN;

            case HOSHINO -> HOSHINO_MAIN;

            case HINA -> HINA_MAIN;

            case KISAKI -> KISAKI_MAIN;

            case ALICE -> ALICE_MAIN;

            case MARIE -> MARIE_MAIN;

            case HIKARI -> HIKARI_MAIN;

            case NOZOMI -> NOZOMI_MAIN;

            case MIYU -> MIYU_MAIN;
        };
    }


    // ========================================
    // フォーム・射撃チャンネル対応API
    // ========================================

    public static WeaponSpec forStudent(

            StudentId id,

            StudentForm form,

            IStudentEntity.FireChannel ch
    ) {

        if (ch == null) {

            ch = IStudentEntity.FireChannel.MAIN;
        }

        return switch (id) {

            case HOSHINO -> {

                if (form == StudentForm.BR) {

                    yield ch == IStudentEntity.FireChannel.MAIN

                            ? HOSHINO_BR_MAIN

                            : HOSHINO_BR_SUB;
                }

                yield HOSHINO_MAIN;
            }

            case ALICE -> {

                if (form == StudentForm.BR) {

                    yield switch (ch) {

                        case MAIN -> ALICE_BR_MAIN;

                        case SUB_L -> ALICE_BR_SUB_L;

                        case SUB_R -> ALICE_BR_SUB_R;
                    };
                }

                yield ALICE_MAIN;
            }

            default -> forStudent(id);
        };
    }
}