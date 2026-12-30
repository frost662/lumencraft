package com.lumencraft.mixin.sodium;

import com.lumencraft.Sway;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.DefaultFluidRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Marks the vertices Sodium builds for water, so they get the shimmer. */
@Mixin(value = DefaultFluidRenderer.class, remap = false)
public class FluidMixin {
    @Inject(method = "render", at = @At("HEAD"))
    private void lumencraft$begin(CallbackInfo ci) {
        Sway.FLUID.set(true);
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void lumencraft$end(CallbackInfo ci) {
        Sway.FLUID.set(false);
    }
}
