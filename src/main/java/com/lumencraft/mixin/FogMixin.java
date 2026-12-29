package com.lumencraft.mixin;

import com.lumencraft.Config;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.render.BackgroundRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.CameraSubmersionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BackgroundRenderer.class)
public class FogMixin {
    @Inject(method = "applyFog", at = @At("TAIL"))
    private static void lumencraft$fog(Camera camera, BackgroundRenderer.FogType type, float viewDistance,
                                       boolean thickFog, CallbackInfo ci) {
        Config c = Config.get();
        // Leave water, lava and powder snow alone.
        if (c.enabled && (c.fogDistance != 1 || c.mist > 0) && type == BackgroundRenderer.FogType.FOG_TERRAIN
                && camera.getSubmersionType() == CameraSubmersionType.NONE) {
            RenderSystem.setShaderFogStart(RenderSystem.getShaderFogStart() * c.fogDistance * (1 - 0.95f * c.mist));
            RenderSystem.setShaderFogEnd(RenderSystem.getShaderFogEnd() * c.fogDistance);
        }
    }
}
