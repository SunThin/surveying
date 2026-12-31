package sunthin.surveying.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import sunthin.surveying.SurveyingNetwork;
import sunthin.surveying.WorldOriginHandler;

public class WorldFeaturePanelScreen extends Screen {
    private boolean worldOriginEnabled;
    private BlockPos originPos;
    private boolean realCoordsEnabled;
    private boolean safeWorkEnabled;
    private Button worldOriginButton;
    private Button realCoordsButton;
    private Button safeWorkButton;

    public WorldFeaturePanelScreen() {
        super(Component.translatable("screen.surveying.settings"));
        this.worldOriginEnabled = SurveyingClientConfig.isWorldOriginEnabled();
        this.originPos = SurveyingClientConfig.getWorldOriginPos();
        this.realCoordsEnabled = SurveyingClientConfig.isRealCoordsEnabled();
        this.safeWorkEnabled = SurveyingClientConfig.isSafeWorkEnabled();
    }

    @Override
    protected void init() {
        boolean host = SurveyingClientConfig.isHost();

        this.worldOriginButton = Button.builder(makeWorldOriginLabel(), b -> onToggleWorldOrigin())
                .bounds(this.width / 2 - 100, this.height / 2 - 70, 98, 20)
                .build();
        this.worldOriginButton.active = host && !worldOriginEnabled;
        this.worldOriginButton.setTooltip(FeaturePanelScreen.featureTooltip("world_origin_in_world"));
        this.addRenderableWidget(this.worldOriginButton);

        this.realCoordsButton = Button.builder(makeRealCoordsLabel(), b -> onToggleRealCoords())
                .bounds(this.width / 2 - 100, this.height / 2 - 40, 98, 20)
                .build();
        this.realCoordsButton.active = host;
        this.realCoordsButton.setTooltip(FeaturePanelScreen.featureTooltip("real_coords"));
        this.addRenderableWidget(this.realCoordsButton);

        this.safeWorkButton = Button.builder(makeSafeWorkLabel(), b -> onToggleSafeWork())
                .bounds(this.width / 2 + 2, this.height / 2 - 40, 98, 20)
                .build();
        this.safeWorkButton.active = host;
        this.safeWorkButton.setTooltip(FeaturePanelScreen.featureTooltip("safe_work"));
        this.addRenderableWidget(this.safeWorkButton);

        this.addRenderableWidget(Button.builder(
                Component.translatable("screen.surveying.known_points"),
                b -> Minecraft.getInstance().setScreen(new KnownPointsScreen()))
                .bounds(this.width / 2 - 100, this.height / 2 - 10, 200, 20)
                .build());

        this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> this.onClose())
                .bounds(this.width / 2 - 100, this.height / 2 + 20, 200, 20)
                .build());
    }

    private Component makeWorldOriginLabel() {
        Component state = worldOriginEnabled
                ? Component.translatable("gui.surveying.enabled")
                : Component.translatable("gui.surveying.disabled");
        return Component.translatable("feature.surveying.world_origin").append(": ").append(state);
    }

    private Component makeRealCoordsLabel() {
        Component state = realCoordsEnabled
                ? Component.translatable("gui.surveying.enabled")
                : Component.translatable("gui.surveying.disabled");
        return Component.translatable("feature.surveying.real_coords").append(": ").append(state);
    }

    private Component makeSafeWorkLabel() {
        Component state = safeWorkEnabled
                ? Component.translatable("gui.surveying.enabled")
                : Component.translatable("gui.surveying.disabled");
        return Component.translatable("feature.surveying.safe_work").append(": ").append(state);
    }

    private void onToggleWorldOrigin() {
        if (worldOriginEnabled) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.getConnection() == null) {
            return;
        }
        BlockPos pos = WorldOriginHandler.findHighestNonAir(mc.level, 0, 0);
        SurveyingNetwork.sendToServer(new SurveyingNetwork.UpdateFeatureMsg(
                SurveyingNetwork.UpdateFeatureMsg.WORLD_ORIGIN, true));

        this.worldOriginEnabled = true;
        this.originPos = pos;
        this.worldOriginButton.active = false;
        this.worldOriginButton.setMessage(makeWorldOriginLabel());
    }

    private void onToggleRealCoords() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() == null) {
            return;
        }
        boolean newValue = !this.realCoordsEnabled;
        this.realCoordsEnabled = newValue;
        this.realCoordsButton.setMessage(makeRealCoordsLabel());
        SurveyingNetwork.sendToServer(new SurveyingNetwork.UpdateFeatureMsg(
                SurveyingNetwork.UpdateFeatureMsg.REAL_COORDS, newValue));
    }

    private void onToggleSafeWork() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() == null) {
            return;
        }
        boolean newValue = !this.safeWorkEnabled;
        this.safeWorkEnabled = newValue;
        this.safeWorkButton.setMessage(makeSafeWorkLabel());
        SurveyingNetwork.sendToServer(new SurveyingNetwork.UpdateFeatureMsg(
                SurveyingNetwork.UpdateFeatureMsg.SAFE_WORK, newValue));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 12, 0xFFFFFF);

        if (worldOriginEnabled && originPos != null) {
            Component coords = Component.translatable("gui.surveying.world_origin_coords",
                    originPos.getX(), originPos.getY(), originPos.getZ());

            int textX = this.width / 2 + 6;
            int textY = this.height / 2 - 65;
            int textW = this.font.width(coords);
            int textH = this.font.lineHeight;
            int pad = 3;

            int bx = textX - pad;
            int by = textY - pad;
            int bw = textW + pad * 2;
            int bh = textH + pad * 2;

            graphics.fill(bx - 1, by - 1, bx + bw + 1, by + bh + 1, 0xFFFFFFFF);
            graphics.fill(bx, by, bx + bw, by + bh, 0xFF000000);
            graphics.drawString(this.font, coords, textX, textY, 0xFFFFFF);
        }
    }
}
