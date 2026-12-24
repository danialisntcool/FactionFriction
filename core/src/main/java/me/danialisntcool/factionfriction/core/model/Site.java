package me.danialisntcool.factionfriction.core.model;

public record Site(String world, int x, int y, int z) {
    public ChunkRef chunk() {
        return ChunkRef.ofBlock(world, x, z);
    }
}
