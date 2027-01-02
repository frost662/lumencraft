package com.lumencraft;

import com.lumencraft.mixin.sodium.SodiumWorldRendererAccessor;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.ChunkRenderMatrices;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.world.level.dimension.DimensionType;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.joml.Vector4fc;

import java.util.Optional;
import java.util.OptionalDouble;

/**
 * Draws the world once from the sun (day) or moon (night) into a depth map. ShadowApply then darkens
 * every surface the map shows as hidden from the light. The light box moves in whole texels, so the
 * shadows stay put while the camera walks.
 */
public final class ShadowMap {
    /** Half the depth range along the light direction, in blocks. */
    static final double HALF_DEPTH = 200.0;

    private static TextureTarget target;
    private static int size;
    private static boolean failed;
    private static boolean ready;
    private static Matrix4f lightProj = new Matrix4f();
    private static float strength;
    private static boolean zeroToOne;

    private ShadowMap() {
    }

    public static void reset() {
        if (target != null) {
            target.destroyBuffers();
            target = null;
        }
        size = 0;
        failed = false;
        ready = false;
    }

    /** Renders the light's depth map for this frame. Returns true when the map is ready to use. */
    public static boolean render(CameraRenderState camera, SkyRenderState sky) {
        ready = false;
        Config c = Config.get();
        if (failed || !c.enabled || c.sunCastShadows <= 0 || sky.skybox != DimensionType.Skybox.OVERWORLD) {
            return false;
        }
        boolean day = Math.cos(sky.sunAngle) > -0.1;
        double angle = day ? sky.sunAngle : sky.moonAngle;
        if (Math.cos(angle) < 0.02) {
            return false; // the light is below the horizon
        }
        SodiumWorldRenderer world = SodiumWorldRenderer.instanceNullable();
        if (world == null) {
            return false;
        }
        try {
            float quality = c.sunShadowQuality;
            int wanted = quality < 0.34f ? 512 : quality < 0.67f ? 1024 : 2048;
            if (target == null || size != wanted) {
                if (target != null) {
                    target.destroyBuffers();
                }
                size = wanted;
                target = new TextureTarget("lumencraft_sun_shadow", size, size, GpuFormat.RGBA8_UNORM, GpuFormat.D32_FLOAT);
            }
            // Half-width of the light box in blocks: near the camera at low quality, wider at high quality.
            double radius = 24.0 + 56.0 * quality;

            Matrix4f p = camera.projectionMatrix;
            float a = p.get(2, 2);
            float b = p.get(3, 2);
            float far = camera.depthFar > 1f ? camera.depthFar : 1000f;
            float ndcFar = (b - a * far) / far;
            zeroToOne = Math.abs(ndcFar) < 0.5f;

            // Light axes: s points at the sun or moon; r and u complete a right-handed frame around it.
            Vector3f s = new Vector3f((float) -Math.sin(angle), (float) Math.cos(angle), 0f).normalize();
            Vector3f ref = Math.abs(s.y) > 0.99f ? new Vector3f(0f, 0f, 1f) : new Vector3f(0f, 1f, 0f);
            Vector3f r = new Vector3f(ref).cross(s).normalize();
            Vector3f u = new Vector3f(s).cross(r).normalize();
            // Rotation only: positions reach the light camera relative to the player, as Sodium draws them.
            Matrix4f lv = new Matrix4f(r.x, u.x, s.x, 0f, r.y, u.y, s.y, 0f, r.z, u.z, s.z, 0f, 0f, 0f, 0f, 1f);

            // Snap the box to the texel grid in world space so the shadow edges do not crawl as the camera moves.
            double texel = 2.0 * radius / size;
            double cu = camera.pos.x * r.x + camera.pos.y * r.y + camera.pos.z * r.z;
            double cv = camera.pos.x * u.x + camera.pos.y * u.y + camera.pos.z * u.z;
            double left = Math.floor((cu - radius) / texel) * texel - cu;
            double bottom = Math.floor((cv - radius) / texel) * texel - cv;
            double width = 2.0 * radius;
            float sx = (float) (2.0 / width);
            float tx = (float) (-(2.0 * left + width) / width);
            float sy = (float) (2.0 / width);
            float ty = (float) (-(2.0 * bottom + width) / width);
            // Depth: nearer the sun maps to a larger value, the same way the main depth buffer is reversed.
            float sz = zeroToOne ? (float) (1.0 / (2.0 * HALF_DEPTH)) : (float) (1.0 / HALF_DEPTH);
            float tz = zeroToOne ? 0.5f : 0f;
            Matrix4f proj = new Matrix4f(sx, 0f, 0f, 0f, 0f, sy, 0f, 0f, 0f, 0f, sz, 0f, tx, ty, tz, 1f);
            lightProj = new Matrix4f(proj).mul(lv);
            strength = c.sunCastShadows * (day ? 1f : 0.5f);

            Optional<Vector4fc> clearColor = Optional.of(new Vector4f(1f, 1f, 1f, 1f));
            CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
            ChunkRenderMatrices lightMatrices = new ChunkRenderMatrices(proj, lv);
            // Sodium sets up the block atlas and light state here before each layer, as it does for the frame.
            world.prepareChunkRendering(lightMatrices, camera.pos.x, camera.pos.y, camera.pos.z);
            try (RenderPass pass = encoder.createRenderPass(() -> "LumenCraft sun shadow", RenderPassLayouts.COLOR_DEPTH,
                    target.getColorTextureView(), clearColor, target.getDepthTextureView(), OptionalDouble.of(0.0))) {
                world.drawChunkLayer(pass, ChunkSectionLayerGroup.OPAQUE, lightMatrices,
                        camera.pos.x, camera.pos.y, camera.pos.z, null, false);
            }
            // The light's camera uniforms were just written; let the next Sodium draw write the real ones.
            ((SodiumWorldRendererAccessor) world).lumencraft$uniforms().prepareFrame();
            ready = true;
            return true;
        } catch (Throwable e) {
            report("Sun shadow map", e);
            failed = true;
            return false;
        }
    }

    /** Logs the failure with its stage and the frames that matter, so the CI log shows where it broke. */
    static void report(String stage, Throwable e) {
        System.err.println("[LumenCraft] " + stage + " turned off, this PC could not run it: " + e);
        for (StackTraceElement el : e.getStackTrace()) {
            String name = el.getClassName();
            if (name.contains("lumencraft") || name.contains("PostChain") || name.contains("FrameGraph")
                    || name.contains("renderpearl") || name.contains("sodium")) {
                System.err.println("[LumenCraft] at " + el);
            }
        }
    }

    static boolean ready() {
        return ready;
    }

    static TextureTarget target() {
        return target;
    }

    static Matrix4f lightProj() {
        return lightProj;
    }

    static float strength() {
        return strength;
    }

    static boolean zeroToOne() {
        return zeroToOne;
    }

    static int size() {
        return size;
    }
}
