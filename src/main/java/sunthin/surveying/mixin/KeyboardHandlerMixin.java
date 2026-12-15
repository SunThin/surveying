package sunthin.surveying.mixin;

import net.minecraft.client.KeyboardHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerMixin {
    // Suppress the vanilla chunk-border debug message; we show our own 3-state message instead.
    @Inject(method = "debugFeedbackTranslated", at = @At("HEAD"), cancellable = true)
    private void surveying$suppressChunkBorderMessage(String message, Object[] args, CallbackInfo ci) {
        if ("debug.chunk_boundaries.on".equals(message) || "debug.chunk_boundaries.off".equals(message)) {
            ci.cancel();
        }
    }
}
