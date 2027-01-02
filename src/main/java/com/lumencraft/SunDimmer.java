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
 * Sun glare: darkens the open sky around the sun so the disc and its bloom haze are not blinding.
 * It only changes colour, never depth, so the god rays that run after it keep their strength.
 */
public final class SunDimmer {
    private static final Identifier SCREEN_VERTEX = Identifier.withDefaultNamespace("core/screentriangle");

    private static PostChain chain;
    private static List<Float> applied;
    private static boolean failed;

    private SunDimmer() {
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
        if (failed || !c.enabled || c.sunGlare <= 0 || sky.skybox != DimensionType.Skybox.OVERWORLD) {
            return;
        }
        List<Float> wanted = settings(c, camera, sky);
        if (wanted == null) {
            return; // the sun is not up or not in view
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
            System.err.println("[LumenCraft] Sun glare turned off, this PC could not run it: " + e);
            failed = true;
        }
    }

    /** Screen position and strength of the dimming, or null if there is nothing to dim. */
    private static List<Float> settings(Config c, CameraRenderState camera, SkyRenderState sky) {
        if (Math.cos(sky.sunAngle) <= -0.1) {
            return null; // daytime sun only
        }
        Vector4f point = new Vector4f((float) -Math.sin(sky.sunAngle), (float) Math.cos(sky.sunAngle), 0, 0);
        float height = point.y;
        camera.viewRotationMatrix.transform(point);
        float facing = -point.z;
        camera.projectionMatrix.transform(point);
        if (facing < 0.05f || point.w <= 0 || height < -0.1f) {
            return null;
        }
        float amount = c.sunGlare * Math.min(1, (facing - 0.05f) * 4) * Math.min(1, (height + 0.1f) * 6);
        if (amount < 0.01f) {
            return null;
        }
        float aspect = (float) Minecraft.getInstance().getWindow().getWidth()
                / Math.max(1, Minecraft.getInstance().getWindow().getHeight());
        return List.of(step(point.x / point.w * 0.5f + 0.5f), step(point.y / point.w * 0.5f + 0.5f),
                step(Math.min(1f, amount)), aspect);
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
        return Map.of("SunDim", list);
    }

    private static PostChain load(List<Float> values) throws Exception {
        ShaderManagerAccessor access = (ShaderManagerAccessor) Minecraft.getInstance().getShaderManager();
        Identifier swap = LumenCraft.id("sun_dim_swap");
        PostChainConfig.Pass dim = new PostChainConfig.Pass(SCREEN_VERTEX, LumenCraft.id("post/sun_dim"),
                List.of(new PostChainConfig.TargetInput("In", PostChain.MAIN_TARGET_ID, false, true),
                        new PostChainConfig.TargetInput("Depth", PostChain.MAIN_TARGET_ID, true, false)),
                swap, uniforms(values));
        PostChainConfig.Pass copy = new PostChainConfig.Pass(SCREEN_VERTEX, LumenCraft.id("post/copy"),
                List.of(new PostChainConfig.TargetInput("In", swap, false, false)),
                PostChain.MAIN_TARGET_ID, Map.of());
        PostChainConfig config = new PostChainConfig(
                Map.of(swap, new PostChainConfig.InternalTarget(Optional.empty(), Optional.empty(), false, 0)),
                List.of(dim, copy));
        return PostChain.load(config, Minecraft.getInstance().getTextureManager(),
                Set.of(PostChain.MAIN_TARGET_ID), LumenCraft.id("sun_dim"),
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
