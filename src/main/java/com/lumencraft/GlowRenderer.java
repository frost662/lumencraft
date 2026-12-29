package com.lumencraft;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Fake bloom: soft additive halos drawn over light-emitting blocks. */
public final class GlowRenderer {
    private static final int SEGMENTS = 14;
    /** Ring radius and brightness, from the center outwards. The last ring is fully transparent. */
    private static final float[][] RINGS = {{0f, 1f}, {0.2f, 0.72f}, {0.45f, 0.32f}, {0.7f, 0.1f}, {1f, 0f}};

    private static List<Light> lights = new ArrayList<>();
    private static Level lastLevel;
    private static int timer;

    private record Light(Vec3 pos, float r, float g, float b, float level, boolean solid, double distance,
                         BlockPos block) {
    }

    private GlowRenderer() {
    }

    public static void tick(Minecraft client) {
        Config c = Config.get();
        if (client.level != lastLevel) {
            lastLevel = client.level;
            lights = new ArrayList<>();
            timer = 0;
        }
        if (client.level == null || client.player == null || !c.enabled
                || (c.bloomStrength <= 0 && c.lightShadows <= 0)) {
            lights = new ArrayList<>();
            return;
        }
        if (--timer > 0) {
            return;
        }
        timer = 10; // rescan twice a second to stay light on weak PCs
        scan(client.level, client.player.blockPosition(), c);
    }

    private static void scan(Level level, BlockPos center, Config c) {
        int range = Math.round(c.bloomRange);
        int height = Math.min(range, 12);
        List<Light> found = new ArrayList<>();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = -range; x <= range; x++) {
            for (int y = -height; y <= height; y++) {
                for (int z = -range; z <= range; z++) {
                    pos.set(center.getX() + x, center.getY() + y, center.getZ() + z);
                    BlockState state = level.getBlockState(pos);
                    int emission = state.getLightEmission();
                    if (emission < 7) {
                        continue;
                    }
                    String name = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
                    // In lava lakes only the surface glows.
                    if (name.equals("lava") && !level.getBlockState(pos.above()).isAir()) {
                        continue;
                    }
                    VoxelShape shape = state.getShape(level, pos);
                    Vec3 local = shape.isEmpty() ? new Vec3(0.5, 0.5, 0.5) : shape.bounds().getCenter();
                    Vec3 at = new Vec3(pos.getX() + local.x, pos.getY() + local.y, pos.getZ() + local.z);
                    float[] rgb = color(name);
                    found.add(new Light(at, rgb[0], rgb[1], rgb[2], emission / 15f,
                            state.isSolidRender(), x * x + y * y + z * z, pos.immutable()));
                }
            }
        }
        found.sort(Comparator.comparingDouble(Light::distance));
        lights = found;
    }

    /** Positions of the closest light blocks, for casting shadows. */
    static List<BlockPos> nearestLights(int count) {
        List<BlockPos> result = new ArrayList<>();
        for (int i = 0; i < Math.min(count, lights.size()); i++) {
            result.add(lights.get(i).block);
        }
        return result;
    }

    private static float[] color(String name) {
        if (name.contains("soul") || name.equals("sea_lantern") || name.equals("beacon") || name.equals("conduit")) {
            return new float[]{0.35f, 0.8f, 1.0f};
        }
        if (name.contains("redstone")) {
            return new float[]{1.0f, 0.2f, 0.1f};
        }
        if (name.contains("portal") || name.contains("amethyst") || name.equals("crying_obsidian")) {
            return new float[]{0.7f, 0.3f, 1.0f};
        }
        if (name.contains("copper")) {
            return new float[]{0.45f, 1.0f, 0.55f};
        }
        if (name.equals("end_rod")) {
            return new float[]{0.95f, 0.92f, 1.0f};
        }
        if (name.equals("lava") || name.equals("magma_block") || name.contains("fire")) {
            return new float[]{1.0f, 0.45f, 0.1f};
        }
        return new float[]{1.0f, 0.72f, 0.35f};
    }

    public static void submit(LevelSubmitContext context) {
        Config c = Config.get();
        if (!c.enabled || c.bloomStrength <= 0 || lights.isEmpty()) {
            return;
        }
        var camera = context.levelState().cameraRenderState;
        Vec3 eye = camera.pos;
        Quaternionf turn = camera.orientation;
        Vector3f right = turn.transform(new Vector3f(1, 0, 0));
        Vector3f up = turn.transform(new Vector3f(0, 1, 0));

        int max = Math.min(lights.size(), Math.round(c.bloomMaxLights));
        // Farthest first, so nearer halos blend on top.
        List<Light> visible = new ArrayList<>(lights.subList(0, max));
        visible.sort(Comparator.comparingDouble((Light l) -> l.pos.distanceToSqr(eye)).reversed());
        float strength = c.bloomStrength;
        float sizeSetting = c.bloomSize;

        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.lightning(),
                (pose, buffer) -> {
                    for (Light light : visible) {
                        double dx = light.pos.x - eye.x;
                        double dy = light.pos.y - eye.y;
                        double dz = light.pos.z - eye.z;
                        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
                        if (length < 0.5) {
                            continue;
                        }
                        // Pull the halo toward the camera so the light's own block does not hide it.
                        double pull = Math.min(light.solid ? 0.95 : 0.3, length - 0.3);
                        float scale = (float) ((length - pull) / length);
                        float size = (0.5f + 0.7f * light.level) * sizeSetting * scale;
                        float alpha = Math.min(1f, 0.3f * strength * light.level)
                                * (float) Math.min(1.0, length / 3.0);
                        float cx = (float) dx * scale;
                        float cy = (float) dy * scale;
                        float cz = (float) dz * scale;

                        for (int ring = 0; ring < RINGS.length - 1; ring++) {
                            for (int s = 0; s < SEGMENTS; s++) {
                                double a0 = Math.PI * 2 * s / SEGMENTS;
                                double a1 = Math.PI * 2 * (s + 1) / SEGMENTS;
                                float[][] corners = {
                                        {ring, (float) a0}, {ring + 1, (float) a0},
                                        {ring + 1, (float) a1}, {ring, (float) a1}};
                                for (float[] corner : corners) {
                                    float[] r = RINGS[(int) corner[0]];
                                    float u = (float) Math.cos(corner[1]) * r[0] * size;
                                    float v = (float) Math.sin(corner[1]) * r[0] * size;
                                    buffer.addVertex(pose,
                                                    cx + right.x * u + up.x * v,
                                                    cy + right.y * u + up.y * v,
                                                    cz + right.z * u + up.z * v)
                                            .setColor(light.r, light.g, light.b, alpha * r[1]);
                                }
                            }
                        }
                    }
                });
    }
}
