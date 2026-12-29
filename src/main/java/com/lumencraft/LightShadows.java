package com.lumencraft;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Matrix4f;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LightType;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Real geometric shadows from block lights. For each nearby light, rays are traced from points on
 * the surrounding block faces back to the light; points that are blocked get darkened.
 * One light is rebuilt per tick so weak PCs do not stutter.
 */
public final class LightShadows {
    private static final int RADIUS = 7;
    private static final int CELLS = 4;

    private static Map<BlockPos, List<ShadowMath.Quad>> meshes = new HashMap<>();
    private static World lastWorld;
    private static int next;

    private LightShadows() {
    }

    public static void tick(MinecraftClient client) {
        Config c = Config.get();
        if (client.world != lastWorld) {
            lastWorld = client.world;
            meshes = new HashMap<>();
        }
        if (client.world == null || !c.enabled || c.lightShadows <= 0) {
            meshes.clear();
            return;
        }
        List<BlockPos> lights = GlowRenderer.nearestLights(Math.round(c.shadowLights));
        meshes.keySet().retainAll(lights);
        if (lights.isEmpty()) {
            return;
        }
        // Lights without a shadow mesh go first, then refresh the others in turn.
        BlockPos target = null;
        for (BlockPos pos : lights) {
            if (!meshes.containsKey(pos)) {
                target = pos;
                break;
            }
        }
        if (target == null) {
            target = lights.get(Math.floorMod(next++, lights.size()));
        }
        meshes.put(target, build(client.world, target));
    }

    private static List<ShadowMath.Quad> build(World world, BlockPos light) {
        BlockPos.Mutable probe = new BlockPos.Mutable();
        ShadowMath.Blocks solid = (x, y, z) -> {
            probe.set(x, y, z);
            BlockState state = world.getBlockState(probe);
            // Glowing full blocks (glowstone, lanterns in walls) do not cast shadows.
            return state.getLuminance() == 0 && state.isOpaqueFullCube(world, probe);
        };
        ShadowMath.Sky sky = (x, y, z) -> {
            probe.set(x, y, z);
            return world.getLightLevel(LightType.SKY, probe) / 15f;
        };
        Vec3d center = new Vec3d(light.getX() + 0.5, light.getY() + 0.6, light.getZ() + 0.5);
        return ShadowMath.build(solid, sky, center.x, center.y, center.z, RADIUS, CELLS, daylight(world));
    }

    /** 1 during the day, 0 from early evening to dawn. */
    private static float daylight(World world) {
        long time = world.getTimeOfDay() % 24000L;
        if (time >= 11500 && time < 13000) {
            return 1 - (time - 11500) / 1500f;
        }
        if (time >= 13000 && time < 22500) {
            return 0;
        }
        if (time >= 22500) {
            return (time - 22500) / 1500f;
        }
        return 1;
    }

    public static void render(WorldRenderContext context) {
        Config c = Config.get();
        if (!c.enabled || c.lightShadows <= 0 || meshes.isEmpty()) {
            return;
        }
        Vec3d eye = context.camera().getPos();
        Matrix4f m = context.matrixStack().peek().getPositionMatrix();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enablePolygonOffset();
        RenderSystem.polygonOffset(-1f, -10f);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.setShaderColor(1, 1, 1, 1);

        BufferBuilder buffer = Tessellator.getInstance().getBuffer();
        buffer.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        float strength = Math.min(1f, c.lightShadows) * 0.9f;
        for (List<ShadowMath.Quad> mesh : meshes.values()) {
            for (ShadowMath.Quad quad : mesh) {
                for (int i = 0; i < 4; i++) {
                    buffer.vertex(m,
                                    (float) (quad.x()[i] - eye.x),
                                    (float) (quad.y()[i] - eye.y),
                                    (float) (quad.z()[i] - eye.z))
                            .color(0f, 0f, 0.04f, quad.shade()[i] * strength)
                            .next();
                }
            }
        }
        buffer.end();
        BufferRenderer.draw(buffer);

        RenderSystem.polygonOffset(0f, 0f);
        RenderSystem.disablePolygonOffset();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }
}
