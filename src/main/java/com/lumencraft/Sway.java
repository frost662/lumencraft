package com.lumencraft;

import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.core.registries.BuiltInRegistries;

/** Which blocks move in the wind, and how much each corner of them may move. */
public final class Sway {
    private Sway() {
    }

    /**
     * 0 to 31 for a corner at {@code height} (0 bottom, 1 top) inside its block. Plants stay rooted
     * at the bottom; leaves move as a whole, and only a little, so no gaps open between them.
     */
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
        return Math.round(31 * weight * Math.max(0, Math.min(1, c.wavingStrength)));
    }

    /** Adds the movement to Sodium's block shader. Text is patched at load time, not copied. */
    public static String patchShader(String source) {
        String anchor = "vec3 position = (_vert_position + translation) - u_CameraOffset;";
        if (!source.contains(anchor)) {
            System.err.println("[LumenCraft] Waving foliage is off: this Sodium version has a different shader.");
            return source;
        }
        // Every speed and wave length repeats exactly, so there are no seams between chunks or over time.
        return source.replace(anchor, anchor + """

                    float lumen_sway = float(_material_params >> 3u) / 31.0;
                    if (lumen_sway > 0.0) {
                        float lumen_t = float(u_CurrentTime % 12000) * (6.2831853 / 12000.0);
                        vec3 lumen_p = _vert_position * (6.2831853 / 16.0);
                        float lumen_gust = 0.7 + 0.3 * sin(lumen_t * 2.0 + lumen_p.x + lumen_p.z);
                        position.x += lumen_sway * lumen_gust * (0.11 * sin(lumen_t * 5.0 + lumen_p.x * 3.0 + lumen_p.z * 2.0 + lumen_p.y)
                                + 0.04 * sin(lumen_t * 13.0 + lumen_p.z * 5.0));
                        position.z += lumen_sway * lumen_gust * (0.08 * sin(lumen_t * 4.0 + lumen_p.z * 3.0 + lumen_p.x + lumen_p.y * 2.0)
                                + 0.04 * sin(lumen_t * 11.0 + lumen_p.x * 5.0));
                    }
                """);
    }
}
