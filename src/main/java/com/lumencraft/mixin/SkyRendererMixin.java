package com.lumencraft.mixin;

import com.lumencraft.Config;
import net.minecraft.client.renderer.SkyRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** A smaller sun disc: the vanilla sun is 30 blocks across, which blinds when you look up. 14 blocks is a small disc. */
@Mixin(value = SkyRenderer.class, remap = false)
public class SkyRendererMixin {
    @ModifyConstant(method = "renderSun", constant = @Constant(floatValue = 30.0F), require = 0, remap = false)
    private float lumencraft$smallerSun(float size) {
        return Config.get().enabled ? 14.0F : size;
    }
}
