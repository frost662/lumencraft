package com.lumencraft.mixin;

import com.lumencraft.Config;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adjusts the values the game uses to draw its light table. */
@Mixin(LightmapRenderStateExtractor.class)
public class LightmapMixin {
    @Inject(method = "extract", at = @At("TAIL"))
    private void lumencraft$light(LightmapRenderState state, float partialTick, CallbackInfo ci) {
        Config c = Config.get();
        if (!c.enabled || !state.needsUpdate) {
            return;
        }
        // Warm, stronger torches.
        state.blockLightTint = lumencraft$mix(state.blockLightTint, 1.0f, 0.6f, 0.25f, c.torchWarmth);
        state.blockFactor *= 1 + 0.3f * c.torchStrength;

        // Darker or brighter base light in caves, plus overall brightness.
        Vector3f ambient = new Vector3f(state.ambientColor).mul(1 - c.caveDarkness);
        ambient.add(0.12f * c.brightness, 0.12f * c.brightness, 0.12f * c.brightness);
        state.ambientColor = ambient;
        state.brightness = Math.min(1f, state.brightness + 0.4f * c.brightness);

        // Blue moonlight while the sky is dim.
        float night = Math.max(0f, Math.min(1f, (0.6f - state.skyFactor) * 2.5f));
        state.skyLightColor = lumencraft$mix(state.skyLightColor, 0.55f, 0.68f, 1.0f, c.moonlight * night);
    }

    private static Vector3f lumencraft$mix(Vector3fc from, float r, float g, float b, float amount) {
        return new Vector3f(from).lerp(new Vector3f(r, g, b), amount);
    }
}
