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
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * God rays: light streaming from the sun or moon past whatever is in front of it. Runs right after
 * the world is drawn, while the depth buffer still tells sky apart from blocks.
 */
public final class SunShafts {
    private static final Identifier SCREEN_VERTEX = Identifier.withDefaultNamespace("core/screentriangle");

    private static PostChain chain;
    private static List<Float> applied;
    private static boolean failed;

    private SunShafts() {
    }

    public static void reset() {
        if (chain != null) {
            chain.close();
            chain = null;
        }
        failed = false;
    }

    public static void render(RenderTarget main, GraphicsResourceAllocator allocator, CameraRenderState camera,
                              SkyRenderState sky) {
        Config c = Config.get();
        if (failed || !c.enabled || c.sunShafts <= 0 || sky.skybox != DimensionType.Skybox.OVERWORLD) {
            return;
        }
        List<Float> wanted = settings(c, camera, sky);
        if (wanted == null) {
            return; // sun and moon are out of sight
        }
        try {
            if (chain == null) {
                chain = load(wanted);
            } else if (!wanted.equals(applied)) {
                update(wanted);
            }
            applied = wanted;
            chain.process(main, allocator);
        } catch (Exception e) {
            System.err.println("[LumenCraft] Sun shafts turned off, this PC could not run them: " + e);
            failed = true;
        }
    }

    /** Screen position, color and strength of the light source, or null if there is nothing to draw. */
    private static List<Float> settings(Config c, CameraRenderState camera, SkyRenderState sky) {
        // Same path across the sky as the game draws.
        boolean day = Math.cos(sky.sunAngle) > -0.1;
        double angle = day ? sky.sunAngle : sky.moonAngle;
        Vector4f point = new Vector4f((float) -Math.sin(angle), (float) Math.cos(angle), 0, 0);
        float height = point.y;
        camera.viewRotationMatrix.transform(point);
        // How directly the camera faces it.
        float facing = -point.z;
        camera.projectionMatrix.transform(point);
        if (facing < 0.15f || point.w <= 0 || height < -0.08f) {
            return null;
        }
        float strength = c.sunShafts * Math.min(1, (facing - 0.15f) * 2.5f) * Math.min(1, (height + 0.08f) * 6)
                * sky.rainBrightness * (day ? 1f : 0.35f);
        if (strength < 0.01f) {
            return null;
        }
        float low = day ? Math.max(0, 1 - Math.abs(height) * 3) : 0;
        float red = day ? 1f : 0.55f;
        float green = day ? 0.9f - 0.3f * low : 0.68f;
        float blue = day ? 0.72f - 0.42f * low : 1f;
        return List.of(step(point.x / point.w * 0.5f + 0.5f), step(point.y / point.w * 0.5f + 0.5f),
                step(strength), 0f, red, green, blue, 0f);
    }

    /** Rounded, so a still camera does not rebuild anything. */
    private static float step(float value) {
        return Math.round(value * 512f) / 512f;
    }

    private static Map<String, List<UniformValue>> uniforms(List<Float> values) {
        List<UniformValue> list = new ArrayList<>();
        for (float value : values) {
            list.add(new UniformValue.FloatUniform(value));
        }
        return Map.of("ShaftSettings", list);
    }

    private static PostChain load(List<Float> values) throws Exception {
        ShaderManagerAccessor access = (ShaderManagerAccessor) Minecraft.getInstance().getShaderManager();
        Identifier rays = LumenCraft.id("rays");
        Identifier swap = LumenCraft.id("swap");
        PostChainConfig.Pass trace = new PostChainConfig.Pass(SCREEN_VERTEX, LumenCraft.id("post/rays"),
                List.of(new PostChainConfig.TargetInput("In", PostChain.MAIN_TARGET_ID, false, true),
                        new PostChainConfig.TargetInput("Depth", PostChain.MAIN_TARGET_ID, true, false)),
                rays, uniforms(values));
        PostChainConfig.Pass add = new PostChainConfig.Pass(SCREEN_VERTEX, LumenCraft.id("post/add"),
                List.of(new PostChainConfig.TargetInput("In", PostChain.MAIN_TARGET_ID, false, false),
                        new PostChainConfig.TargetInput("Rays", rays, false, true)),
                swap, Map.of());
        PostChainConfig.Pass copy = new PostChainConfig.Pass(SCREEN_VERTEX, LumenCraft.id("post/copy"),
                List.of(new PostChainConfig.TargetInput("In", swap, false, false)),
                PostChain.MAIN_TARGET_ID, Map.of());
        PostChainConfig config = new PostChainConfig(
                Map.of(rays, new PostChainConfig.InternalTarget(Optional.of(320), Optional.of(180), false, 0),
                        swap, new PostChainConfig.InternalTarget(Optional.empty(), Optional.empty(), false, 0)),
                List.of(trace, add, copy));
        return PostChain.load(config, Minecraft.getInstance().getTextureManager(),
                Set.of(PostChain.MAIN_TARGET_ID), LumenCraft.id("shafts"),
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
