package com.lumencraft;

import com.lumencraft.mixin.PostChainAccessor;
import com.lumencraft.mixin.PostPassAccessor;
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
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Screen-space reflections. Water (marked in alpha, see PipelineAlphaMixin and Sway) always
 * reflects. Solid ground that faces up gets a wet sheen while it rains. Each pixel walks the
 * reflected view ray through the depth buffer and takes the color it hits. Off by default.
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

    public static void render(RenderTarget main, GraphicsResourceAllocator allocator, CameraRenderState camera, float rain) {
        Config c = Config.get();
        if (failed || !c.enabled || (!c.reflections && !c.rainReflections)) {
            return;
        }
        List<Float> wanted = settings(camera, c.rainReflections ? rain : 0f, c.reflections, c);
        try {
            if (chain == null) {
                chain = load(wanted);
            } else if (!wanted.equals(applied)) {
                update(wanted);
            }
            applied = wanted;
            chain.process(main, allocator);
        } catch (Exception e) {
            System.err.println("[LumenCraft] Reflections turned off, this PC could not run them: " + e);
            failed = true;
        }
    }

    /**
     * Projection terms that turn a depth value back into a view-space position, which way the
     * depth buffer is scaled (found from the far plane), where world up points in view space, and rain.
     */
    private static List<Float> settings(CameraRenderState camera, float rain, boolean water, Config c) {
        Matrix4f p = camera.projectionMatrix;
        float a = p.get(2, 2);
        float b = p.get(3, 2);
        float far = camera.depthFar > 1f ? camera.depthFar : 1000f;
        // Sky is stored as 0, which is the far plane. Its NDC z is about -1 (GL range) or 0 (0..1 range).
        float ndcFar = (b - a * far) / far;
        float mode = Math.abs(ndcFar) < 0.5f ? 1f : 0f;
        Vector4f up = new Vector4f(0f, 1f, 0f, 0f);
        camera.viewRotationMatrix.transform(up);
        return List.of(p.get(0, 0), p.get(1, 1), a, b, mode,
                round(up.x), round(up.y), round(up.z), round(Math.max(0f, Math.min(1f, rain))), water ? 1f : 0f,
                round(Math.max(0f, Math.min(1f, c.waterReflectStrength))),
                round(Math.max(0f, Math.min(1f, c.rainSheen))));
    }

    private static float round(float v) {
        return Math.round(v * 256f) / 256f;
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

    /** Changes the uniforms of the running pass without rebuilding the chain. */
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
