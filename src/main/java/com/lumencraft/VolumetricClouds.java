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
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.dimension.DimensionType;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Volumetric clouds: a raymarched cloud layer drawn into the sky. It is traced at a fraction of
 * screen resolution and blended in softly, which keeps the cost low. It replaces the flat vanilla
 * clouds while it is on. Off by default on the vanilla preset.
 */
public final class VolumetricClouds {
    private static final Identifier SCREEN_VERTEX = Identifier.withDefaultNamespace("core/screentriangle");

    private static PostChain chain;
    private static int appliedWidth;
    private static int appliedHeight;
    private static boolean failed;
    /** True when the layer drew on the last frame. Vanilla clouds step aside only then. */
    private static boolean drawn;

    private VolumetricClouds() {
    }

    /** Blocks the clouds have drifted with the wind, kept in double precision between frames. */
    private static double windDistance;
    /** Seconds of cloud time, used for the slow boiling of the cloud edges. */
    private static double cloudClock;
    private static long lastNanos;
    /** Wind speed in blocks per second at a cloud speed of 1. */
    private static final double WIND_SPEED = 1.5;

    /** True when the volumetric layer draws and should replace the flat vanilla clouds. */
    public static boolean replacesVanilla() {
        Config c = Config.get();
        return drawn && !failed && c.enabled && c.volumetricClouds;
    }

    public static void reset() {
        if (chain != null) {
            chain.close();
            chain = null;
        }
        failed = false;
    }

    public static void render(RenderTarget main, GraphicsResourceAllocator allocator, CameraRenderState camera,
                              SkyRenderState sky, float cloudHeight) {
        Config c = Config.get();
        drawn = false;
        // Advance the clouds every frame, even when they are hidden, so they do not jump when they come back.
        long now = System.nanoTime();
        double dt = lastNanos == 0 ? 0 : Math.min(0.1, (now - lastNanos) / 1e9);
        lastNanos = now;
        windDistance += dt * WIND_SPEED * c.cloudSpeed;
        cloudClock += dt * c.cloudSpeed;
        // Above the layer the flat vanilla clouds stay visible, since the volumetric layer cannot be seen from there.
        if (failed || !c.enabled || !c.volumetricClouds || sky.skybox != DimensionType.Skybox.OVERWORLD
                || camera.pos.y >= cloudHeight) {
            return;
        }
        float quality = Math.max(0.125f, Math.min(0.5f, c.cloudQuality));
        int width = Math.max(1, Math.round(Minecraft.getInstance().getWindow().getWidth() * quality));
        int height = Math.max(1, Math.round(Minecraft.getInstance().getWindow().getHeight() * quality));
        try {
            if (chain == null || width != appliedWidth || height != appliedHeight) {
                if (chain != null) {
                    chain.close();
                }
                chain = load(width, height);
                appliedWidth = width;
                appliedHeight = height;
            }
            update(settings(camera, sky, cloudHeight, c));
            chain.process(main, allocator);
            drawn = true;
        } catch (Exception e) {
            System.err.println("[LumenCraft] Volumetric clouds turned off, this PC could not run them: " + e);
            failed = true;
        }
    }

    private static List<Float> settings(CameraRenderState camera, SkyRenderState sky, float cloudHeight, Config c) {
        Matrix4f p = camera.projectionMatrix;
        Matrix4f r = camera.viewRotationMatrix;
        // Sun direction in world axes, the same path across the sky that the sun is drawn on.
        float sunX = (float) -Math.sin(sky.sunAngle);
        float sunY = (float) Math.cos(sky.sunAngle);
        float bottom = cloudHeight - (float) camera.pos.y;
        return List.of(
                p.get(0, 0), p.get(1, 1),
                // Rows of the inverse view rotation. The inverse of a rotation is its transpose, so each row
                // is a column of the view matrix. JOML reads get(column, row).
                r.get(0, 0), r.get(0, 1), r.get(0, 2),
                r.get(1, 0), r.get(1, 1), r.get(1, 2),
                r.get(2, 0), r.get(2, 1), r.get(2, 2),
                sunX, sunY, 0f,
                bottom, bottom + Math.max(8f, c.cloudThickness),
                Math.max(0f, Math.min(1f, c.cloudCoverage)),
                Math.max(0f, Math.min(2f, c.cloudDensity)),
                (float) windDistance,
                (float) camera.pos.x, (float) camera.pos.z,
                (float) cloudClock);
    }

    private static Map<String, List<UniformValue>> uniforms(List<Float> values) {
        List<UniformValue> list = new ArrayList<>();
        for (float value : values) {
            list.add(new UniformValue.FloatUniform(value));
        }
        return Map.of("CloudSettings", list);
    }

    private static PostChain load(int width, int height) throws Exception {
        ShaderManagerAccessor access = (ShaderManagerAccessor) Minecraft.getInstance().getShaderManager();
        Identifier clouds = LumenCraft.id("clouds");
        Identifier swap = LumenCraft.id("cloud_swap");
        PostChainConfig.Pass trace = new PostChainConfig.Pass(SCREEN_VERTEX, LumenCraft.id("post/clouds"),
                List.of(new PostChainConfig.TargetInput("Depth", PostChain.MAIN_TARGET_ID, true, false)),
                clouds, uniforms(settings0()));
        PostChainConfig.Pass composite = new PostChainConfig.Pass(SCREEN_VERTEX, LumenCraft.id("post/cloud_composite"),
                List.of(new PostChainConfig.TargetInput("In", PostChain.MAIN_TARGET_ID, false, true),
                        new PostChainConfig.TargetInput("Depth", PostChain.MAIN_TARGET_ID, true, false),
                        new PostChainConfig.TargetInput("Clouds", clouds, false, true)),
                swap, Map.of());
        PostChainConfig.Pass copy = new PostChainConfig.Pass(SCREEN_VERTEX, LumenCraft.id("post/copy"),
                List.of(new PostChainConfig.TargetInput("In", swap, false, false)),
                PostChain.MAIN_TARGET_ID, Map.of());
        PostChainConfig config = new PostChainConfig(
                Map.of(clouds, new PostChainConfig.InternalTarget(Optional.of(width), Optional.of(height), false, 0),
                        swap, new PostChainConfig.InternalTarget(Optional.empty(), Optional.empty(), false, 0)),
                List.of(trace, composite, copy));
        return PostChain.load(config, Minecraft.getInstance().getTextureManager(),
                Set.of(PostChain.MAIN_TARGET_ID), LumenCraft.id("volumetric_clouds"),
                access.lumencraft$projection(), access.lumencraft$projectionBuffer());
    }

    /** Placeholder values for the first build; the real ones are written right after. */
    private static List<Float> settings0() {
        return List.of(1f, 1f, 1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f, 0f, 1f, 0f, 1f, 1f, 0f, 1f, 0f, 0f, 0f, 0f);
    }

    /** Writes the uniforms of the running pass without rebuilding the chain. */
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
