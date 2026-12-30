package com.lumencraft;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Shadow geometry and ray tracing, with no Minecraft types so it can be tested alone. */
public final class ShadowMath {
    public interface Blocks {
        boolean solid(int x, int y, int z);
    }

    public interface Sky {
        /** Sky light 0..1 in the open block in front of a face. */
        float light(int x, int y, int z);
    }

    /** A light source: where it shines from and how bright it is (0..1). */
    public record Light(double x, double y, double z, float power) {
    }

    /** Four corners and how dark each one is (0..1). */
    public record Quad(double[] x, double[] y, double[] z, float[] shade) {
    }

    private static final int MAX_QUADS = 2500;
    private static final double[][] JITTER = {
            {0.2, 0.15, 0.2}, {-0.2, 0.15, -0.2}, {0.2, -0.15, -0.2}, {-0.2, -0.15, 0.2}};

    private ShadowMath() {
    }

    /**
     * Builds the shadows of all lights together, a few faces at a time. A spot is only as dark as
     * the share of light that cannot reach it, so one lamp fills in the shadow of another and
     * shadows never stack on top of each other.
     */
    public static final class Builder {
        private final Blocks blocks;
        private final Sky sky;
        private final List<Light> lights;
        private final int radius;
        private final int cells;
        private final float daylight;
        private final List<Quad> quads = new ArrayList<>();
        private final Set<Long> seen = new HashSet<>();
        private final int side;
        private int light;
        private int cube;

        /** @param lights nearest first, so the quad limit only ever drops faraway faces */
        public Builder(Blocks blocks, Sky sky, List<Light> lights, int radius, int cells, float daylight) {
            this.blocks = blocks;
            this.sky = sky;
            this.lights = lights;
            this.radius = radius;
            this.cells = cells;
            this.daylight = daylight;
            this.side = radius * 2 + 1;
        }

        /** Does about {@code budget} units of work. True once everything is built. */
        public boolean step(int budget) {
            while (light < lights.size() && quads.size() < MAX_QUADS) {
                if (budget <= 0) {
                    return false;
                }
                Light l = lights.get(light);
                int x = floor(l.x) - radius + cube / (side * side);
                int y = floor(l.y) - radius + cube / side % side;
                int z = floor(l.z) - radius + cube % side;
                if (++cube >= side * side * side) {
                    cube = 0;
                    light++;
                }
                budget--;
                // Blocks in reach of two lights are only worked out once.
                if (!blocks.solid(x, y, z) || !seen.add(key(x, y, z))) {
                    continue;
                }
                int[] block = {x, y, z};
                for (int axis = 0; axis < 3; axis++) {
                    for (int dir = -1; dir <= 1; dir += 2) {
                        budget -= face(block, axis, dir);
                    }
                }
            }
            return true;
        }

        public List<Quad> quads() {
            return quads;
        }

        /** Adds the shadow on one block face and returns roughly how much work it took. */
        private int face(int[] block, int axis, int dir) {
            int[] front = block.clone();
            front[axis] += dir;
            if (blocks.solid(front[0], front[1], front[2])) {
                return 0; // hidden face
            }
            double plane = block[axis] + (dir > 0 ? 1 : 0);
            List<Light> facing = new ArrayList<>();
            double[] centre = {block[0] + 0.5, block[1] + 0.5, block[2] + 0.5};
            centre[axis] = plane;
            for (Light l : lights) {
                double[] at = {l.x, l.y, l.z};
                double dx = at[0] - centre[0];
                double dy = at[1] - centre[1];
                double dz = at[2] - centre[2];
                if ((at[axis] - plane) * dir > 0 && dx * dx + dy * dy + dz * dz < (radius + 1.0) * (radius + 1.0)) {
                    facing.add(l);
                }
            }
            if (facing.isEmpty()) {
                return 1;
            }

            int u = (axis + 1) % 3;
            int v = (axis + 2) % 3;
            double[][][] points = new double[cells + 1][cells + 1][];
            float[][] shade = new float[cells + 1][cells + 1];
            float open = 1 - 0.7f * daylight * sky.light(front[0], front[1], front[2]);
            float low = 1;
            float high = 0;
            for (int i = 0; i <= cells; i++) {
                for (int j = 0; j <= cells; j++) {
                    double[] p = new double[3];
                    // Lifted a hair off the surface so the shadow does not flicker against it.
                    p[axis] = plane + dir * 0.004;
                    p[u] = block[u] + (double) i / cells;
                    p[v] = block[v] + (double) j / cells;
                    points[i][j] = p;
                    // Start the ray just off the face and just inside its edges.
                    double[] from = p.clone();
                    from[axis] += dir * 0.01;
                    from[u] += (block[u] + 0.5 - from[u]) * 0.04;
                    from[v] += (block[v] + 0.5 - from[v]) * 0.04;
                    shade[i][j] = shadeAt(from, facing) * open;
                    low = Math.min(low, shade[i][j]);
                    high = Math.max(high, shade[i][j]);
                }
            }
            int cost = 4 + facing.size() * 6;
            if (high <= 0.02f) {
                return cost;
            }
            // An evenly shaded face needs one quad, not a grid of them.
            int step = high - low < 0.05f ? cells : 1;
            for (int i = 0; i < cells; i += step) {
                for (int j = 0; j < cells; j += step) {
                    if (shade[i][j] + shade[i + step][j] + shade[i + step][j + step] + shade[i][j + step] <= 0.02f) {
                        continue;
                    }
                    // Wound counter-clockwise as seen from outside the block.
                    int[][] order = dir > 0
                            ? new int[][]{{i, j}, {i + step, j}, {i + step, j + step}, {i, j + step}}
                            : new int[][]{{i, j}, {i, j + step}, {i + step, j + step}, {i + step, j}};
                    double[] x = new double[4];
                    double[] y = new double[4];
                    double[] z = new double[4];
                    float[] dark = new float[4];
                    for (int k = 0; k < 4; k++) {
                        double[] p = points[order[k][0]][order[k][1]];
                        x[k] = p[0];
                        y[k] = p[1];
                        z[k] = p[2];
                        dark[k] = shade[order[k][0]][order[k][1]];
                    }
                    quads.add(new Quad(x, y, z, dark));
                }
            }
            return cost;
        }

        /** The share of nearby light that is blocked from this point, faded out with distance. */
        private float shadeAt(double[] from, List<Light> facing) {
            double total = 0;
            double lost = 0;
            double strongest = 0;
            for (Light l : facing) {
                double dx = from[0] - l.x;
                double dy = from[1] - l.y;
                double dz = from[2] - l.z;
                double falloff = 1 - Math.sqrt(dx * dx + dy * dy + dz * dz) / radius;
                if (falloff <= 0) {
                    continue;
                }
                // Steep, so the nearest lamp decides where the shadow falls.
                double weight = l.power * falloff * falloff * falloff * falloff;
                int hits = 0;
                for (double[] jitter : JITTER) {
                    if (blocked(blocks, from[0], from[1], from[2],
                            l.x + jitter[0], l.y + jitter[1], l.z + jitter[2])) {
                        hits++;
                    }
                }
                total += weight;
                lost += weight * hits / JITTER.length;
                strongest = Math.max(strongest, falloff);
            }
            // The square root keeps a shadow readable even where a second lamp partly fills it.
            return total == 0 ? 0 : (float) (Math.sqrt(lost / total) * Math.min(1, strongest * 2));
        }

        private static long key(int x, int y, int z) {
            return ((x & 0x3FFFFFFL) << 38) | ((z & 0x3FFFFFFL) << 12) | (y & 0xFFFL);
        }
    }

    /** Walks the block grid from A to B; true if a solid block is in the way. */
    static boolean blocked(Blocks blocks, double ax, double ay, double az, double bx, double by, double bz) {
        int x = floor(ax);
        int y = floor(ay);
        int z = floor(az);
        int ex = floor(bx);
        int ey = floor(by);
        int ez = floor(bz);
        double dx = bx - ax;
        double dy = by - ay;
        double dz = bz - az;
        int sx = dx > 0 ? 1 : -1;
        int sy = dy > 0 ? 1 : -1;
        int sz = dz > 0 ? 1 : -1;
        double tx = dx == 0 ? Double.MAX_VALUE : (x + (sx > 0 ? 1 : 0) - ax) / dx;
        double ty = dy == 0 ? Double.MAX_VALUE : (y + (sy > 0 ? 1 : 0) - ay) / dy;
        double tz = dz == 0 ? Double.MAX_VALUE : (z + (sz > 0 ? 1 : 0) - az) / dz;
        for (int step = 0; step < 64; step++) {
            if (x == ex && y == ey && z == ez) {
                return false;
            }
            if (blocks.solid(x, y, z)) {
                return true;
            }
            if (tx <= ty && tx <= tz) {
                if (tx > 1) {
                    return false;
                }
                x += sx;
                tx += sx / dx;
            } else if (ty <= tz) {
                if (ty > 1) {
                    return false;
                }
                y += sy;
                ty += sy / dy;
            } else {
                if (tz > 1) {
                    return false;
                }
                z += sz;
                tz += sz / dz;
            }
        }
        return false;
    }

    private static int floor(double v) {
        return (int) Math.floor(v);
    }
}
