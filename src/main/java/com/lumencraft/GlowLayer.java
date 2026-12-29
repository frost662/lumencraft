package com.lumencraft;

import com.lumencraft.mixin.RenderTypeInvoker;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;

/**
 * The layer halos are drawn on. It adds light and is hidden by blocks in front of it, but it never
 * writes depth: writing depth would cut holes in water and glass drawn afterwards.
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
            .withDepthStencilState(new DepthStencilState(DepthStencilState.DEFAULT.depthTest(), false))
            .build();

    static final RenderType TYPE = RenderTypeInvoker.lumencraft$create("lumencraft_glow",
            RenderSetup.builder(stage -> stage == null ? PIPELINE
                    // "Improved transparency" sorts per pixel, so the game's own additive layer is safe there.
                    : RenderPipelines.additiveVisualEffect(new RenderPipelines.AdditiveVisualEffectParameters(
                            PrimitiveTopology.QUADS, stage))).createRenderSetup());

    private GlowLayer() {
    }
}
