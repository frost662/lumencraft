package com.lumencraft.mixin;

import com.lumencraft.Config;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SoundEngine.class)
public class SoundMixin {
    @Inject(method = "calculateVolume(Lnet/minecraft/client/resources/sounds/SoundInstance;)F",
            at = @At("RETURN"), cancellable = true)
    private void lumencraft$volume(SoundInstance sound, CallbackInfoReturnable<Float> cir) {
        Config c = Config.get();
        if (!c.enabled) {
            return;
        }
        String id = sound.getIdentifier().getPath();
        float factor = 1;
        if (id.startsWith("weather.rain")) {
            factor = c.rainVolume;
        } else if (id.startsWith("entity.lightning_bolt")) {
            factor = c.thunderVolume;
        } else if (id.endsWith(".step")) {
            factor = c.footstepVolume;
        } else if (id.endsWith(".explode")) {
            factor = c.explosionVolume;
        } else if (id.startsWith("ambient.cave")) {
            factor = c.caveVolume;
        } else if (id.startsWith("block.water") || id.startsWith("block.lava")) {
            factor = c.liquidVolume;
        } else if (id.startsWith("block.portal")) {
            factor = c.portalVolume;
        }
        if (factor != 1) {
            // Minecraft caps a sound at full volume, so boosting only helps quieter sounds.
            cir.setReturnValue(Math.max(0, Math.min(1, cir.getReturnValueF() * factor)));
        }
    }
}
