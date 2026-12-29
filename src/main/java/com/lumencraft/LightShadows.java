package com.lumencraft;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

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
    private static Level lastLevel;
    private static int next;

    private LightShadows() {
    }

    public static void tick(Minecraft client) {
        Config c = Config.get();
        if (client.level != lastLevel) {
            lastLevel = client.level;
            meshes = new HashMap<>();
        }
        if (client.level == null || !c.enabled || c.lightShadows <= 0) {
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
        meshes.put(target, build(client.level, target));
    }

    private static List<ShadowMath.Quad> build(Level level, BlockPos light) {
        BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();
        ShadowMath.Blocks solid = (x, y, z) -> {
            probe.set(x, y, z);
            BlockState state = level.getBlockState(probe);
            // Glowing full blocks (glowstone, lanterns in walls) do not cast shadows.
            return state.getLightEmission() == 0 && state.isSolidRender();
        };
        ShadowMath.Sky sky = (x, y, z) -> {
            probe.set(x, y, z);
            return level.getBrightness(LightLayer.SKY, probe) / 15f;
        };
        return ShadowMath.build(solid, sky, light.getX() + 0.5, light.getY() + 0.6, light.getZ() + 0.5,
                RADIUS, CELLS, daylight(level));
    }

    /** 1 during the day, 0 from early evening to dawn. */
    private static float daylight(Level level) {
        long time = level.getOverworldClockTime() % 24000L;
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

    public static void submit(LevelSubmitContext context) {
        Config c = Config.get();
        if (!c.enabled || c.lightShadows <= 0 || meshes.isEmpty()) {
            return;
        }
        Vec3 eye = context.levelState().cameraRenderState.pos;
        List<List<ShadowMath.Quad>> visible = new ArrayList<>(meshes.values());
        float strength = Math.min(1f, c.lightShadows) * 0.9f;

        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.debugQuads(),
                (pose, buffer) -> {
                    for (List<ShadowMath.Quad> mesh : visible) {
                        for (ShadowMath.Quad quad : mesh) {
                            for (int i = 0; i < 4; i++) {
                                buffer.addVertex(pose,
                                                (float) (quad.x()[i] - eye.x),
                                                (float) (quad.y()[i] - eye.y),
                                                (float) (quad.z()[i] - eye.z))
                                        .setColor(0f, 0f, 0.04f, quad.shade()[i] * strength);
                            }
                        }
                    }
                });
    }
}
