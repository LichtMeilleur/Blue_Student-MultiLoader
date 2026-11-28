package com.licht_meilleur.blue_student.client.screen;

import com.licht_meilleur.blue_student.BlueStudentMod;
import com.licht_meilleur.blue_student.network.BlueStudentNetwork;
import com.licht_meilleur.blue_student.network.SaveTransceiverSelectionPayload;
import com.licht_meilleur.blue_student.student.StudentId;
import com.licht_meilleur.blue_student.student.StudentTacticalRole;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

public class TransceiverScreen extends Screen {

    /*
     * テクスチャ
     */
    private static final Identifier BG =
            BlueStudentMod.id(
                    "textures/gui/transcevar_ui.png"
            );

    private static final Identifier ON_TEXTURE =
            BlueStudentMod.id(
                    "textures/gui/transcevar_on.png"
            );

    private static final Identifier OFF_TEXTURE =
            BlueStudentMod.id(
                    "textures/gui/transcevar_off.png"
            );

    /*
     * 元画像のサイズ
     */
    private static final int BG_TEXTURE_W = 256;
    private static final int BG_TEXTURE_H = 256;

    private static final int FACE_TEXTURE_SIZE = 128;

    private static final int SWITCH_TEXTURE_W = 34;
    private static final int SWITCH_TEXTURE_H = 21;

    /*
     * GUIの表示サイズ
     */
    private static final int PANEL_WIDTH = 256;
    private static final int PANEL_HEIGHT = 256;

    /*
     * 生徒一覧
     */
    private static final int LIST_X = 18;
    private static final int LIST_Y = 52;

    private static final int LIST_WIDTH = 220;

    private static final int ROW_HEIGHT = 46;

    private static final int FACE_SIZE = 42;

    private static final int SWITCH_WIDTH = 34;
    private static final int SWITCH_HEIGHT = 21;

    private static final int VISIBLE_ROWS = 3;

    private static final int LIST_HEIGHT =
            ROW_HEIGHT * VISIBLE_ROWS;

    /*
     * スクロール位置
     */
    private int scrollIndex = 0;

    /*
     * プレイヤーの所有生徒と参加設定
     */
    private final long ownedMask;

    private long selectedMask;

    /*
     * 既存Payloadとの互換性用
     */
    private final int handId;
    private final int durationTicks;

    private Filter filter = Filter.ALL;

    private int left;
    private int top;

    public TransceiverScreen(
            long ownedMask,
            long selectedMask,
            int handId,
            int durationTicks
    ) {
        super(Component.translatable(
                "screen.blue_student.transceiver"
        ));

        this.ownedMask = ownedMask;

        this.selectedMask =
                selectedMask & ownedMask;

        this.handId = handId;

        this.durationTicks = durationTicks;
    }

    @Override
    protected void init() {

        super.init();

        left = (width - PANEL_WIDTH) / 2;
        top = (height - PANEL_HEIGHT) / 2;

        /*
         * 役割フィルター
         */
        addFilterButton(Filter.ALL, 8);
        addFilterButton(Filter.FRONTLINE, 56);
        addFilterButton(Filter.MIDLINE, 104);
        addFilterButton(Filter.BACKLINE, 152);
        addFilterButton(Filter.SUPPORT, 200);

        List<StudentId> students =
                filteredStudents();

        scrollIndex = Math.clamp(
                scrollIndex,
                0,
                getMaxScroll(students)
        );

        /*
         * 現在表示されている生徒だけ
         * ON/OFFボタンを生成する。
         */
        int end = Math.min(
                students.size(),
                scrollIndex + VISIBLE_ROWS
        );

        for (int i = scrollIndex; i < end; i++) {

            StudentId id = students.get(i);

            int row = i - scrollIndex;

            int x = left
                    + LIST_X
                    + LIST_WIDTH
                    - SWITCH_WIDTH
                    - 10;

            int y = top
                    + LIST_Y
                    + row * ROW_HEIGHT
                    + (ROW_HEIGHT - SWITCH_HEIGHT) / 2;

            addRenderableWidget(
                    new SelectionButton(
                            x,
                            y,
                            id
                    )
            );
        }

        /*
         * スクロール補助ボタン
         */
        Button upButton = Button.builder(
                        Component.literal("▲"),
                        button -> scrollBy(-1)
                )
                .bounds(
                        left + 224,
                        top + 194,
                        20,
                        18
                )
                .build();

        upButton.active =
                scrollIndex > 0;

        addRenderableWidget(upButton);

        Button downButton = Button.builder(
                        Component.literal("▼"),
                        button -> scrollBy(1)
                )
                .bounds(
                        left + 224,
                        top + 214,
                        20,
                        18
                )
                .build();

        downButton.active =
                scrollIndex < getMaxScroll(students);

        addRenderableWidget(downButton);

        /*
         * 一括選択
         */
        addRenderableWidget(
                Button.builder(
                                Component.translatable(
                                        "button.blue_student.select_all"
                                ),
                                button -> {
                                    for (StudentId id : filteredStudents()) {

                                        selectedMask |= bit(id);
                                    }

                                    sendSelection();
                                }
                        )
                        .bounds(
                                left + 18,
                                top + 196,
                                95,
                                18
                        )
                        .build()
        );

        /*
         * 一括解除
         */
        addRenderableWidget(
                Button.builder(
                                Component.translatable(
                                        "button.blue_student.clear"
                                ),
                                button -> {
                                    for (StudentId id : filteredStudents()) {

                                        selectedMask &= ~bit(id);
                                    }

                                    sendSelection();
                                }
                        )
                        .bounds(
                                left + 118,
                                top + 196,
                                95,
                                18
                        )
                        .build()
        );

        /*
         * 閉じる
         */
        addRenderableWidget(
                Button.builder(
                                Component.translatable("gui.done"),
                                button -> onClose()
                        )
                        .bounds(
                                left + 83,
                                top + 230,
                                90,
                                18
                        )
                        .build()
        );
    }

    private void addFilterButton(
            Filter value,
            int xOffset
    ) {
        Button button = Button.builder(
                        value.text(),
                        pressed -> {

                            filter = value;

                            scrollIndex = 0;

                            rebuildWidgets();
                        }
                )
                .bounds(
                        left + xOffset,
                        top + 27,
                        46,
                        18
                )
                .build();

        button.active =
                filter != value;

        addRenderableWidget(button);
    }

    /*
     * 背景と生徒情報の描画
     */
    @Override
    public void extractBackground(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY,
            float partialTick
    ) {
        super.extractBackground(
                graphics,
                mouseX,
                mouseY,
                partialTick
        );

        /*
         * トランシーバー背景
         */
        graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                BG,
                left,
                top,
                0.0F,
                0.0F,
                PANEL_WIDTH,
                PANEL_HEIGHT,
                BG_TEXTURE_W,
                BG_TEXTURE_H,
                BG_TEXTURE_W,
                BG_TEXTURE_H
        );

        /*
         * タイトル
         */
        graphics.centeredText(
                font,
                title,
                left + PANEL_WIDTH / 2,
                top + 10,
                0xFFFFFFFF
        );

        /*
         * 一覧の下地
         */
        graphics.fill(
                left + LIST_X,
                top + LIST_Y,
                left + LIST_X + LIST_WIDTH,
                top + LIST_Y + LIST_HEIGHT,
                0x55303010
        );

        List<StudentId> students =
                filteredStudents();

        if (students.isEmpty()) {

            graphics.centeredText(
                    font,
                    Component.translatable(
                            "message.blue_student.transceiver.no_students"
                    ),
                    left + PANEL_WIDTH / 2,
                    top + LIST_Y + 55,
                    0xFFFFFFFF
            );

            return;
        }

        int end = Math.min(
                students.size(),
                scrollIndex + VISIBLE_ROWS
        );

        for (int i = scrollIndex; i < end; i++) {

            StudentId id = students.get(i);

            int row = i - scrollIndex;

            int rowX = left + LIST_X;

            int rowY = top
                    + LIST_Y
                    + row * ROW_HEIGHT;

            extractStudentRow(
                    graphics,
                    id,
                    rowX,
                    rowY,
                    mouseX,
                    mouseY
            );
        }

        extractScrollbar(
                graphics,
                students.size()
        );

        /*
         * 参加人数
         */
        int selectedCount =
                Long.bitCount(
                        selectedMask & ownedMask
                );

        int ownedCount =
                Long.bitCount(ownedMask);

        graphics.centeredText(
                font,
                Component.literal(
                        selectedCount
                                + " / "
                                + ownedCount
                ),
                left + PANEL_WIDTH / 2,
                top + 218,
                0xFFFFFFFF
        );
    }

    private void extractStudentRow(
            GuiGraphicsExtractor graphics,
            StudentId id,
            int x,
            int y,
            int mouseX,
            int mouseY
    ) {
        boolean selected = isSelected(id);

        /*
         * ON/OFFで行背景を変更
         */
        int rowColor = selected
                ? 0x88606A20
                : 0x88504D25;

        graphics.fill(
                x + 1,
                y + 1,
                x + LIST_WIDTH - 8,
                y + ROW_HEIGHT - 1,
                rowColor
        );

        /*
         * 顔写真
         *
         * 128x128の画像全体を
         * 42x42で表示。
         */
        graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                id.getFaceTexture(),
                x + 3,
                y + 2,
                0.0F,
                0.0F,
                FACE_SIZE,
                FACE_SIZE,
                FACE_TEXTURE_SIZE,
                FACE_TEXTURE_SIZE,
                FACE_TEXTURE_SIZE,
                FACE_TEXTURE_SIZE
        );

        /*
         * 名前
         */
        graphics.text(
                font,
                id.getNameText(),
                x + 52,
                y + 10,
                0xFFFFFFFF,
                true
        );

        /*
         * 戦術上の役割
         */
        graphics.text(
                font,
                id.getTacticalRole().getText(),
                x + 52,
                y + 26,
                0xFFE5E5A0,
                false
        );

        /*
         * マウスが行に重なっている場合
         */
        boolean hovered =
                mouseX >= x
                        && mouseX < x + LIST_WIDTH - 8
                        && mouseY >= y
                        && mouseY < y + ROW_HEIGHT;

        if (hovered) {

            graphics.fill(
                    x + 1,
                    y + ROW_HEIGHT - 2,
                    x + LIST_WIDTH - 8,
                    y + ROW_HEIGHT - 1,
                    0xAAFFFFFF
            );
        }
    }

    /*
     * スクロールバーの描画
     */
    private void extractScrollbar(
            GuiGraphicsExtractor graphics,
            int studentCount
    ) {
        int x = left + LIST_X + LIST_WIDTH - 6;

        int y = top + LIST_Y;

        int trackHeight = LIST_HEIGHT;

        graphics.fill(
                x,
                y,
                x + 5,
                y + trackHeight,
                0x99505020
        );

        int maxScroll =
                Math.max(
                        0,
                        studentCount - VISIBLE_ROWS
                );

        if (maxScroll == 0) {

            graphics.fill(
                    x + 1,
                    y,
                    x + 4,
                    y + trackHeight,
                    0xFFBBB86A
            );

            return;
        }

        int thumbHeight = Math.max(
                12,
                trackHeight * VISIBLE_ROWS
                        / studentCount
        );

        int available =
                trackHeight - thumbHeight;

        int thumbY = y
                + available
                * scrollIndex
                / maxScroll;

        graphics.fill(
                x,
                thumbY,
                x + 5,
                thumbY + thumbHeight,
                0xFFE5DF85
        );
    }

    /*
     * マウスホイール
     */
    @Override
    public boolean mouseScrolled(
            double mouseX,
            double mouseY,
            double scrollX,
            double scrollY
    ) {
        if (scrollY == 0.0D) {

            return super.mouseScrolled(
                    mouseX,
                    mouseY,
                    scrollX,
                    scrollY
            );
        }

        boolean insideList =
                mouseX >= left + LIST_X
                        && mouseX < left + LIST_X + LIST_WIDTH
                        && mouseY >= top + LIST_Y
                        && mouseY < top + LIST_Y + LIST_HEIGHT;

        if (insideList) {

            scrollBy(
                    scrollY > 0.0D
                            ? -1
                            : 1
            );

            return true;
        }

        return super.mouseScrolled(
                mouseX,
                mouseY,
                scrollX,
                scrollY
        );
    }

    private void scrollBy(int amount) {

        int max =
                getMaxScroll(
                        filteredStudents()
                );

        int next = Math.clamp(
                scrollIndex + amount,
                0,
                max
        );

        if (next == scrollIndex) {
            return;
        }

        scrollIndex = next;

        rebuildWidgets();
    }

    private int getMaxScroll(
            List<StudentId> students
    ) {
        return Math.max(
                0,
                students.size() - VISIBLE_ROWS
        );
    }

    /*
     * 画像を使用したON/OFFボタン
     */
    private class SelectionButton extends AbstractButton {

        private final StudentId studentId;

        protected SelectionButton(
                int x,
                int y,
                StudentId id
        ) {
            super(
                    x,
                    y,
                    SWITCH_WIDTH,
                    SWITCH_HEIGHT,
                    Component.empty()
            );

            this.studentId = id;
        }

        @Override
        public void onPress(
                InputWithModifiers input
        ) {
            if (isSelected(studentId)) {

                selectedMask &= ~bit(studentId);

            } else {

                selectedMask |= bit(studentId);
            }

            /*
             * 変更を即時サーバーへ送信
             */
            sendSelection();
        }

        @Override
        protected void extractContents(
                GuiGraphicsExtractor graphics,
                int mouseX,
                int mouseY,
                float partialTick
        ) {
            Identifier texture =
                    isSelected(studentId)
                            ? ON_TEXTURE
                            : OFF_TEXTURE;

            graphics.blit(
                    RenderPipelines.GUI_TEXTURED,
                    texture,
                    getX(),
                    getY(),
                    0.0F,
                    0.0F,
                    SWITCH_WIDTH,
                    SWITCH_HEIGHT,
                    SWITCH_TEXTURE_W,
                    SWITCH_TEXTURE_H,
                    SWITCH_TEXTURE_W,
                    SWITCH_TEXTURE_H
            );

            if (isHovered()) {

                int x = getX();
                int y = getY();

                int w = this.width;
                int h = this.height;

                int color = 0xAAFFFFFF;

                graphics.fill(
                        x,
                        y,
                        x + w,
                        y + 1,
                        color
                );

                graphics.fill(
                        x,
                        y + h - 1,
                        x + w,
                        y + h,
                        color
                );

                graphics.fill(
                        x,
                        y,
                        x + 1,
                        y + h,
                        color
                );

                graphics.fill(
                        x + w - 1,
                        y,
                        x + w,
                        y + h,
                        color
                );
            }
        }

        @Override
        protected void updateWidgetNarration(
                NarrationElementOutput output
        ) {
        }
    }

    /*
     * 選択状態を即時保存
     */
    private void sendSelection() {

        BlueStudentNetwork
                .sendSaveTransceiverSelection(
                        new SaveTransceiverSelectionPayload(
                                selectedMask & ownedMask,
                                handId,
                                durationTicks
                        )
                );
    }

    /*
     * 所有している生徒のみ表示する。
     */
    private List<StudentId> filteredStudents() {

        List<StudentId> result =
                new ArrayList<>();

        for (StudentId id : StudentId.values()) {

            if ((ownedMask & bit(id)) == 0L) {
                continue;
            }

            if (filter.matches(id)) {

                result.add(id);
            }
        }

        return result;
    }

    private boolean isSelected(StudentId id) {

        return (selectedMask & bit(id)) != 0L;
    }

    private static long bit(StudentId id) {

        return 1L << id.ordinal();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private enum Filter {

        ALL(null, "all"),

        FRONTLINE(
                StudentTacticalRole.FRONTLINE,
                "frontline"
        ),

        MIDLINE(
                StudentTacticalRole.MIDLINE,
                "midline"
        ),

        BACKLINE(
                StudentTacticalRole.BACKLINE,
                "backline"
        ),

        SUPPORT(
                StudentTacticalRole.SUPPORT,
                "support"
        );

        private final StudentTacticalRole role;

        private final String key;

        Filter(
                StudentTacticalRole role,
                String key
        ) {
            this.role = role;
            this.key = key;
        }

        private boolean matches(StudentId id) {

            return role == null
                    || id.getTacticalRole() == role;
        }

        private Component text() {

            return Component.translatable(
                    "filter.blue_student." + key
            );
        }
    }
}