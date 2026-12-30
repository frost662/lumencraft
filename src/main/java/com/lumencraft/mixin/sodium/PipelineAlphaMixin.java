package com.lumencraft.mixin.sodium;

import com.mojang.renderpearl.api.pipeline.BlendFactor;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import net.caffeinemc.mods.sodium.client.render.chunk.shader.SodiumTerrainPipelines;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.Optional;

/**
 * Translucent terrain (water) keeps its alpha in the frame. Water writes 0.8 there, which the
 * reflection pass reads as a marker. Colors blend exactly as before; only the alpha channel changes.
 * If this does not match on some Sodium version, water simply has no reflections; nothing breaks.
 */
@Mixin(value = SodiumTerrainPipelines.class, remap = false)
public class PipelineAlphaMixin {
    private static final BlendFunction KEEP_ALPHA = new BlendFunction(BlendFactor.SRC_ALPHA,
            BlendFactor.ONE_MINUS_SRC_ALPHA, BlendFactor.ONE, BlendFactor.ZERO);
    private static boolean announced;

    @ModifyArg(method = "compileProgram", require = 0, remap = false,
            at = @At(value = "INVOKE", remap = false,
                    target = "Lcom/mojang/renderpearl/api/pipeline/ColorTargetState;<init>(Ljava/util/Optional;I)V"),
            index = 0)
    private static Optional<BlendFunction> lumencraft$keepWaterAlpha(Optional<BlendFunction> blend) {
        if (blend.isPresent() && blend.get() == BlendFunction.TRANSLUCENT) {
            if (!announced) {
                announced = true;
                System.out.println("[LumenCraft] Water alpha marker installed for reflections.");
            }
            return Optional.of(KEEP_ALPHA);
        }
        return blend;
    }
}
