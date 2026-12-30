package com.lumencraft;

import com.lumencraft.mixin.PostChainAccessor;
import com.lumencraft.mixin.ShaderManagerAccessor;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostChainConfig;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.client.renderer.UniformValue;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Screen-space reflections on water. Water pixels carry a marker in the alpha channel (see
 * PipelineAlphaMixin and Sway). For those pixels the pass walks the reflected view ray through the
 * depth buffer and takes the color it hits, mixed in by the Fresnel angle. Off by default.
 */
public final class Reflections {
    private static final Identifier SCREEN_VERTEX = Identifier.withDefaultNamespace("core/screentriangle");

    private static PostChain chain;
    private static List<Float> applied;
    private static boolean failed;

    private Reflections() {
    }

    public static void reset() {
        if (chain != null) {
            chain.close();
            chain = null;
        }
        failed = false;
    }

    public static void render(RenderTarget main, GraphicsResourceAllocator allocator, CameraRenderState camera) {
        Config c = Config.get();
        if (failed || !c.enabled || !c.reflections) {
            return;
        }
        List<Float> wanted = settings(camera);
        try {
            if (chain == null || !wanted.equals(applied)) {
                if (chain != null) {
                    chain.close();
                }
                chain = load(wanted);
                applied = wanted;
            }
            chain.process(main, allocator);
        } catch (Exception e) {
            System.err.println("[LumenCraft] Water reflections turned off, this PC could not run them: " + e);
            failed = true;
        }
    }

    /** The projection terms that turn a depth value back into a view-space position. */
    private static List<Float> settings(CameraRenderState camera) {
        Matrix4f p = camera.projectionMatrix;
        return List.of(p.get(0, 0), p.get(1, 1), p.get(2, 2), p.get(2, 3), 0f, 0f, 0f, 0f);
    }

    private static Map<String, List<UniformValue>> uniforms(List<Float> values) {
        List<UniformValue> list = new ArrayList<>();
        for (float value : values) {
            list.add(new UniformValue.FloatUniform(value));
        }
        return Map.of("ReflSettings", list);
    }

    private static PostChain load(List<Float> values) throws Exception {
        ShaderManagerAccessor access = (ShaderManagerAccessor) Minecraft.getInstance().getShaderManager();
        Identifier swap = LumenCraft.id("reflect");
        PostChainConfig.Pass trace = new PostChainConfig.Pass(SCREEN_VERTEX, LumenCraft.id("post/ssr"),
                List.of(new PostChainConfig.TargetInput("In", PostChain.MAIN_TARGET_ID, false, true),
                        new PostChainConfig.TargetInput("Depth", PostChain.MAIN_TARGET_ID, true, false)),
                swap, uniforms(values));
        PostChainConfig.Pass copy = new PostChainConfig.Pass(SCREEN_VERTEX, LumenCraft.id("post/copy"),
                List.of(new PostChainConfig.TargetInput("In", swap, false, false)),
                PostChain.MAIN_TARGET_ID, Map.of());
        PostChainConfig config = new PostChainConfig(
                Map.of(swap, new PostChainConfig.InternalTarget(Optional.empty(), Optional.empty(), false, 0)),
                List.of(trace, copy));
        return PostChain.load(config, Minecraft.getInstance().getTextureManager(),
                Set.of(PostChain.MAIN_TARGET_ID), LumenCraft.id("reflections"),
                access.lumencraft$projection(), access.lumencraft$projectionBuffer());
    }
}
