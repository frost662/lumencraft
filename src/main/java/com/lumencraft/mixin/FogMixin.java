package com.lumencraft.mixin;

import com.lumencraft.Config;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FogRenderer.class)
public class FogMixin {
    @Inject(method = "setupFog", at = @At("RETURN"))
    private void lumencraft$fog(CallbackInfoReturnable<FogData> cir,
                                @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) Camera camera) {
        Config c = Config.get();
        FogType type = camera.getFogType();
        // Leave water, lava and powder snow alone.
        if (!c.enabled || type == FogType.WATER || type == FogType.LAVA || type == FogType.POWDER_SNOW) {
            return;
        }
        FogData fog = cir.getReturnValue();
        fog.renderDistanceStart *= c.fogDistance * (1 - 0.95f * c.mist);
        fog.renderDistanceEnd *= c.fogDistance;
    }
}
