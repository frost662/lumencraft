package com.lumencraft.mixin.sodium;

import com.mojang.renderpearl.api.pipeline.BlendFactor;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import net.caffeinemc.mods.sodium.client.render.chunk.shader.SodiumTerrainPipelines;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Translucent terrain (water) keeps its alpha in the frame. Water writes 0.8 there, which the
 * reflection pass reads as a marker. Colors blend exactly as before; only the alpha channel changes.
 */
@Mixin(value = SodiumTerrainPipelines.class, remap = false)
public class PipelineAlphaMixin {
    @Redirect(method = "compileProgram", remap = false,
            at = @At(value = "FIELD", opcode = Opcodes.GETSTATIC,
                    target = "Lcom/mojang/renderpearl/api/pipeline/BlendFunction;TRANSLUCENT:Lcom/mojang/renderpearl/api/pipeline/BlendFunction;"))
    private static BlendFunction lumencraft$keepWaterAlpha() {
        return new BlendFunction(BlendFactor.SRC_ALPHA, BlendFactor.ONE_MINUS_SRC_ALPHA,
                BlendFactor.ONE, BlendFactor.ZERO);
    }
}
