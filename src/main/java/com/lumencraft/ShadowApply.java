package com.lumencraft;

import com.lumencraft.mixin.PostChainAccessor;
import com.lumencraft.mixin.PostPassAccessor;
import com.lumencraft.mixin.ShaderManagerAccessor;
import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.resource.ResourceHandle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostChainConfig;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.client.renderer.UniformValue;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Darkens every on-screen surface that the sun or moon depth map shows as hidden from the light. */
public final class ShadowApply {
    private static final Identifier SCREEN_VERTEX = Identifier.withDefaultNamespace("core/screentriangle");
    private static final Identifier SHADOW_ID = LumenCraft.id("sun_shadow_target");

    private static PostChain chain;
    private static List<Float> applied;
    private static boolean failed;

    private ShadowApply() {
    }

    public static void reset() {
        if (chain != null) {
            chain.close();
            chain = null;
        }
        applied = null;
        failed = false;
    }

    /** Runs after the world is drawn, and only when ShadowMap has drawn the light's depth map this frame. */
    public static void render(RenderTarget main, GraphicsResourceAllocator allocator, CameraRenderState camera) {
        if (failed || !ShadowMap.ready() || ShadowMap.strength() <= 0f) {
            return;
        }
        List<Float> wanted = settings(camera);
        try {
            if (chain == null) {
                chain = load(wanted);
            } else if (!wanted.equals(applied)) {
                update(wanted);
            }
            applied = wanted;
            FrameGraphBuilder graph = new FrameGraphBuilder();
            ResourceHandle<RenderTarget> mainHandle = graph.importExternal("lumencraft_main", main);
            ResourceHandle<RenderTarget> shadowHandle = graph.importExternal("lumencraft_sun_shadow",
                    (RenderTarget) ShadowMap.target());
            // The stock bundle only takes targets it already holds, so this one keeps both ids.
            TargetMap bundle = new TargetMap();
            bundle.replace(PostChain.MAIN_TARGET_ID, mainHandle);
            bundle.replace(SHADOW_ID, shadowHandle);
            chain.addToFrame(graph, main.width, main.height, bundle);
            graph.execute(allocator);
        } catch (Throwable e) {
            ShadowMap.report("Shadow apply", e);
            failed = true;
        }
    }

    /** Holds the main frame and the shadow map under their ids, as addToFrame looks them up. */
    private static final class TargetMap implements PostChain.TargetBundle {
        private final Map<Identifier, ResourceHandle<RenderTarget>> targets = new HashMap<>();

        @Override
        public void replace(Identifier id, ResourceHandle<RenderTarget> handle) {
            targets.put(id, handle);
        }

        @Override
        public ResourceHandle<RenderTarget> get(Identifier id) {
            return targets.get(id);
        }
    }

    /** Values in the same order as the SunShadow block in shadow_apply.fsh. */
    private static List<Float> settings(CameraRenderState camera) {
        List<Float> v = new ArrayList<>();
        Matrix4f p = camera.projectionMatrix;
        v.add(p.get(0, 0));
        v.add(p.get(1, 1));
        v.add(p.get(2, 2));
        v.add(p.get(3, 2));
        v.add(ShadowMap.zeroToOne() ? 1f : 0f);
        Matrix4f view = camera.viewRotationMatrix;
        for (int c = 0; c < 3; c++) {
            for (int r = 0; r < 3; r++) {
                v.add(view.get(c, r));
            }
        }
        Matrix4f light = ShadowMap.lightProj();
        for (int c = 0; c < 4; c++) {
            for (int r = 0; r < 4; r++) {
                v.add(light.get(c, r));
            }
        }
        v.add(ShadowMap.strength());
        // Bias of 0.15 blocks, expressed in depth units for either depth convention.
        v.add((float) (0.15 / ShadowMap.HALF_DEPTH));
        v.add(1f / ShadowMap.size());
        v.add(0f);
        return v;
    }

    private static Map<String, List<UniformValue>> uniforms(List<Float> values) {
        List<UniformValue> list = new ArrayList<>();
        for (float value : values) {
            list.add(new UniformValue.FloatUniform(value));
        }
        return Map.of("SunShadow", list);
    }

    private static PostChain load(List<Float> values) throws Exception {
        ShaderManagerAccessor access = (ShaderManagerAccessor) Minecraft.getInstance().getShaderManager();
        Identifier swap = LumenCraft.id("sun_shadow_swap");
        PostChainConfig.Pass shade = new PostChainConfig.Pass(SCREEN_VERTEX, LumenCraft.id("post/shadow_apply"),
                List.of(new PostChainConfig.TargetInput("In", PostChain.MAIN_TARGET_ID, false, true),
                        new PostChainConfig.TargetInput("Depth", PostChain.MAIN_TARGET_ID, true, false),
                        new PostChainConfig.TargetInput("ShadowDepth", SHADOW_ID, true, false)),
                swap, uniforms(values));
        PostChainConfig.Pass copy = new PostChainConfig.Pass(SCREEN_VERTEX, LumenCraft.id("post/copy"),
                List.of(new PostChainConfig.TargetInput("In", swap, false, false)),
                PostChain.MAIN_TARGET_ID, Map.of());
        PostChainConfig config = new PostChainConfig(
                Map.of(swap, new PostChainConfig.InternalTarget(Optional.empty(), Optional.empty(), false, 0)),
                List.of(shade, copy));
        return PostChain.load(config, Minecraft.getInstance().getTextureManager(),
                Set.of(PostChain.MAIN_TARGET_ID, SHADOW_ID), LumenCraft.id("sun_shadow"),
                access.lumencraft$projection(), access.lumencraft$projectionBuffer());
    }

    private static void update(List<Float> values) {
        PostChainAccessor access = (PostChainAccessor) chain;
        List<PostPass> passes = new ArrayList<>(access.lumencraft$passes());
        PostPass old = passes.get(0);
        PostPassAccessor parts = (PostPassAccessor) old;
        passes.set(0, new PostPass(parts.lumencraft$pipeline(), parts.lumencraft$output(),
                uniforms(values), parts.lumencraft$inputs()));
        access.lumencraft$setPasses(List.copyOf(passes));
        old.close();
    }
}
