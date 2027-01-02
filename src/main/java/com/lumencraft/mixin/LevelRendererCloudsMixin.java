package com.lumencraft.mixin;

import com.lumencraft.VolumetricClouds;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** While volumetric clouds draw, the flat vanilla clouds are switched off so they do not overlap. */
@Mixin(value = LevelRenderer.class, remap = false)
public class LevelRendererCloudsMixin {
    @Inject(method = "shouldRenderClouds", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void lumencraft$replaceVanillaClouds(CallbackInfoReturnable<Boolean> cir) {
        if (VolumetricClouds.replacesVanilla()) {
            cir.setReturnValue(false);
        }
    }
}
