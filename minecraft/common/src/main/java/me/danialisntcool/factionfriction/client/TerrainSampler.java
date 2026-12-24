package me.danialisntcool.factionfriction.client;

import me.danialisntcool.factionfriction.mc.Mc;
import me.danialisntcool.factionfriction.mc.McClient;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;

final class TerrainSampler {
    private static final int SIDE = 16;
    private static final int DEPTH_LIMIT = 8;
    private static final int CAVE_REACH = 48;

    private final int[] colors = new int[SIDE * SIDE];
    private final int[] heights = new int[SIDE * SIDE];
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

    boolean sample(ClientLevel level, int playerY, int chunkX, int chunkZ, int[] argb) {
        LevelChunk chunk = level.getChunkSource().getChunk(chunkX, chunkZ, false);
        if (chunk == null || chunk.isEmpty()) {
            return false;
        }
        boolean roofed = level.dimensionType().hasCeiling();
        int floor = Mc.minY(level);
        for (int i = 0; i < colors.length; i++) {
            int x = i & 15;
            int z = i >> 4;
            int y = roofed ? cave(chunk, x, z, playerY, floor) : chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
            pos.set((chunkX << 4) + x, y, (chunkZ << 4) + z);
            BlockState state = chunk.getBlockState(pos);
            MapColor color = state.getMapColor(level, pos);
            while (color == MapColor.NONE && pos.getY() > floor) {
                state = chunk.getBlockState(pos.move(0, -1, 0));
                color = state.getMapColor(level, pos);
            }
            heights[i] = pos.getY();
            if (state.getFluidState().is(FluidTags.WATER)) {
                int tint = McClient.waterColor(level, pos);
                int depth = 0;
                while (depth < DEPTH_LIMIT && chunk.getFluidState(pos.move(0, -1, 0)).is(FluidTags.WATER)) {
                    depth++;
                }
                colors[i] = scale(tint, 240 - depth * 9);
            } else if (color == MapColor.GRASS) {
                colors[i] = McClient.grassColor(level, pos);
            } else if (state.is(BlockTags.LEAVES)) {
                colors[i] = scale(McClient.leafColor(level, pos), 190);
            } else {
                colors[i] = color == MapColor.NONE ? 0x26262B : color.col;
            }
        }
        for (int i = 0; i < colors.length; i++) {
            int rise = heights[i] - heights[i < SIDE ? i : i - SIDE];
            int side = heights[i] - heights[(i & 15) == 0 ? i : i - 1];
            argb[i] = 0xFF000000 | scale(colors[i], 230 + Math.max(-60, Math.min(46, rise * 22 + side * 11)));
        }
        return true;
    }

    private int cave(LevelChunk chunk, int x, int z, int playerY, int floor) {
        int y = playerY + 6;
        int lowest = Math.max(floor, playerY - CAVE_REACH);
        pos.set(x, y, z);
        while (y > lowest && !chunk.getBlockState(pos).isAir()) {
            pos.setY(--y);
        }
        while (y > lowest && chunk.getBlockState(pos).isAir()) {
            pos.setY(--y);
        }
        return y;
    }

    private static int scale(int color, int light) {
        int r = Math.min(255, (color >> 16 & 255) * light >> 8);
        int g = Math.min(255, (color >> 8 & 255) * light >> 8);
        int b = Math.min(255, (color & 255) * light >> 8);
        return r << 16 | g << 8 | b;
    }
}
