package com.lumencraft.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.lumencraft.Config;
import net.minecraft.client.renderer.entity.EntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityRenderer.class)
public class EntityShadowMixin {
    private static final String STATE = "Lnet/minecraft/client/renderer/entity/state/EntityRenderState;";

    @ModifyExpressionValue(method = "extractShadow", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;getShadowRadius(" + STATE + ")F"))
    private float lumencraft$size(float radius) {
        Config c = Config.get();
        return c.enabled ? radius * c.entityShadowSize : radius;
    }

    @ModifyExpressionValue(method = "extractShadow", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;getShadowStrength(" + STATE + ")F"))
    private float lumencraft$darkness(float strength) {
        Config c = Config.get();
        return c.enabled ? strength * c.entityShadow : strength;
    }
}
