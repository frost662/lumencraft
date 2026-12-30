package com.lumencraft;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** Which blocks move in the wind, how much, and which vertices belong to water. */
public final class Sway {
    /** True while Sodium builds water. Chunks are built on several threads, so this is per thread. */
    public static final ThreadLocal<Boolean> FLUID = ThreadLocal.withInitial(() -> false);

    private Sway() {
    }

    /** 0 to 15 for a corner at {@code height} (0 bottom, 1 top) inside its block. */
    public static int amount(BlockState state, float height) {
        Config c = Config.get();
        if (!c.enabled || !c.waving) {
            return 0;
        }
        String name = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        float weight;
        if (name.endsWith("leaves")) {
            weight = 0.35f;
        } else if (state.is(BlockTags.FLOWERS) || state.is(BlockTags.SAPLINGS) || state.is(BlockTags.CROPS)
                || name.endsWith("grass") && !name.equals("grass_block") || name.endsWith("fern")
                || name.equals("dead_bush") || name.equals("sugar_cane") || name.endsWith("bush")) {
            float h = Math.max(0, Math.min(1, height));
            if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
                boolean upper = state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER;
                h = (upper ? 0.5f : 0f) + h * 0.5f;
            }
            weight = h;
        } else {
            return 0;
        }
        return Math.round(15 * weight * Math.max(0, Math.min(1, c.wavingStrength)));
    }

    /**
     * Vertex byte 18 holds: bits 0-2 material (Sodium), bits 3-6 wind amount, bit 7 water.
     * Vertex shader: adds the wind and passes time and water to the fragment shader.
     */
    public static String patchVertex(String source) {
        String anchor = "vec3 position = (_vert_position + translation) - u_CameraOffset;";
        if (!source.contains(anchor) || !source.contains("void main() {")) {
            System.err.println("[LumenCraft] Waving foliage and water shimmer are off: this Sodium version has a different shader.");
            return source;
        }
        String out = source.replace("void main() {", "layout(location = 12) out vec4 v_lumenData;\nlayout(location = 13) out vec3 v_lumenView;\n\nvoid main() {");
        return out.replace(anchor, anchor + """

                    float lumen_water = float((_material_params >> 7u) & 1u);
                    float lumen_angle = float(u_CurrentTime % 12000) * (6.2831853 / 12000.0);
                    v_lumenData = vec4((_vert_position + translation).x, (_vert_position + translation).z, lumen_water, lumen_angle);
                    v_lumenView = -position;

                    float lumen_sway = float((_material_params >> 3u) & 15u) / 15.0;
                    if (lumen_sway > 0.0) {
                        float lumen_t = lumen_angle;
                        vec3 lumen_p = _vert_position * (6.2831853 / 16.0);
                        float lumen_gust = 0.7 + 0.3 * sin(lumen_t * 2.0 + lumen_p.x + lumen_p.z);
                        position.x += lumen_sway * lumen_gust * (0.11 * sin(lumen_t * 5.0 + lumen_p.x * 3.0 + lumen_p.z * 2.0 + lumen_p.y)
                                + 0.04 * sin(lumen_t * 13.0 + lumen_p.z * 5.0));
                        position.z += lumen_sway * lumen_gust * (0.08 * sin(lumen_t * 4.0 + lumen_p.z * 3.0 + lumen_p.x + lumen_p.y * 2.0)
                                + 0.04 * sin(lumen_t * 11.0 + lumen_p.x * 5.0));
                    }
                """);
    }

    /**
     * Water: reflects the sky where the surface is seen at a shallow angle, and slow waves tilt the
     * surface so the reflection moves. Every frequency is a whole number, so the cycle repeats exactly.
     */
    public static String patchFragment(String source) {
        String anchor = "    fragColor = calculateFinalColor(color);";
        if (!source.contains(anchor) || !source.contains("void main() {")) {
            System.err.println("[LumenCraft] Water shimmer is off: this Sodium version has a different shader.");
            return source;
        }
        String water = """
                    if (v_lumenData.z > 0.5) {
                        float t = v_lumenData.w;
                        vec2 p = v_lumenData.xy;
                        float w1 = cos(p.x * 0.9 + p.y * 0.4 + t * 2.0);
                        float w2 = cos(p.y * 1.1 - p.x * 0.5 - t * 3.0);
                        float w3 = cos((p.x + p.y) * 2.3 + t * 5.0);
                        vec2 slope = vec2(0.5 * w1 + 0.25 * w3, 0.5 * w2 - 0.25 * w3) * 0.12;
                        vec3 normal = normalize(vec3(-slope.x, 1.0, -slope.y));
                        vec3 view = normalize(v_lumenView + vec3(0.000001));
                        float facing = max(dot(normal, view), 0.0);
                        // Grazing angles reflect the sky; looking straight down shows the water itself.
                        float fresnel = pow(1.0 - facing, 3.0);
                        vec3 sky = mix(u_FogColor.rgb, vec3(0.78, 0.9, 1.0), 0.6);
                        color.rgb = mix(color.rgb, sky, clamp(fresnel * 0.75, 0.0, 0.75));
                        color.rgb *= 0.94 + 0.1 * facing;
                        color.a = 0.8; // marks water for the reflection pass
                    }
            """;
        String out = source.replace("void main() {", "layout(location = 12) in vec4 v_lumenData;\nlayout(location = 13) in vec3 v_lumenView;\n\nvoid main() {");
        return out.replace(anchor, water + anchor);
    }
}
