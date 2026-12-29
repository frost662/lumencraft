package com.lumencraft;

import java.util.ArrayList;
import java.util.List;

/** Shadow geometry and ray tracing, with no Minecraft types so it can be tested alone. */
public final class ShadowMath {
    public interface Blocks {
        boolean solid(int x, int y, int z);
    }

    public interface Sky {
        /** Sky light 0..1 in the open block in front of a face. */
        float light(int x, int y, int z);
    }

    /** Four corners and how dark each one is (0..1). */
    public record Quad(double[] x, double[] y, double[] z, float[] shade) {
    }

    private static final int MAX_QUADS = 1500;
    private static final double[][] JITTER = {
            {0.12, 0.1, 0.12}, {-0.12, 0.1, -0.12}, {0.12, -0.1, -0.12}, {-0.12, -0.1, 0.12}};

    private ShadowMath() {
    }

    public static List<Quad> build(Blocks blocks, Sky sky, double lx, double ly, double lz,
                                   int radius, int cells, float daylight) {
        List<Quad> quads = new ArrayList<>();
        int cx = floor(lx);
        int cy = floor(ly);
        int cz = floor(lz);
        // Nearest shells first, so the quad limit only ever drops faraway faces.
        for (int shell = 1; shell <= radius; shell++) {
            for (int x = -shell; x <= shell; x++) {
                for (int y = -shell; y <= shell; y++) {
                    for (int z = -shell; z <= shell; z++) {
                        if (Math.max(Math.abs(x), Math.max(Math.abs(y), Math.abs(z))) != shell
                                || !blocks.solid(cx + x, cy + y, cz + z)) {
                            continue;
                        }
                        for (int axis = 0; axis < 3; axis++) {
                            for (int side = -1; side <= 1; side += 2) {
                                face(quads, blocks, sky, new int[]{cx + x, cy + y, cz + z}, axis, side,
                                        new double[]{lx, ly, lz}, radius, cells, daylight);
                                if (quads.size() >= MAX_QUADS) {
                                    return quads;
                                }
                            }
                        }
                    }
                }
            }
        }
        return quads;
    }

    private static void face(List<Quad> out, Blocks blocks, Sky sky, int[] block, int axis, int side,
                             double[] light, int radius, int cells, float daylight) {
        int[] front = block.clone();
        front[axis] += side;
        if (blocks.solid(front[0], front[1], front[2])) {
            return; // hidden face
        }
        double plane = block[axis] + (side > 0 ? 1 : 0);
        if ((light[axis] - plane) * side <= 0) {
            return; // faces away from the light
        }
        int u = (axis + 1) % 3;
        int v = (axis + 2) % 3;
        double[][][] points = new double[cells + 1][cells + 1][];
        float[][] shade = new float[cells + 1][cells + 1];
        float open = 1 - 0.6f * daylight * sky.light(front[0], front[1], front[2]);
        boolean any = false;
        for (int i = 0; i <= cells; i++) {
            for (int j = 0; j <= cells; j++) {
                double[] p = new double[3];
                // Lifted a hair off the surface so the shadow does not flicker against it.
                p[axis] = plane + side * 0.004;
                p[u] = block[u] + (double) i / cells;
                p[v] = block[v] + (double) j / cells;
                points[i][j] = p;

                double dx = p[0] - light[0];
                double dy = p[1] - light[1];
                double dz = p[2] - light[2];
                double falloff = 1 - Math.sqrt(dx * dx + dy * dy + dz * dz) / radius;
                if (falloff <= 0) {
                    continue;
                }
                // Start the ray just off the face and just inside its edges.
                double[] from = p.clone();
                from[axis] += side * 0.01;
                from[u] += (block[u] + 0.5 - from[u]) * 0.02;
                from[v] += (block[v] + 0.5 - from[v]) * 0.02;
                int hits = 0;
                for (double[] jitter : JITTER) {
                    if (blocked(blocks, from[0], from[1], from[2],
                            light[0] + jitter[0], light[1] + jitter[1], light[2] + jitter[2])) {
                        hits++;
                    }
                }
                shade[i][j] = (float) (hits / 4.0 * Math.min(1, falloff * 2.2)) * open;
                any |= shade[i][j] > 0.02f;
            }
        }
        if (!any) {
            return;
        }
        // An evenly shaded face needs one quad, not a grid of them.
        float low = shade[0][0];
        float high = shade[0][0];
        for (float[] row : shade) {
            for (float value : row) {
                low = Math.min(low, value);
                high = Math.max(high, value);
            }
        }
        int step = high - low < 0.04f ? cells : 1;
        for (int i = 0; i < cells; i += step) {
            for (int j = 0; j < cells; j += step) {
                if (shade[i][j] + shade[i + step][j] + shade[i + step][j + step] + shade[i][j + step] <= 0.02f) {
                    continue;
                }
                // Wound counter-clockwise as seen from outside the block.
                int[][] order = side > 0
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
                out.add(new Quad(x, y, z, dark));
            }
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
