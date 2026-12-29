package com.lumencraft.mixin;

import com.lumencraft.Config;
import net.minecraft.core.Direction;
import net.minecraft.world.level.CardinalLighting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CardinalLighting.class)
public class FaceShadingMixin {
    @Inject(method = "byFace", at = @At("RETURN"), cancellable = true)
    private void lumencraft$faces(Direction direction, CallbackInfoReturnable<Float> cir) {
        Config c = Config.get();
        if (c.enabled && c.faceShading != 1) {
            float v = 1 - (1 - cir.getReturnValueF()) * c.faceShading;
            cir.setReturnValue(Math.max(0, Math.min(1, v)));
        }
    }
}
