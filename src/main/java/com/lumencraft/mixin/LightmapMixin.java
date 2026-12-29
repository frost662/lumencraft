package com.lumencraft.mixin;

import com.lumencraft.Config;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.texture.NativeImage;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Recolors the 16x16 light table (x = block light, y = sky light) before it is uploaded. */
@Mixin(LightmapTextureManager.class)
public class LightmapMixin {
    @Shadow
    @Final
    private NativeImage image;

    @Inject(method = "update",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/texture/NativeImageBackedTexture;upload()V"))
    private void lumencraft$recolor(float delta, CallbackInfo ci) {
        Config c = Config.get();
        MinecraftClient client = MinecraftClient.getInstance();
        if (!c.enabled || client.world == null) {
            return;
        }
        // 0 during the day, 1 at night, with a smooth dusk and dawn.
        long time = client.world.getTimeOfDay() % 24000L;
        float night = 0;
        if (time >= 12000 && time < 14000) {
            night = (time - 12000) / 2000f;
        } else if (time >= 14000 && time < 22000) {
            night = 1;
        } else if (time >= 22000) {
            night = (24000 - time) / 2000f;
        }

        for (int sky = 0; sky < 16; sky++) {
            for (int block = 0; block < 16; block++) {
                int color = image.getColor(block, sky); // ABGR
                float r = (color & 0xFF) / 255f;
                float g = (color >> 8 & 0xFF) / 255f;
                float b = (color >> 16 & 0xFF) / 255f;

                float torch = block / 15f;
                float outside = sky / 15f;
                // How much the torch dominates over daylight here.
                float torchOnly = torch * (1 - outside * (1 - night));

                r *= 1 + 0.15f * c.torchWarmth * torchOnly;
                g *= 1 - 0.12f * c.torchWarmth * torchOnly;
                b *= 1 - 0.35f * c.torchWarmth * torchOnly;

                float boost = 1 + 0.3f * c.torchStrength * torch * torch;
                r *= boost;
                g *= boost;
                b *= boost;

                float dark = 1 - Math.max(torch, outside);
                float shade = 1 - 0.8f * c.caveDarkness * dark * dark;
                r *= shade;
                g *= shade;
                b *= shade;

                float moon = c.moonlight * night * outside * (1 - torch);
                r *= 1 - 0.2f * moon;
                g *= 1 - 0.05f * moon;
                b *= 1 + 0.25f * moon;

                r = lumencraft$finish(r, c);
                g = lumencraft$finish(g, c);
                b = lumencraft$finish(b, c);

                image.setColor(block, sky, 0xFF000000
                        | (int) (b * 255) << 16 | (int) (g * 255) << 8 | (int) (r * 255));
            }
        }
    }

    private static float lumencraft$finish(float v, Config c) {
        v = (v - 0.5f) * c.contrast + 0.5f;
        v = Math.max(0, Math.min(1, v));
        return v + (1 - v) * 0.4f * c.brightness;
    }
}
