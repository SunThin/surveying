package sunthin.surveying.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import sunthin.surveying.Surveying;

public class WorkbookScreen extends Screen {
    private static final ResourceLocation TEXTURE = new ResourceLocation(Surveying.MODID, "textures/item/survey_workbook.png");

    private final int imageWidth;
    private final int imageHeight;

    public WorkbookScreen() {
        super(Component.translatable("item.surveying.survey_workbook"));
        int w = 16;
        int h = 16;
        try (NativeImage image = NativeImage.read(Minecraft.getInstance().getResourceManager().getResourceOrThrow(TEXTURE).open())) {
            w = image.getWidth();
            h = image.getHeight();
        } catch (IOException e) {
            // 读取失败则回退为默认正方形。
        }
        this.imageWidth = w;
        this.imageHeight = h;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        int marginX = this.width / 16;
        int marginY = this.height / 16;
        int availW = this.width - 2 * marginX;
        int availH = this.height - 2 * marginY;
        double scale = Math.min((double) availW / imageWidth, (double) availH / imageHeight);
        int drawW = (int) (imageWidth * scale);
        int drawH = (int) (imageHeight * scale);
        int drawX = (this.width - drawW) / 2;
        int drawY = (this.height - drawH) / 2;

        RenderSystem.enableBlend();
        graphics.blit(TEXTURE, drawX, drawY, drawW, drawH, 0.0F, 0.0F, imageWidth, imageHeight, imageWidth, imageHeight);
        RenderSystem.disableBlend();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 1) {
            Minecraft.getInstance().setScreen(null);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
