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
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Cast shadows on screen: surfaces lit by the sun (day) or moon (night) are darkened where something
 * in view blocks the light. Works with Sodium and Iris because it only reads the finished depth buffer.
 */
public final class ScreenShadows {
    private static final Identifier SCREEN_VERTEX = Identifier.withDefaultNamespace("core/screentriangle");
    /** How far toward the light, in blocks, the shadow search looks for an occluder. */
    private static final float REACH = 30f;

    private static PostChain chain;
    private static List<Float> applied;
    private static boolean failed;

    private ScreenShadows() {
    }

    public static void reset() {
        if (chain != null) {
            chain.close();
            chain = null;
        }
        applied = null;
        failed = false;
    }

    public static void render(RenderTarget main, GraphicsResourceAllocator allocator, CameraRenderState camera,
                              SkyRenderState sky) {
        Config c = Config.get();
        if (failed || !c.enabled || c.sunCastShadows <= 0 || sky.skybox != DimensionType.Skybox.OVERWORLD) {
            return;
        }
        List<Float> wanted = settings(c, camera, sky, main);
        if (wanted == null) {
            return;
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
            System.err.println("[LumenCraft] Cast shadows turned off, this PC could not run them: " + e);
            failed = true;
        }
    }

    /** Light direction in view space, projection terms and strength, or null when there is no light. */
    private static List<Float> settings(Config c, CameraRenderState camera, SkyRenderState sky, RenderTarget main) {
        boolean day = Math.cos(sky.sunAngle) > -0.1;
        double angle = day ? sky.sunAngle : sky.moonAngle;
        if (Math.cos(angle) < 0.02) {
            return null; // the light is below the horizon
        }
        Vector4f dir = new Vector4f((float) -Math.sin(angle), (float) Math.cos(angle), 0, 0);
        camera.viewRotationMatrix.transform(dir);
        float strength = c.sunCastShadows * (day ? 1f : 0.5f) * sky.rainBrightness;
        if (strength < 0.01f) {
            return null;
        }
        Matrix4f p = camera.projectionMatrix;
        float a = p.get(2, 2);
        float b = p.get(3, 2);
        float far = camera.depthFar > 1f ? camera.depthFar : 1000f;
        float ndcFar = (b - a * far) / far;
        float mode = Math.abs(ndcFar) < 0.5f ? 1f : 0f;
        return List.of(p.get(0, 0), p.get(1, 1), a, b, mode, dir.x, dir.y, dir.z,
                Math.round(strength * 256f) / 256f, REACH, 1f / Math.max(1, main.width), 1f / Math.max(1, main.height));
    }

    private static Map<String, List<UniformValue>> uniforms(List<Float> values) {
        List<UniformValue> list = new ArrayList<>();
        for (float value : values) {
            list.add(new UniformValue.FloatUniform(value));
        }
        return Map.of("ScreenShadow", list);
    }

    private static PostChain load(List<Float> values) throws Exception {
        ShaderManagerAccessor access = (ShaderManagerAccessor) Minecraft.getInstance().getShaderManager();
        Identifier swap = LumenCraft.id("screen_shadow_swap");
        PostChainConfig.Pass shade = new PostChainConfig.Pass(SCREEN_VERTEX, LumenCraft.id("post/screen_shadow"),
                List.of(new PostChainConfig.TargetInput("In", PostChain.MAIN_TARGET_ID, false, true),
                        new PostChainConfig.TargetInput("Depth", PostChain.MAIN_TARGET_ID, true, false)),
                swap, uniforms(values));
        PostChainConfig.Pass copy = new PostChainConfig.Pass(SCREEN_VERTEX, LumenCraft.id("post/copy"),
                List.of(new PostChainConfig.TargetInput("In", swap, false, false)),
                PostChain.MAIN_TARGET_ID, Map.of());
        PostChainConfig config = new PostChainConfig(
                Map.of(swap, new PostChainConfig.InternalTarget(Optional.empty(), Optional.empty(), false, 0)),
                List.of(shade, copy));
        return PostChain.load(config, Minecraft.getInstance().getTextureManager(),
                Set.of(PostChain.MAIN_TARGET_ID), LumenCraft.id("screen_shadow"),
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
