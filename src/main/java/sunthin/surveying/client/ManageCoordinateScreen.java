package sunthin.surveying.client;

import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import sunthin.surveying.KnownCoordinate;
import sunthin.surveying.SurveyingNetwork;

public class ManageCoordinateScreen extends Screen {
    private final String originalName;
    private final BlockPos blockPos;
    private final UUID owner;
    private EditBox nameField;
    private EditBox xField;
    private EditBox yField;
    private EditBox zField;

    public ManageCoordinateScreen(KnownCoordinate coordinate) {
        super(Component.translatable("screen.surveying.manage_coords"));
        this.originalName = coordinate.name();
        this.blockPos = coordinate.pos();
        this.owner = coordinate.owner();
    }

    @Override
    protected void init() {
        int fieldX = this.width / 2 - 100;
        int fieldWidth = 200;
        int fieldHeight = 16;
        int startY = this.height / 2 - 70;

        Minecraft mc = Minecraft.getInstance();
        boolean host = SurveyingClientConfig.isHost();
        boolean isOwner = this.owner != null && mc.player != null && this.owner.equals(mc.player.getUUID());
        boolean canEdit = host || isOwner;

        this.nameField = new EditBox(this.font, fieldX, startY + 20, fieldWidth, fieldHeight, Component.empty());
        this.nameField.setValue(this.originalName);
        this.nameField.setEditable(canEdit);

        this.xField = new EditBox(this.font, fieldX, startY + 44, fieldWidth, fieldHeight, Component.empty());
        this.xField.setValue(Integer.toString(this.blockPos.getX()));
        this.xField.setEditable(false);

        this.yField = new EditBox(this.font, fieldX, startY + 68, fieldWidth, fieldHeight, Component.empty());
        this.yField.setValue(Integer.toString(this.blockPos.getY()));
        this.yField.setEditable(false);

        this.zField = new EditBox(this.font, fieldX, startY + 92, fieldWidth, fieldHeight, Component.empty());
        this.zField.setValue(Integer.toString(this.blockPos.getZ()));
        this.zField.setEditable(false);

        this.addRenderableWidget(this.nameField);
        this.addRenderableWidget(this.xField);
        this.addRenderableWidget(this.yField);
        this.addRenderableWidget(this.zField);

        Button deleteButton = Button.builder(Component.translatable("gui.surveying.delete_coords"), b -> this.onDelete())
                .bounds(this.width / 2 - 100, startY + 116, 200, 20)
                .build();
        this.addRenderableWidget(deleteButton);

        Button confirmButton = Button.builder(Component.translatable("gui.surveying.confirm"), b -> this.onConfirm())
                .bounds(this.width / 2 - 100, startY + 140, 200, 20)
                .build();
        confirmButton.active = canEdit;
        this.addRenderableWidget(confirmButton);
    }

    private void onConfirm() {
        String newName = this.nameField.getValue().strip();
        if (!newName.isEmpty() && !newName.equals(this.originalName)) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.getConnection() != null) {
                SurveyingNetwork.sendToServer(new SurveyingNetwork.ModifyCoordinateMsg(
                        SurveyingNetwork.ModifyCoordinateMsg.RENAME, this.originalName, newName, this.blockPos));
            }
        }
        Minecraft.getInstance().setScreen(new KnownPointsScreen());
    }

    private void onDelete() {
        if (!SurveyingClientConfig.isHost()) {
            Minecraft.getInstance().setScreen(new ConfirmScreen(
                    c -> Minecraft.getInstance().setScreen(new ManageCoordinateScreen(new KnownCoordinate(this.originalName, this.blockPos, this.owner))),
                    Component.translatable("gui.surveying.delete_coords"),
                    Component.translatable("message.surveying.delete_host_only"),
                    CommonComponents.GUI_OK,
                    CommonComponents.GUI_CANCEL
            ));
            return;
        }
        Minecraft.getInstance().setScreen(new ConfirmScreen(
                confirmed -> {
                    if (confirmed) {
                        deleteCoordinate();
                        Minecraft.getInstance().setScreen(new KnownPointsScreen());
                    } else {
                        Minecraft.getInstance().setScreen(new ManageCoordinateScreen(new KnownCoordinate(this.originalName, this.blockPos, this.owner)));
                    }
                },
                Component.translatable("gui.surveying.delete_coords"),
                Component.translatable("message.surveying.delete_confirm"),
                Component.translatable("gui.surveying.delete"),
                CommonComponents.GUI_CANCEL
        ));
    }

    private void deleteCoordinate() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() != null) {
            SurveyingNetwork.sendToServer(new SurveyingNetwork.ModifyCoordinateMsg(
                    SurveyingNetwork.ModifyCoordinateMsg.REMOVE, this.originalName, this.originalName, this.blockPos));
        }
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(new KnownPointsScreen());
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
