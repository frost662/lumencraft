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
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.dimension.DimensionType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Bright day and night lighting: a final grade on the whole frame. By day it adds light and a warm sun
 * colour; by night it adds a cool moonlit colour and lifts the shadows so the scene stays readable.
 */
public final class LightGrade {
    private static final Identifier SCREEN_VERTEX = Identifier.withDefaultNamespace("core/screentriangle");

    private static PostChain chain;
    private static List<Float> applied;
    private static boolean failed;

    private LightGrade() {
    }

    public static void reset() {
        if (chain != null) {
            chain.close();
            chain = null;
        }
        applied = null;
        failed = false;
    }

    public static void render(RenderTarget main, GraphicsResourceAllocator allocator, SkyRenderState sky) {
        Config c = Config.get();
        if (failed || !c.enabled || c.brightLighting <= 0 || sky.skybox != DimensionType.Skybox.OVERWORLD) {
            return;
        }
        // 1 in full daylight, 0 at night, smooth through dawn and dusk. Rounded so a steady sky does not rebuild.
        float day = smooth(-0.1f, 0.3f, (float) Math.cos(sky.sunAngle));
        List<Float> wanted = List.of(Math.round(day * 64f) / 64f, Math.round(c.brightLighting * 64f) / 64f, 0f, 0f);
        try {
            if (chain == null) {
                chain = load(wanted);
            } else if (!wanted.equals(applied)) {
                update(wanted);
            }
            applied = wanted;
            chain.process(main, allocator);
        } catch (Exception e) {
            System.err.println("[LumenCraft] Bright lighting turned off, this PC could not run it: " + e);
            failed = true;
        }
    }

    private static float smooth(float edge0, float edge1, float x) {
        float t = Math.max(0f, Math.min(1f, (x - edge0) / (edge1 - edge0)));
        return t * t * (3f - 2f * t);
    }

    private static Map<String, List<UniformValue>> uniforms(List<Float> values) {
        List<UniformValue> list = new ArrayList<>();
        for (float value : values) {
            list.add(new UniformValue.FloatUniform(value));
        }
        return Map.of("LightGrade", list);
    }

    private static PostChain load(List<Float> values) throws Exception {
        ShaderManagerAccessor access = (ShaderManagerAccessor) Minecraft.getInstance().getShaderManager();
        Identifier swap = LumenCraft.id("light_grade_swap");
        PostChainConfig.Pass grade = new PostChainConfig.Pass(SCREEN_VERTEX, LumenCraft.id("post/light_grade"),
                List.of(new PostChainConfig.TargetInput("In", PostChain.MAIN_TARGET_ID, false, true)),
                swap, uniforms(values));
        PostChainConfig.Pass copy = new PostChainConfig.Pass(SCREEN_VERTEX, LumenCraft.id("post/copy"),
                List.of(new PostChainConfig.TargetInput("In", swap, false, false)),
                PostChain.MAIN_TARGET_ID, Map.of());
        PostChainConfig config = new PostChainConfig(
                Map.of(swap, new PostChainConfig.InternalTarget(Optional.empty(), Optional.empty(), false, 0)),
                List.of(grade, copy));
        return PostChain.load(config, Minecraft.getInstance().getTextureManager(),
                Set.of(PostChain.MAIN_TARGET_ID), LumenCraft.id("light_grade"),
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
