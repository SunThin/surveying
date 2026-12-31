package sunthin.surveying.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import sunthin.surveying.SurveyingNetwork;

public class ProbeScreen extends Screen {
    private final BlockPos blockPos;
    private EditBox nameField;
    private EditBox xField;
    private EditBox yField;
    private EditBox zField;

    public ProbeScreen(BlockPos blockPos) {
        super(Component.translatable("screen.surveying.probe"));
        this.blockPos = blockPos;
    }

    @Override
    protected void init() {
        int fieldX = this.width / 2 - 100;
        int fieldWidth = 200;
        int fieldHeight = 16;
        int startY = this.height / 2 - 70;

        this.nameField = new EditBox(this.font, fieldX, startY + 20, fieldWidth, fieldHeight, Component.empty());
        this.xField = new EditBox(this.font, fieldX, startY + 44, fieldWidth, fieldHeight, Component.empty());
        this.yField = new EditBox(this.font, fieldX, startY + 68, fieldWidth, fieldHeight, Component.empty());
        this.zField = new EditBox(this.font, fieldX, startY + 92, fieldWidth, fieldHeight, Component.empty());

        this.addRenderableWidget(this.nameField);
        this.addRenderableWidget(this.xField);
        this.addRenderableWidget(this.yField);
        this.addRenderableWidget(this.zField);

        this.addRenderableWidget(Button.builder(Component.translatable("gui.surveying.confirm"), b -> this.onConfirm())
                .bounds(this.width / 2 - 100, startY + 116, 200, 20)
                .build());
    }

    private void onConfirm() {
        String name = this.nameField.getValue();
        int x;
        int y;
        int z;
        try {
            x = Integer.parseInt(this.xField.getValue());
            y = Integer.parseInt(this.yField.getValue());
            z = Integer.parseInt(this.zField.getValue());
        } catch (NumberFormatException e) {
            sendFailMessage();
            this.onClose();
            return;
        }

        if (x != blockPos.getX() || y != blockPos.getY() || z != blockPos.getZ()) {
            sendFailMessage();
            this.onClose();
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() != null) {
            SurveyingNetwork.sendToServer(new SurveyingNetwork.ModifyCoordinateMsg(
                    SurveyingNetwork.ModifyCoordinateMsg.ADD, name, "", blockPos));
        }
        if (mc.player != null && !mc.player.isCreative()) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ITEM_BREAK, 1.0F, 1.0F));
        }
        sendSuccessMessage(name);
        this.onClose();
    }

    private void sendSuccessMessage(String name) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.displayClientMessage(Component.translatable(
                    "message.surveying.anchor_success",
                    name, blockPos.getX(), blockPos.getY(), blockPos.getZ()), false);
        }
    }

    private void sendFailMessage() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.displayClientMessage(Component.translatable("message.surveying.anchor_fail"), false);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);

        int startY = this.height / 2 - 70;
        graphics.drawCenteredString(this.font, this.title, this.width / 2, startY, 0xFFFFFF);

        int labelX = this.width / 2 - 140;
        graphics.drawString(this.font, Component.translatable("gui.surveying.coord_name"), labelX, startY + 20 + 4, 0xFFFFFF);
        graphics.drawString(this.font, "X:", labelX, startY + 44 + 4, 0xFFFFFF);
        graphics.drawString(this.font, "Y:", labelX, startY + 68 + 4, 0xFFFFFF);
        graphics.drawString(this.font, "Z:", labelX, startY + 92 + 4, 0xFFFFFF);
    }
}
