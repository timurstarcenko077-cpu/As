package dev.wrench.mixin;

import dev.wrench.module.visual.NoWeather;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientWorld.class)
public abstract class ClientWorldMixin {
    @Inject(method = "getRainGradient", at = @At("HEAD"), cancellable = true, require = 0)
    private void wrench$clearRain(float tickDelta, CallbackInfoReturnable<Float> cir) {
        if (NoWeather.active()) cir.setReturnValue(0.0f);
    }
}
