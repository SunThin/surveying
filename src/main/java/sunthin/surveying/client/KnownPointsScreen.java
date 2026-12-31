package sunthin.surveying.client;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import sunthin.surveying.KnownCoordinate;
import sunthin.surveying.KnownCoordinates;

public class KnownPointsScreen extends Screen {
    private static final float TITLE_SCALE = 1.25F;
    private static final float COORD_SCALE = 1.25F;
    private static final int SCROLLBAR_GAP = 4;
    private static final int SCROLLBAR_SIZE = 6;
    private static final int THUMB_SIZE = 15;
    private static final int DONE_BUTTON_HEIGHT = 20;
    private static final int DONE_BUTTON_GAP = 10;
    private static final int CONTENT_PADDING = 6;
    private static final int LINE_SPACING = 2;

    private List<KnownCoordinate> coordinates = List.of();
    private int contentWidth;
    private int contentHeight;

    private float scrollOffsetX;
    private float scrollOffsetY;
    private boolean draggingHorizontal;
    private boolean draggingVertical;

    public KnownPointsScreen() {
        super(Component.translatable("screen.surveying.known_points"));
        this.coordinates = SurveyingClientConfig.getCoordinates();
    }

    @Override
    protected void init() {
        int lineHeight = lineHeight();
        this.contentHeight = coordinates.size() * lineHeight;
        int maxWidth = 0;
        for (KnownCoordinate c : coordinates) {
            maxWidth = Math.max(maxWidth, (int) (this.font.width(displayText(c)) * COORD_SCALE));
        }
        this.contentWidth = maxWidth;

        this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> this.onClose())
                .bounds(this.width / 2 - 100, doneButtonTop(), 200, DONE_BUTTON_HEIGHT)
                .build());
    }

    private int lineHeight() {
        return (int) (this.font.lineHeight * COORD_SCALE) + LINE_SPACING;
    }

    private int marginX() {
        return this.width / 4;
    }

    private int marginY() {
        return this.height / 8;
    }

    private int doneButtonTop() {
        return this.height - DONE_BUTTON_GAP - DONE_BUTTON_HEIGHT;
    }

    private int boxLeft() {
        return marginX();
    }

    private int boxTop() {
        return marginY();
    }

    private int boxRight() {
        return this.width - marginX();
    }

    private int boxBottom() {
        return doneButtonTop() - DONE_BUTTON_GAP;
    }

    private boolean showVerticalScrollBar() {
        return contentHeight > boxBottom() - boxTop() - 2 * CONTENT_PADDING;
    }

    private boolean showHorizontalScrollBar() {
        return contentWidth > boxRight() - boxLeft() - 2 * CONTENT_PADDING;
    }

    private int verticalScrollBarX() {
        return boxRight() + SCROLLBAR_GAP;
    }

    private int verticalScrollBarTop() {
        return boxTop();
    }

    private int verticalScrollBarBottom() {
        return boxBottom();
    }

    private int horizontalScrollBarY() {
        return boxBottom() + SCROLLBAR_GAP;
    }

    private int horizontalScrollBarLeft() {
        return boxLeft();
    }

    private int horizontalScrollBarRight() {
        return boxRight();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);

        int centerX = this.width / 2;
        int centerY = marginY() / 2;
        graphics.pose().pushPose();
        graphics.pose().scale(TITLE_SCALE, TITLE_SCALE, 1.0F);
        graphics.drawCenteredString(this.font, this.title,
                (int) (centerX / TITLE_SCALE),
                (int) (centerY / TITLE_SCALE - this.font.lineHeight / 2.0),
                0xFFFFFF);
        graphics.pose().popPose();

        graphics.fill(boxLeft() - 1, boxTop() - 1, boxRight() + 1, boxBottom() + 1, 0xFFFFFFFF);
        graphics.fill(boxLeft(), boxTop(), boxRight(), boxBottom(), 0xFF000000);

        renderEntries(graphics);
        renderHoverHighlight(graphics, mouseX, mouseY);

        if (showVerticalScrollBar()) {
            renderVerticalScrollBar(graphics);
        }
        if (showHorizontalScrollBar()) {
            renderHorizontalScrollBar(graphics);
        }
    }

    private void renderEntries(GuiGraphics graphics) {
        int lineHeight = lineHeight();
        int visibleWidth = boxRight() - boxLeft() - 2 * CONTENT_PADDING;
        int visibleHeight = boxBottom() - boxTop() - 2 * CONTENT_PADDING;
        int scrollPixelsX = (int) (scrollOffsetX * Math.max(0, contentWidth - visibleWidth));
        int scrollPixelsY = (int) (scrollOffsetY * Math.max(0, contentHeight - visibleHeight));
        int contentX = boxLeft() + CONTENT_PADDING - scrollPixelsX;
        int visibleTop = boxTop() + CONTENT_PADDING;
        int visibleBottom = boxBottom() - CONTENT_PADDING;

        for (int i = 0; i < coordinates.size(); i++) {
            int y = visibleTop + i * lineHeight - scrollPixelsY;
            if (y + lineHeight < visibleTop || y > visibleBottom) {
                continue;
            }
            graphics.pose().pushPose();
            graphics.pose().scale(COORD_SCALE, COORD_SCALE, 1.0F);
            graphics.drawString(this.font, displayText(coordinates.get(i)),
                    (int) (contentX / COORD_SCALE), (int) (y / COORD_SCALE), 0xFFFFFF);
            graphics.pose().popPose();
        }
    }

    private static String displayText(KnownCoordinate c) {
        return c.toLine();
    }

    private void renderVerticalScrollBar(GuiGraphics graphics) {
        int x = verticalScrollBarX();
        int top = verticalScrollBarTop();
        int bottom = verticalScrollBarBottom();
        int trackHeight = bottom - top;
        int thumbY = top + (int) ((trackHeight - THUMB_SIZE) * scrollOffsetY);

        graphics.fill(x, top, x + SCROLLBAR_SIZE, bottom, 0xFF404040);
        graphics.fill(x, thumbY, x + SCROLLBAR_SIZE, thumbY + THUMB_SIZE, 0xFFC0C0C0);
        graphics.fill(x, thumbY, x + SCROLLBAR_SIZE, thumbY + 1, 0xFFFFFFFF);
        graphics.fill(x, thumbY + THUMB_SIZE - 1, x + SCROLLBAR_SIZE, thumbY + THUMB_SIZE, 0xFF000000);
    }

    private void renderHorizontalScrollBar(GuiGraphics graphics) {
        int y = horizontalScrollBarY();
        int left = horizontalScrollBarLeft();
        int right = horizontalScrollBarRight();
        int trackWidth = right - left;
        int thumbX = left + (int) ((trackWidth - THUMB_SIZE) * scrollOffsetX);

        graphics.fill(left, y, right, y + SCROLLBAR_SIZE, 0xFF404040);
        graphics.fill(thumbX, y, thumbX + THUMB_SIZE, y + SCROLLBAR_SIZE, 0xFFC0C0C0);
        graphics.fill(thumbX, y, thumbX + 1, y + SCROLLBAR_SIZE, 0xFFFFFFFF);
        graphics.fill(thumbX + THUMB_SIZE - 1, y, thumbX + THUMB_SIZE, y + SCROLLBAR_SIZE, 0xFF000000);
    }

    private boolean isOverVerticalScrollBar(double mouseX, double mouseY) {
        return showVerticalScrollBar()
                && mouseX >= verticalScrollBarX() && mouseX <= verticalScrollBarX() + SCROLLBAR_SIZE
                && mouseY >= verticalScrollBarTop() && mouseY <= verticalScrollBarBottom();
    }

    private boolean isOverHorizontalScrollBar(double mouseX, double mouseY) {
        return showHorizontalScrollBar()
                && mouseX >= horizontalScrollBarLeft() && mouseX <= horizontalScrollBarRight()
                && mouseY >= horizontalScrollBarY() && mouseY <= horizontalScrollBarY() + SCROLLBAR_SIZE;
    }

    private void updateVerticalScroll(double mouseY) {
        int top = verticalScrollBarTop();
        int trackHeight = verticalScrollBarBottom() - top;
        if (trackHeight <= THUMB_SIZE) {
            this.scrollOffsetY = 0.0F;
            return;
        }
        float value = (float) (mouseY - top - THUMB_SIZE / 2.0) / (trackHeight - THUMB_SIZE);
        this.scrollOffsetY = Math.max(0.0F, Math.min(1.0F, value));
    }

    private void updateHorizontalScroll(double mouseX) {
        int left = horizontalScrollBarLeft();
        int trackWidth = horizontalScrollBarRight() - left;
        if (trackWidth <= THUMB_SIZE) {
            this.scrollOffsetX = 0.0F;
            return;
        }
        float value = (float) (mouseX - left - THUMB_SIZE / 2.0) / (trackWidth - THUMB_SIZE);
        this.scrollOffsetX = Math.max(0.0F, Math.min(1.0F, value));
    }

    private int getHoveredIndex(double mouseX, double mouseY) {
        int visibleHeight = boxBottom() - boxTop() - 2 * CONTENT_PADDING;
        int scrollPixelsY = (int) (scrollOffsetY * Math.max(0, contentHeight - visibleHeight));
        int contentLeft = boxLeft() + CONTENT_PADDING;
        int contentTop = boxTop() + CONTENT_PADDING;
        if (mouseX < contentLeft || mouseX > boxRight() - CONTENT_PADDING
                || mouseY < contentTop || mouseY > boxBottom() - CONTENT_PADDING) {
            return -1;
        }
        int index = (int) ((mouseY - contentTop + scrollPixelsY) / lineHeight());
        if (index < 0 || index >= coordinates.size()) {
            return -1;
        }
        return index;
    }

    private KnownCoordinate getClickedCoordinate(double mouseX, double mouseY) {
        int index = getHoveredIndex(mouseX, mouseY);
        return index >= 0 ? coordinates.get(index) : null;
    }

    private void renderHoverHighlight(GuiGraphics graphics, double mouseX, double mouseY) {
        int index = getHoveredIndex(mouseX, mouseY);
        if (index < 0 || KnownCoordinates.WORLD_ORIGIN_NAME.equals(coordinates.get(index).name())) {
            return;
        }
        int visibleHeight = boxBottom() - boxTop() - 2 * CONTENT_PADDING;
        int scrollPixelsY = (int) (scrollOffsetY * Math.max(0, contentHeight - visibleHeight));
        int visibleTop = boxTop() + CONTENT_PADDING;
        int y = visibleTop + index * lineHeight() - scrollPixelsY;

        int textHeight = (int) (this.font.lineHeight * COORD_SCALE);
        int gap = lineHeight() - textHeight;
        int bottomY = y + textHeight + gap / 2;

        int x1 = boxLeft() + CONTENT_PADDING;
        int x2 = boxRight() - CONTENT_PADDING;
        graphics.fill(x1, bottomY, x2, bottomY + 1, 0xFFFFFFFF);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (isOverVerticalScrollBar(mouseX, mouseY)) {
            this.draggingVertical = true;
            updateVerticalScroll(mouseY);
            return true;
        }
        if (isOverHorizontalScrollBar(mouseX, mouseY)) {
            this.draggingHorizontal = true;
            updateHorizontalScroll(mouseX);
            return true;
        }
        if (button == 0) {
            KnownCoordinate clicked = getClickedCoordinate(mouseX, mouseY);
            if (clicked != null && !KnownCoordinates.WORLD_ORIGIN_NAME.equals(clicked.name())) {
                Minecraft.getInstance().getSoundManager().play(
                        SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                Minecraft.getInstance().setScreen(new ManageCoordinateScreen(clicked));
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.draggingVertical) {
            updateVerticalScroll(mouseY);
            return true;
        }
        if (this.draggingHorizontal) {
            updateHorizontalScroll(mouseX);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (this.draggingVertical || this.draggingHorizontal) {
            this.draggingVertical = false;
            this.draggingHorizontal = false;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }
}
