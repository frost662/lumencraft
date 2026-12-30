package com.lumencraft.mixin.sodium;

import net.caffeinemc.mods.sodium.client.render.chunk.region.RenderRegion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Sodium counts time from when each region was made. Starting the count on a whole wind cycle
 * keeps neighbouring regions in step.
 */
@Mixin(value = RenderRegion.class, remap = false)
public class RegionTimeMixin {
    @Redirect(method = "<init>", at = @At(value = "INVOKE", target = "Ljava/lang/System;currentTimeMillis()J"))
    private long lumencraft$aligned() {
        long now = System.currentTimeMillis();
        return now - now % 12000;
    }
}
