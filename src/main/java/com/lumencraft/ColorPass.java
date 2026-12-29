package com.lumencraft;

import com.lumencraft.mixin.ShaderEffectAccessor;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.JsonEffectGlShader;
import net.minecraft.client.gl.PostProcessShader;
import net.minecraft.client.gl.ShaderEffect;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;

/** One full-screen pass for vibrance, exposure, haze and soft bloom. */
public final class ColorPass {
    private static ShaderEffect effect;
    private static boolean failed;
    private static int width;
    private static int height;

    private ColorPass() {
    }

    public static void render(float tickDelta) {
        Config c = Config.get();
        MinecraftClient client = MinecraftClient.getInstance();
        boolean neutral = c.saturation == 1 && c.exposure == 1 && c.dreamyHaze == 0 && c.softBloom == 0
                && c.shadowLift == 0 && c.sunWarmth == 0;
        if (!c.enabled || neutral || failed || client.world == null) {
            return;
        }
        Framebuffer main = client.getFramebuffer();
        try {
            if (effect == null) {
                effect = new ShaderEffect(client.getTextureManager(), client.getResourceManager(), main,
                        new Identifier("shaders/post/lumencraft_vibrant.json"));
                width = 0;
            }
            if (width != main.textureWidth || height != main.textureHeight) {
                width = main.textureWidth;
                height = main.textureHeight;
                effect.setupDimensions(width, height);
            }
            for (PostProcessShader pass : ((ShaderEffectAccessor) effect).lumencraft$passes()) {
                JsonEffectGlShader program = pass.getProgram();
                program.getUniformByNameOrDummy("Saturation").set(c.saturation);
                program.getUniformByNameOrDummy("Exposure").set(c.exposure);
                program.getUniformByNameOrDummy("Haze").set(c.dreamyHaze);
                program.getUniformByNameOrDummy("Bloom").set(c.softBloom);
                program.getUniformByNameOrDummy("Lift").set(c.shadowLift);
                program.getUniformByNameOrDummy("Warmth").set(c.sunWarmth);
            }
            RenderSystem.disableBlend();
            RenderSystem.disableDepthTest();
            RenderSystem.enableTexture();
            RenderSystem.resetTextureMatrix();
            effect.render(tickDelta);
            RenderSystem.enableDepthTest();
        } catch (Exception e) {
            // Never crash the game over a visual effect.
            System.err.println("[LumenCraft] Color effects turned off, this PC could not run them: " + e);
            failed = true;
            close();
        }
        main.beginWrite(false);
    }

    private static void close() {
        if (effect != null) {
            effect.close();
            effect = null;
        }
    }

    public static class Reloader implements SimpleSynchronousResourceReloadListener {
        @Override
        public Identifier getFabricId() {
            return new Identifier(LumenCraft.ID, "color_pass");
        }

        @Override
        public void reload(ResourceManager manager) {
            close();
            failed = false;
        }
    }
}
