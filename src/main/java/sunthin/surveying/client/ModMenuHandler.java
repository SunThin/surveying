package sunthin.surveying.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(value = Dist.CLIENT)
public final class ModMenuHandler {
    private static final int GAP = 4;
    private static final int FULL_BUTTON_WIDTH = 200;

    private ModMenuHandler() {
    }

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        Screen screen = event.getScreen();
        if (!(screen instanceof PauseScreen) && !(screen instanceof TitleScreen)) {
            return;
        }

        Button modsButton = findModsButton(screen);
        if (modsButton == null) {
            return;
        }

        int x = modsButton.getX();
        int y = modsButton.getY();
        // Forge 1.20.1 标题界面的 Mods 按钮是 98px 半宽（与 Multiplayer 并排），
        // 但「测量学设置」应和主菜单大按钮一样是 200px 全宽，不能复制 Mods 的宽度。
        int width = FULL_BUTTON_WIDTH;
        int height = modsButton.getHeight();
        int shift = height + GAP;

        // Push the mods button and everything below it down to make room.
        for (var widget : screen.children()) {
            if (widget instanceof AbstractWidget) {
                AbstractWidget aw = (AbstractWidget) widget;
                if (aw.getY() >= y) {
                    aw.setY(aw.getY() + shift);
                }
            }
        }

        event.addListener(Button.builder(
                Component.translatable("screen.surveying.settings"),
                b -> openPanel(screen)
        ).bounds(x, y, width, height).build());
    }

    private static void openPanel(Screen source) {
        Minecraft mc = Minecraft.getInstance();
        if (source instanceof PauseScreen) {
            mc.setScreen(new WorldFeaturePanelScreen());
        } else {
            mc.setScreen(new FeaturePanelScreen());
        }
    }

    private static Button findModsButton(Screen screen) {
        for (var widget : screen.children()) {
            if (widget instanceof Button) {
                Button button = (Button) widget;
                if (isModsButton(button)) {
                    return button;
                }
            }
        }
        return null;
    }

    private static boolean isModsButton(Button button) {
        return button.getMessage().getContents() instanceof TranslatableContents
                && "fml.menu.mods".equals(((TranslatableContents) button.getMessage().getContents()).getKey());
    }
}
