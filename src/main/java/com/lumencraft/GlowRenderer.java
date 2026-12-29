package com.lumencraft;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Matrix4f;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.registry.Registry;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Fake bloom: soft additive sprites drawn over light-emitting blocks. */
public final class GlowRenderer {
    private static final Identifier TEXTURE = new Identifier(LumenCraft.ID, "textures/glow.png");
    private static List<Light> lights = new ArrayList<>();
    private static World lastWorld;
    private static int timer;

    private record Light(Vec3d pos, float r, float g, float b, float level, boolean solid, double distance,
                         BlockPos block) {
    }

    private GlowRenderer() {
    }

    public static void tick(MinecraftClient client) {
        Config c = Config.get();
        if (client.world != lastWorld) {
            lastWorld = client.world;
            lights = new ArrayList<>();
            timer = 0;
        }
        if (client.world == null || client.player == null || !c.enabled
                || (c.bloomStrength <= 0 && c.lightShadows <= 0)) {
            lights = new ArrayList<>();
            return;
        }
        if (--timer > 0) {
            return;
        }
        timer = 10; // rescan twice a second to stay light on weak PCs
        scan(client.world, client.player.getBlockPos(), c);
    }

    private static void scan(World world, BlockPos center, Config c) {
        int range = Math.round(c.bloomRange);
        int height = Math.min(range, 12);
        List<Light> found = new ArrayList<>();
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int x = -range; x <= range; x++) {
            for (int y = -height; y <= height; y++) {
                for (int z = -range; z <= range; z++) {
                    pos.set(center.getX() + x, center.getY() + y, center.getZ() + z);
                    BlockState state = world.getBlockState(pos);
                    int level = state.getLuminance();
                    if (level < 7) {
                        continue;
                    }
                    String name = Registry.BLOCK.getId(state.getBlock()).getPath();
                    // In lava lakes only the surface glows.
                    if (name.equals("lava") && !world.getBlockState(pos.up()).isAir()) {
                        continue;
                    }
                    VoxelShape shape = state.getOutlineShape(world, pos);
                    Vec3d local = shape.isEmpty() ? new Vec3d(0.5, 0.5, 0.5) : shape.getBoundingBox().getCenter();
                    Vec3d at = new Vec3d(pos.getX() + local.x, pos.getY() + local.y, pos.getZ() + local.z);
                    float[] rgb = color(name);
                    found.add(new Light(at, rgb[0], rgb[1], rgb[2], level / 15f,
                            state.isOpaque(), x * x + y * y + z * z, pos.toImmutable()));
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
        if (name.equals("end_rod")) {
            return new float[]{0.95f, 0.92f, 1.0f};
        }
        if (name.equals("lava") || name.equals("magma_block") || name.contains("fire")) {
            return new float[]{1.0f, 0.45f, 0.1f};
        }
        return new float[]{1.0f, 0.72f, 0.35f};
    }

    public static void render(WorldRenderContext context) {
        Config c = Config.get();
        if (!c.enabled || c.bloomStrength <= 0 || lights.isEmpty()) {
            return;
        }
        Camera camera = context.camera();
        Vec3d eye = camera.getPos();
        MatrixStack matrices = context.matrixStack();

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SrcFactor.ONE, GlStateManager.DstFactor.ONE);
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorTexShader);
        RenderSystem.setShaderTexture(0, TEXTURE);
        RenderSystem.setShaderColor(1, 1, 1, 1);

        BufferBuilder buffer = Tessellator.getInstance().getBuffer();
        buffer.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR_TEXTURE);

        int max = Math.min(lights.size(), Math.round(c.bloomMaxLights));
        for (Light light : lights.subList(0, max)) {
            double dx = light.pos.x - eye.x;
            double dy = light.pos.y - eye.y;
            double dz = light.pos.z - eye.z;
            double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (length < 0.5) {
                continue;
            }
            // Pull the sprite toward the camera so the light's own block does not hide it.
            double pull = Math.min(light.solid ? 0.95 : 0.3, length - 0.3);
            double scale = (length - pull) / length;
            float size = (float) (0.5 + 0.7 * light.level) * c.bloomSize * (float) scale;
            float alpha = Math.min(1f, 0.3f * c.bloomStrength * light.level);
            // Fade out up close so it does not wash out the screen.
            alpha *= (float) Math.min(1.0, length / 3.0);

            // Additive with the color scaled down, so the edge fades smoothly to nothing.
            float r = light.r * alpha;
            float g = light.g * alpha;
            float b = light.b * alpha;

            matrices.push();
            matrices.translate(dx * scale, dy * scale, dz * scale);
            matrices.multiply(camera.getRotation());
            Matrix4f m = matrices.peek().getPositionMatrix();
            buffer.vertex(m, -size, -size, 0).color(r, g, b, 1f).texture(0, 0).next();
            buffer.vertex(m, -size, size, 0).color(r, g, b, 1f).texture(0, 1).next();
            buffer.vertex(m, size, size, 0).color(r, g, b, 1f).texture(1, 1).next();
            buffer.vertex(m, size, -size, 0).color(r, g, b, 1f).texture(1, 0).next();
            matrices.pop();
        }

        buffer.end();
        BufferRenderer.draw(buffer);

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }
}
