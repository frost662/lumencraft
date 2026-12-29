package com.lumencraft.mixin;

import com.lumencraft.Config;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(EntityRenderDispatcher.class)
public class EntityShadowMixin {
    // Float arguments of renderShadow are: opacity (0), tickDelta (1), radius (2).
    @ModifyVariable(method = "renderShadow", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private static float lumencraft$darkness(float opacity) {
        Config c = Config.get();
        return c.enabled ? opacity * c.entityShadow : opacity;
    }

    @ModifyVariable(method = "renderShadow", at = @At("HEAD"), argsOnly = true, ordinal = 2)
    private static float lumencraft$size(float radius) {
        Config c = Config.get();
        return c.enabled ? radius * c.entityShadowSize : radius;
    }
}
