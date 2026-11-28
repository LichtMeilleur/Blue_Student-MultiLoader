package com.licht_meilleur.blue_student.client;

import com.geckolib.constant.dataticket.DataTicket;
import com.licht_meilleur.blue_student.student.StudentForm;
import net.minecraft.world.item.ItemStack;

public final class StudentRenderTickets {

    public static final DataTicket<StudentForm> FORM =
            DataTicket.create(
                    "blue_student_student_form",
                    StudentForm.class
            );

    public static final DataTicket<Float> HEAD_YAW_RAD =
            DataTicket.create(
                    "blue_student_head_yaw_rad",
                    Float.class
            );

    public static final DataTicket<Float> HEAD_PITCH_RAD =
            DataTicket.create(
                    "blue_student_head_pitch_rad",
                    Float.class
            );

    public static final DataTicket<Float> ARM_YAW_RAD =
            DataTicket.create(
                    "blue_student_arm_yaw_rad",
                    Float.class
            );

    public static final DataTicket<Float> ARM_PITCH_RAD =
            DataTicket.create(
                    "blue_student_arm_pitch_rad",
                    Float.class
            );

    /*
     * ミユがゴースティング中かどうか。
     *
     * Entityの状態を描画スレッドへ安全に渡すため、
     * RenderStateへ格納する。
     */
    public static final DataTicket<Boolean> MIYU_GHOSTING =
            DataTicket.create(
                    "blue_student_miyu_ghosting",
                    Boolean.class
            );


    /*
     * 食事中に右手へ描画するアイテム。
     */
    public static final DataTicket<ItemStack> EATING_STACK =
            DataTicket.create(
                    "blue_student_eating_stack",
                    ItemStack.class
            );

    private StudentRenderTickets() {
    }
}