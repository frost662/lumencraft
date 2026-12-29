package com.lumencraft.mixin;

import com.lumencraft.ColorPass;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Runs after the world is drawn and before menus and the HUD. */
@Mixin(GameRenderer.class)
public class GameRendererMixin {
    @Shadow
    @Final
    private RenderTarget mainRenderTarget;

    @Shadow
    @Final
    private CrossFrameResourcePool resourcePool;

    @Inject(method = "applyPostEffects", at = @At("TAIL"))
    private void lumencraft$color(CallbackInfo ci) {
        ColorPass.render(mainRenderTarget, resourcePool);
    }
}
