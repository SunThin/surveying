package sunthin.surveying.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import sunthin.surveying.TotalStationViewClient;

@Mixin(DebugScreenOverlay.class)
public abstract class DebugScreenOverlayMixin {
    // Hide the F3 debug screen (and its sub-overlays) while in the total station view.
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void surveying$hideDebug(GuiGraphics graphics, CallbackInfo ci) {
        if (TotalStationViewClient.isActive()) {
            ci.cancel();
        }
    }
}
