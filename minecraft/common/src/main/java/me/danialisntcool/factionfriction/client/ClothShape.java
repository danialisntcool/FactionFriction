package me.danialisntcool.factionfriction.client;

import me.danialisntcool.factionfriction.block.FlagBlock;

public final class ClothShape {
    public interface Vertex {
        void put(float x, float y, float z, float u, float v, float nx, float ny, float nz);
    }

    private static final int STRIPS = 16;
    private static final float SIDE = 1.75f;
    private static final float TOP = FlagBlock.HEIGHT - 0.2f;
    private static final float HOIST = 0.0625f;

    private static float depth(float reach, float time) {
        return (float) (Math.sin(time * 3.1f - reach * 5.5f) * 0.16 + Math.sin(time * 1.7f - reach * 2.3f) * 0.07) * reach;
    }

    private static float sag(float reach, float time) {
        return (float) (Math.sin(time * 1.3f - reach * 3) * 0.02 - 0.05 * reach) * reach;
    }

    public static void wave(float seconds, int seed, Vertex out) {
        float time = seconds + (seed & 63) * 0.4f;
        for (int i = 0; i < STRIPS; i++) {
            float u0 = i / (float) STRIPS;
            float u1 = (i + 1) / (float) STRIPS;
            float z0 = depth(u0, time);
            float z1 = depth(u1, time);
            float y0 = TOP + sag(u0, time);
            float y1 = TOP + sag(u1, time);
            float x0 = HOIST + u0 * SIDE;
            float x1 = HOIST + u1 * SIDE;
            float slope = (z1 - z0) / (x1 - x0);
            float length = (float) Math.sqrt(1 + slope * slope);
            float nx = -slope / length;
            float nz = 1 / length;
            out.put(x0, y0, z0, u0, 0, nx, 0, nz);
            out.put(x0, y0 - SIDE, z0, u0, 1, nx, 0, nz);
            out.put(x1, y1 - SIDE, z1, u1, 1, nx, 0, nz);
            out.put(x1, y1, z1, u1, 0, nx, 0, nz);
        }
    }

    private ClothShape() {}
}
