package com.lumencraft.mixin;

import com.lumencraft.ColorPass;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Runs after the world and hand are drawn and before the HUD, so menus and hotbar are untouched. */
@Mixin(GameRenderer.class)
public class ColorPassMixin {
    @Inject(method = "renderWorld", at = @At("TAIL"))
    private void lumencraft$color(float tickDelta, long limitTime, MatrixStack matrices, CallbackInfo ci) {
        ColorPass.render(tickDelta);
    }
}
