package com.lumencraft;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.List;

/** Fake bloom: soft additive halos drawn over light-emitting blocks. */
public final class GlowRenderer {
    private static final int SEGMENTS = 12;
    /** Ring radius and brightness, from the center outwards. The last ring is fully transparent. */
    private static final float[][] RINGS = {{0f, 1f}, {0.24f, 0.62f}, {0.58f, 0.17f}, {1f, 0f}};
    private static final float[] COS = new float[SEGMENTS + 1];
    private static final float[] SIN = new float[SEGMENTS + 1];

    static {
        for (int i = 0; i <= SEGMENTS; i++) {
            COS[i] = (float) Math.cos(Math.PI * 2 * i / SEGMENTS);
            SIN[i] = (float) Math.sin(Math.PI * 2 * i / SEGMENTS);
        }
    }

    private static List<Light> lights = new ArrayList<>();
    private static Level lastLevel;
    private static int timer;
    /** How much of each halo shows, 0 to 1. Changes gently so halos do not pop. */
    private static final Map<BlockPos, Float> VISIBLE = new HashMap<>();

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
        if (--timer <= 0) {
            timer = 20; // once a second is plenty
            scan(client.level, client.player.blockPosition(), c);
        }
        look(client, c);
    }

    private static void look(Minecraft client, Config c) {
        Vec3 eye = client.gameRenderer.mainCamera().position();
        int max = Math.min(lights.size(), Math.round(c.bloomMaxLights) * 2);
        Set<BlockPos> present = new HashSet<>();
        for (int i = 0; i < max; i++) {
            Light light = lights.get(i);
            present.add(light.block);
            BlockHitResult hit = client.level.clip(new ClipContext(eye, light.pos, ClipContext.Block.VISUAL,
                    ClipContext.Fluid.NONE, CollisionContext.empty()));
            // Reaching the light's own block, or another lamp beside it, counts as seeing it.
            boolean seen = hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(light.block)
                    || client.level.getBlockState(hit.getBlockPos()).getLightEmission() >= 7;
            float now = VISIBLE.getOrDefault(light.block, seen ? 1f : 0f);
            VISIBLE.put(light.block, Math.max(0, Math.min(1, now + (seen ? 0.25f : -0.25f))));
        }
        VISIBLE.keySet().retainAll(present);
    }

    private static void scan(Level level, BlockPos center, Config c) {
        int range = Math.round(c.bloomRange);
        int height = Math.min(range, 12);
        List<Light> found = new ArrayList<>();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int minX = center.getX() - range;
        int maxX = center.getX() + range;
        int minY = Math.max(level.getMinY(), center.getY() - height);
        int maxY = Math.min(level.getMaxY(), center.getY() + height);
        int minZ = center.getZ() - range;
        int maxZ = center.getZ() + range;
        for (int cx = minX >> 4; cx <= maxX >> 4; cx++) {
            for (int cz = minZ >> 4; cz <= maxZ >> 4; cz++) {
                LevelChunk chunk = level.getChunk(cx, cz);
                for (int sy = minY >> 4; sy <= maxY >> 4; sy++) {
                    LevelChunkSection section = chunk.getSection(level.getSectionIndex(sy << 4));
                    // Most sections hold no light at all, so one look at their block list skips them.
                    if (section.hasOnlyAir() || !section.maybeHas(state -> state.getLightEmission() >= 7)) {
                        continue;
                    }
                    for (int x = Math.max(minX, cx << 4); x <= Math.min(maxX, (cx << 4) + 15); x++) {
                        for (int y = Math.max(minY, sy << 4); y <= Math.min(maxY, (sy << 4) + 15); y++) {
                            for (int z = Math.max(minZ, cz << 4); z <= Math.min(maxZ, (cz << 4) + 15); z++) {
                                BlockState state = section.getBlockState(x & 15, y & 15, z & 15);
                                if (state.getLightEmission() >= 7) {
                                    add(level, pos.set(x, y, z), state, center, found);
                                }
                            }
                        }
                    }
                }
            }
        }
        found.sort(Comparator.comparingDouble(Light::distance));
        lights = found;
    }

    private static void add(Level level, BlockPos pos, BlockState state, BlockPos center, List<Light> found) {
        String name = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        // In lava lakes only the surface glows.
        if (name.equals("lava") && !level.getBlockState(pos.above()).isAir()) {
            return;
        }
        VoxelShape shape = state.getShape(level, pos);
        Vec3 local = shape.isEmpty() ? new Vec3(0.5, 0.5, 0.5) : shape.bounds().getCenter();
        Vec3 at = new Vec3(pos.getX() + local.x, pos.getY() + local.y, pos.getZ() + local.z);
        float[] rgb = color(name);
        found.add(new Light(at, rgb[0], rgb[1], rgb[2], state.getLightEmission() / 15f,
                state.isSolidRender(), pos.distSqr(center), pos.immutable()));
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
        Vector3f forward = turn.transform(new Vector3f(0, 0, -1));

        int max = Math.min(lights.size(), Math.round(c.bloomMaxLights));
        // Farthest first, so nearer halos blend on top.
        List<Light> visible = new ArrayList<>(max);
        for (Light light : lights) {
            // Halos behind the camera cost vertices and are never seen.
            double ahead = (light.pos.x - eye.x) * forward.x + (light.pos.y - eye.y) * forward.y
                    + (light.pos.z - eye.z) * forward.z;
            if (ahead > 0 && VISIBLE.getOrDefault(light.block, 0f) > 0) {
                visible.add(light);
                if (visible.size() >= max) {
                    break;
                }
            }
        }
        visible.sort(Comparator.comparingDouble((Light l) -> l.pos.distanceToSqr(eye)).reversed());
        float strength = c.bloomStrength;
        float sizeSetting = c.bloomSize;

        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), GlowLayer.TYPE,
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
                                * (float) Math.min(1.0, length / 3.0) * VISIBLE.getOrDefault(light.block, 0f);
                        float cx = (float) dx * scale;
                        float cy = (float) dy * scale;
                        float cz = (float) dz * scale;

                        for (int ring = 0; ring < RINGS.length - 1; ring++) {
                            float inner = RINGS[ring][0] * size;
                            float outer = RINGS[ring + 1][0] * size;
                            float innerAlpha = alpha * RINGS[ring][1];
                            float outerAlpha = alpha * RINGS[ring + 1][1];
                            for (int i = 0; i < SEGMENTS; i++) {
                                float ax = right.x * COS[i] + up.x * SIN[i];
                                float ay = right.y * COS[i] + up.y * SIN[i];
                                float az = right.z * COS[i] + up.z * SIN[i];
                                float bx = right.x * COS[i + 1] + up.x * SIN[i + 1];
                                float by = right.y * COS[i + 1] + up.y * SIN[i + 1];
                                float bz = right.z * COS[i + 1] + up.z * SIN[i + 1];
                                buffer.addVertex(pose, cx + ax * inner, cy + ay * inner, cz + az * inner)
                                        .setColor(light.r, light.g, light.b, innerAlpha);
                                buffer.addVertex(pose, cx + ax * outer, cy + ay * outer, cz + az * outer)
                                        .setColor(light.r, light.g, light.b, outerAlpha);
                                buffer.addVertex(pose, cx + bx * outer, cy + by * outer, cz + bz * outer)
                                        .setColor(light.r, light.g, light.b, outerAlpha);
                                buffer.addVertex(pose, cx + bx * inner, cy + by * inner, cz + bz * inner)
                                        .setColor(light.r, light.g, light.b, innerAlpha);
                            }
                        }
                    }
                });
    }
}
