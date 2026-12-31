package sunthin.surveying.client;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import sunthin.surveying.Feature;
import sunthin.surveying.FeatureRegistry;

public class FeaturePanelScreen extends Screen {
    private static final int ROW_HEIGHT = 24;
    private static final int LIST_WIDTH = 200;
    private static final int LIST_HEIGHT = 150;

    private final List<Button> rows = new ArrayList<>();
    private int scroll;

    public FeaturePanelScreen() {
        super(Component.translatable("screen.surveying.feature_panel"));
    }

    @Override
    protected void init() {
        rows.clear();
        int listLeft = this.width / 2 - LIST_WIDTH / 2;
        int listTop = this.height / 2 - LIST_HEIGHT / 2;

        for (int i = 0; i < FeatureRegistry.ALL.size(); i++) {
            Feature feature = FeatureRegistry.ALL.get(i);
            Button button = Button.builder(makeLabel(feature), b -> toggle(feature, b))
                    .bounds(listLeft, listTop + i * ROW_HEIGHT, LIST_WIDTH, ROW_HEIGHT - 2)
                    .build();
            button.setTooltip(featureTooltip(feature.id()));
            rows.add(button);
            this.addRenderableWidget(button);
        }

        this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> this.onClose())
                .bounds(this.width / 2 - 100, this.height - 28, 200, 20)
                .build());

        this.applyScroll();
    }

    private static Component makeLabel(Feature feature) {
        return Component.translatable("feature.surveying." + feature.id())
                .append(": ")
                .append(feature.isEnabled()
                        ? Component.translatable("gui.surveying.enabled")
                        : Component.translatable("gui.surveying.disabled"));
    }

    // 功能开关的悬停说明：第一行正常色 + 换行 + 第二行暗灰。
    public static Tooltip featureTooltip(String id) {
        return Tooltip.create(
                Component.translatable("tooltip.surveying.feature." + id)
                        .append("\n")
                        .append(Component.translatable("tooltip.surveying.feature." + id + ".extra").withStyle(ChatFormatting.DARK_GRAY))
        );
    }

    private void toggle(Feature feature, Button button) {
        feature.setEnabled(!feature.isEnabled());
        FeatureRegistry.save();
        button.setMessage(makeLabel(feature));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 12, 0xFFFFFF);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollY) {
        int maxScroll = Math.max(0, rows.size() * ROW_HEIGHT - LIST_HEIGHT);
        if (maxScroll > 0) {
            int next = (int) (scroll - scrollY * ROW_HEIGHT);
            scroll = Math.max(0, Math.min(maxScroll, next));
            applyScroll();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollY);
    }

    private void applyScroll() {
        int listLeft = this.width / 2 - LIST_WIDTH / 2;
        int listTop = this.height / 2 - LIST_HEIGHT / 2;
        for (int i = 0; i < rows.size(); i++) {
            Button button = rows.get(i);
            int y = listTop + i * ROW_HEIGHT - scroll;
            button.setX(listLeft);
            button.setY(y);
            button.visible = (y + ROW_HEIGHT - 2 > listTop) && (y < listTop + LIST_HEIGHT);
        }
    }
}
