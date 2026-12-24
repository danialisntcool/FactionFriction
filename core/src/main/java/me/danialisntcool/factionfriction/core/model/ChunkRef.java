package me.danialisntcool.factionfriction.core.model;

public record ChunkRef(String world, int x, int z) {
    public static final int REGION_SHIFT = 5;

    public static ChunkRef ofBlock(String world, int blockX, int blockZ) {
        return new ChunkRef(world, blockX >> 4, blockZ >> 4);
    }

    public static long pack(int x, int z) {
        return (x & 0xFFFFFFFFL) | (z & 0xFFFFFFFFL) << 32;
    }

    public static int unpackX(long packed) {
        return (int) packed;
    }

    public static int unpackZ(long packed) {
        return (int) (packed >>> 32);
    }

    public long packed() {
        return pack(x, z);
    }

    public ChunkRef offset(int dx, int dz) {
        return new ChunkRef(world, x + dx, z + dz);
    }

    public boolean within(ChunkRef center, int radius) {
        return world.equals(center.world) && Math.abs((long) x - center.x) <= radius && Math.abs((long) z - center.z) <= radius;
    }

    public int centerX() {
        return (x << 4) + 8;
    }

    public int centerZ() {
        return (z << 4) + 8;
    }
}
