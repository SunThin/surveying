package sunthin.surveying.mixin;

import net.minecraft.client.gui.components.DebugScreenOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import sunthin.surveying.TotalStationViewClient;

@Mixin(DebugScreenOverlay.class)
public abstract class DebugScreenOverlayMixin {
    // Hide the F3 debug screen (and its sub-overlays) while in the total station view.
    @Inject(method = "showDebugScreen", at = @At("HEAD"), cancellable = true)
    private void surveying$hideDebug(CallbackInfoReturnable<Boolean> cir) {
        if (TotalStationViewClient.isActive()) {
            cir.setReturnValue(false);
        }
    }
}
