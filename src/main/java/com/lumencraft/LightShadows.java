package com.lumencraft;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Shadows from block lights, worked out for all nearby lights together. The work is spread over
 * several ticks, and the finished shadows are shown until the next set is ready.
 */
public final class LightShadows {
    private static final int RADIUS = 6;
    private static final int CELLS = 3;
    /** Work per tick, and ticks to rest before refreshing. */
    private static final int BUDGET = 1500;
    private static final int REST = 30;
    /** How dark a fully blocked spot gets at 100%. Higher looks like holes, not shadows. */
    private static final float DARKEST = 0.65f;

    private static List<ShadowMath.Quad> mesh = List.of();
    private static ShadowMath.Builder builder;
    private static List<BlockPos> built = List.of();
    private static Level lastLevel;
    private static int rest;

    private LightShadows() {
    }

    public static boolean isOn() {
        Config c = Config.get();
        return c.shadowsOn && c.lightShadows > 0;
    }

    /** Turns light shadows on or off and remembers the choice. */
    public static void toggle() {
        Config c = Config.get();
        if (isOn()) {
            c.shadowsOn = false;
        } else {
            c.shadowsOn = true;
            // Some presets set the strength to zero, which would look like the switch did nothing.
            if (c.lightShadows <= 0) {
                c.lightShadows = new Config().lightShadows;
            }
        }
        c.save();
    }

    private static void clear() {
        mesh = List.of();
        builder = null;
        built = List.of();
        rest = 0;
    }

    public static void tick(Minecraft client) {
        Config c = Config.get();
        if (client.level != lastLevel) {
            lastLevel = client.level;
            clear();
        }
        if (client.level == null || !c.enabled || !isOn()) {
            clear();
            return;
        }
        if (builder == null) {
            List<BlockPos> lights = GlowRenderer.nearestLights(Math.round(c.shadowLights));
            if (lights.isEmpty()) {
                mesh = List.of();
                built = List.of();
                return;
            }
            // Start at once when different lights are near, otherwise only now and then.
            boolean changed = lights.size() != built.size() || !built.containsAll(lights);
            if (--rest > 0 && !changed) {
                return;
            }
            built = lights;
            builder = start(client.level, lights);
        }
        if (builder.step(BUDGET)) {
            mesh = builder.quads();
            builder = null;
            rest = REST;
        }
    }

    private static ShadowMath.Builder start(Level level, List<BlockPos> positions) {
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
        List<ShadowMath.Light> lights = new ArrayList<>();
        for (BlockPos pos : positions) {
            float power = level.getBlockState(pos).getLightEmission() / 15f;
            if (power > 0) {
                lights.add(new ShadowMath.Light(pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, power));
            }
        }
        return new ShadowMath.Builder(solid, sky, lights, RADIUS, CELLS, daylight(level));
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
        List<ShadowMath.Quad> quads = mesh;
        if (!c.enabled || !isOn() || quads.isEmpty()) {
            return;
        }
        var camera = context.levelState().cameraRenderState;
        Vec3 eye = camera.pos;
        Vector3f forward = camera.orientation.transform(new Vector3f(0, 0, -1));
        float strength = Math.min(1f, c.lightShadows) * DARKEST;

        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.debugQuads(),
                (pose, buffer) -> {
                    for (ShadowMath.Quad quad : quads) {
                        float x = (float) (quad.x()[0] - eye.x);
                        float y = (float) (quad.y()[0] - eye.y);
                        float z = (float) (quad.z()[0] - eye.z);
                        // Faces behind the camera are not worth sending to the GPU.
                        if (x * forward.x + y * forward.y + z * forward.z < -1.5f) {
                            continue;
                        }
                        for (int i = 0; i < 4; i++) {
                            buffer.addVertex(pose,
                                            (float) (quad.x()[i] - eye.x),
                                            (float) (quad.y()[i] - eye.y),
                                            (float) (quad.z()[i] - eye.z))
                                    .setColor(0f, 0f, 0f, quad.shade()[i] * strength);
                        }
                    }
                });
    }
}
