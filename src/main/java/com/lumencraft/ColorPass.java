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

/**
 * Color, haze, vignette and tints in one full-screen pass. The soft bloom is gathered on a small
 * copy of the screen first, which is far cheaper than blurring every pixel.
 */
public final class ColorPass {
    private static final Identifier SCREEN_VERTEX = Identifier.withDefaultNamespace("core/screentriangle");

    private static PostChain chain;
    private static List<Float> applied;
    private static boolean failed;
    private static boolean glowing;
    /** Where the pass that reads the settings sits in the chain. */
    private static final int COLOR_PASS = 2;

    private ColorPass() {
    }

    private static List<Float> values(Config c) {
        // Same order as the LumenSettings block in vibrant.fsh.
        return List.of(c.saturation, c.exposure, c.dreamyHaze, c.softBloom, c.shadowLift, c.sunWarmth,
                c.contrast, c.vignette, c.warmTint, c.coolTint, c.shadowTint);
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
        if (failed) {
            return;
        }
        List<Float> wanted = values(c);
        try {
            boolean glow = c.softBloom > 0;
            if (chain != null && glow != glowing) {
                close();
            }
            if (chain == null) {
                chain = load(access, wanted, glow);
                glowing = glow;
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

    /** Called after resources reload, so the chain is built again from the new shaders. */
    public static void reset() {
        close();
        failed = false;
    }

    private static PostChain load(ShaderManagerAccessor access, List<Float> values, boolean glow) throws Exception {
        Identifier swap = LumenCraft.id("swap");
        Identifier bright = LumenCraft.id("bright");
        Identifier blurred = LumenCraft.id("blurred");
        // With bloom off these shrink to a single black pixel and cost nothing.
        int width = glow ? 384 : 1;
        int height = glow ? 216 : 1;
        PostChainConfig.Pass extract = new PostChainConfig.Pass(SCREEN_VERTEX, LumenCraft.id("post/bright"),
                List.of(new PostChainConfig.TargetInput("In", PostChain.MAIN_TARGET_ID, false, true)),
                bright, Map.of());
        PostChainConfig.Pass blur = new PostChainConfig.Pass(SCREEN_VERTEX, LumenCraft.id("post/blur"),
                List.of(new PostChainConfig.TargetInput("In", bright, false, true)),
                blurred, Map.of());
        PostChainConfig.Pass color = new PostChainConfig.Pass(SCREEN_VERTEX, LumenCraft.id("post/vibrant"),
                List.of(new PostChainConfig.TargetInput("In", PostChain.MAIN_TARGET_ID, false, true),
                        new PostChainConfig.TargetInput("Glow", blurred, false, true)),
                swap, uniforms(values));
        PostChainConfig.Pass copy = new PostChainConfig.Pass(SCREEN_VERTEX, LumenCraft.id("post/copy"),
                List.of(new PostChainConfig.TargetInput("In", swap, false, false)),
                PostChain.MAIN_TARGET_ID, Map.of());
        PostChainConfig.InternalTarget small = new PostChainConfig.InternalTarget(
                Optional.of(width), Optional.of(height), false, 0);
        PostChainConfig config = new PostChainConfig(
                Map.of(swap, new PostChainConfig.InternalTarget(Optional.empty(), Optional.empty(), false, 0),
                        bright, small, blurred, small),
                List.of(extract, blur, color, copy));
        return PostChain.load(config, Minecraft.getInstance().getTextureManager(),
                Set.of(PostChain.MAIN_TARGET_ID), LumenCraft.id("vibrant"),
                access.lumencraft$projection(), access.lumencraft$projectionBuffer());
    }

    /** Swaps in new settings while keeping the already compiled shader. */
    private static void update(List<Float> values) {
        PostChainAccessor access = (PostChainAccessor) chain;
        List<PostPass> passes = new ArrayList<>(access.lumencraft$passes());
        PostPass old = passes.get(COLOR_PASS);
        PostPassAccessor parts = (PostPassAccessor) old;
        passes.set(COLOR_PASS, new PostPass(parts.lumencraft$pipeline(), parts.lumencraft$output(),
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
