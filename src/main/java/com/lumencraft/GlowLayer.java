package com.lumencraft;

import com.lumencraft.mixin.RenderTypeInvoker;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;

import java.util.Optional;

/**
 * The layer halos are drawn on. It only adds light: it never writes depth, which would cut holes
 * in water and glass drawn afterwards.
 */
final class GlowLayer {
    private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withBindGroupLayout(BindGroupLayouts.FOG)
            .withLocation(LumenCraft.id("pipeline/glow"))
            .withVertexShader("core/rendertype_lightning")
            .withFragmentShader("core/rendertype_lightning")
            .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            // No depth test: a halo cut by the ground shows as a straight line. GlowRenderer
            // checks instead whether the light itself can be seen.
            .withDepthStencilState(Optional.empty())
            .build();

    static final RenderType TYPE = RenderTypeInvoker.lumencraft$create("lumencraft_glow",
            RenderSetup.builder(stage -> stage == null ? PIPELINE
                    // "Improved transparency" sorts per pixel, so the game's own additive layer is safe there.
                    : RenderPipelines.additiveVisualEffect(new RenderPipelines.AdditiveVisualEffectParameters(
                            PrimitiveTopology.QUADS, stage))).createRenderSetup());

    private GlowLayer() {
    }
}
