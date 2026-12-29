package com.lumencraft.mixin;

import com.lumencraft.Config;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientWorld.class)
public class FaceShadingMixin {
    @Inject(method = "getBrightness", at = @At("RETURN"), cancellable = true)
    private void lumencraft$faces(Direction direction, boolean shaded, CallbackInfoReturnable<Float> cir) {
        Config c = Config.get();
        if (c.enabled && shaded && c.faceShading != 1) {
            float v = 1 - (1 - cir.getReturnValueF()) * c.faceShading;
            cir.setReturnValue(Math.max(0, Math.min(1, v)));
        }
    }
}
