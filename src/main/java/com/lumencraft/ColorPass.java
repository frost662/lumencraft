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
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.client.renderer.UniformValue;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** One full-screen pass for color, haze, bloom, vignette and tints. */
public final class ColorPass {
    private static final Identifier SCREEN_VERTEX = Identifier.withDefaultNamespace("core/screentriangle");

    private static PostChain chain;
    private static Object loadedFor;
    private static List<Float> applied;
    private static boolean failed;

    private ColorPass() {
    }

    private static List<Float> values(Config c) {
        // Same order as the LumenSettings block in vibrant.fsh.
        return List.of(c.saturation, c.exposure, c.dreamyHaze, c.softBloom, c.shadowLift, c.sunWarmth,
                c.contrast, c.vignette, c.warmTint, c.coolTint);
    }

    private static Map<String, List<UniformValue>> uniforms(List<Float> values) {
        List<UniformValue> list = new ArrayList<>();
        for (float value : values) {
            list.add(new UniformValue.FloatUniform(value));
        }
        return Map.of("LumenSettings", list);
    }

    public static void render(RenderTarget main, GraphicsResourceAllocator allocator) {
        Config c = Config.get();
        boolean neutral = c.saturation == 1 && c.exposure == 1 && c.dreamyHaze == 0 && c.softBloom == 0
                && c.shadowLift == 0 && c.sunWarmth == 0 && c.contrast == 1 && c.vignette == 0
                && c.warmTint == 0 && c.coolTint == 0;
        if (!c.enabled || neutral) {
            return;
        }
        ShaderManager shaders = Minecraft.getInstance().getShaderManager();
        ShaderManagerAccessor access = (ShaderManagerAccessor) shaders;
        // A resource reload replaces this cache, so the chain has to be built again.
        if (loadedFor != access.lumencraft$postChains()) {
            close();
            loadedFor = access.lumencraft$postChains();
            failed = false;
        }
        if (failed) {
            return;
        }
        List<Float> wanted = values(c);
        try {
            if (chain == null) {
                chain = load(access, wanted);
                applied = wanted;
            } else if (!wanted.equals(applied)) {
                update(wanted);
                applied = wanted;
            }
            chain.process(main, allocator);
        } catch (Exception e) {
            // Never crash the game over a visual effect.
            System.err.println("[LumenCraft] Color effects turned off, this PC could not run them: " + e);
            failed = true;
        }
    }

    private static PostChain load(ShaderManagerAccessor access, List<Float> values) throws Exception {
        Identifier swap = LumenCraft.id("swap");
        PostChainConfig.Pass color = new PostChainConfig.Pass(SCREEN_VERTEX, LumenCraft.id("post/vibrant"),
                List.of(new PostChainConfig.TargetInput("In", PostChain.MAIN_TARGET_ID, false, true)),
                swap, uniforms(values));
        PostChainConfig.Pass copy = new PostChainConfig.Pass(SCREEN_VERTEX, LumenCraft.id("post/copy"),
                List.of(new PostChainConfig.TargetInput("In", swap, false, false)),
                PostChain.MAIN_TARGET_ID, Map.of());
        PostChainConfig config = new PostChainConfig(
                Map.of(swap, new PostChainConfig.InternalTarget(Optional.empty(), Optional.empty(), false, 0)),
                List.of(color, copy));
        return PostChain.load(config, Minecraft.getInstance().getTextureManager(),
                Set.of(PostChain.MAIN_TARGET_ID), LumenCraft.id("vibrant"),
                access.lumencraft$projection(), access.lumencraft$projectionBuffer());
    }

    /** Swaps in new settings while keeping the already compiled shader. */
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

    private static void close() {
        if (chain != null) {
            chain.close();
            chain = null;
        }
    }
}
