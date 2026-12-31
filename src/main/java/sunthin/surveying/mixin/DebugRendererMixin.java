package sunthin.surveying.mixin;

import net.minecraft.client.renderer.debug.DebugRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import sunthin.surveying.client.CoordinateRangeRenderer;

@Mixin(DebugRenderer.class)
public abstract class DebugRendererMixin {
    // Replace the F3+G chunk-border toggle with a 3-state cycle (chunk border / coordinate range / off).
    @Inject(method = "switchRenderChunkborder", at = @At("HEAD"), cancellable = true)
    private void surveying$cycleBorder(CallbackInfoReturnable<Boolean> cir) {
        DebugRenderer self = (DebugRenderer) (Object) this;
        CoordinateRangeRenderer.cycleBorderState(self);
        cir.setReturnValue(((DebugRendererAccessor) self).getRenderChunkborder());
    }
}
