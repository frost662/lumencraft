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
        String out = source.replace("void main() {", "layout(location = 12) out vec4 v_lumenData;\n\nvoid main() {");
        return out.replace(anchor, anchor + """

                    float lumen_water = float((_material_params >> 7u) & 1u);
                    float lumen_angle = float(u_CurrentTime % 12000) * (6.2831853 / 12000.0);
                    v_lumenData = vec4((_vert_position + translation).x, (_vert_position + translation).z, lumen_water, lumen_angle);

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

    /** Ripples and glints on water. Every frequency is a whole number, so the cycle repeats exactly. */
    public static String patchFragment(String source) {
        String anchor = "    fragColor = calculateFinalColor(color);";
        if (!source.contains(anchor) || !source.contains("void main() {")) {
            System.err.println("[LumenCraft] Water shimmer is off: this Sodium version has a different shader.");
            return source;
        }
        String shimmer = """
                    if (v_lumenData.z > 0.5) {
                        float t = v_lumenData.w;
                        vec2 p = v_lumenData.xy;
                        // Two long, slow waves. Their overlap makes soft streaks, not dots.
                        float wave1 = sin(p.x * 0.9 + t * 2.0 + sin(p.y * 0.7 - t * 3.0) * 1.5);
                        float wave2 = sin(p.y * 1.3 - t * 3.0 + sin(p.x * 0.5 + t * 2.0) * 1.2);
                        float streak = pow(max(0.0, 0.5 + 0.5 * wave1 * wave2), 14.0);
                        color.rgb *= 1.0 + 0.05 * wave1 * wave2;
                        color.rgb += vec3(0.85, 0.93, 1.0) * streak * 0.2;
                    }
            """;
        String out = source.replace("void main() {", "layout(location = 12) in vec4 v_lumenData;\n\nvoid main() {");
        return out.replace(anchor, shimmer + anchor);
    }
}
