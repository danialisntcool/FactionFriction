package me.danialisntcool.factionfriction.client;

import me.danialisntcool.factionfriction.core.client.ClientState;
import me.danialisntcool.factionfriction.core.client.FactionCard;
import me.danialisntcool.factionfriction.core.config.Prefs;
import me.danialisntcool.factionfriction.core.net.ToClient;
import me.danialisntcool.factionfriction.mc.Mc;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class Borders {
    public interface Vertex {
        void at(float x, float y, float z, int argb);
    }

    private record Wall(double startX, double startZ, double endX, double endZ, double floor, double rise, int color, float near) {}

    private static final int SIDE = 16;
    private static final int REFRESH_TICKS = 20;
    private static final int REACH_UP = 3;
    private static final int REACH_DOWN = 24;
    private static final double INSET = 0.03;
    private static final float LINE = 0.09f;
    private static final float CREST = 0.22f;
    private static final float EDGE_GLOW = 0.45f;
    private static final float WALL_GLOW = 0.1f;
    private static final float PULSE_SECONDS = 4;
    private static final float BEAM_HEIGHT = 64;
    private static final float BEAM_WIDTH = 0.35f;

    private static final BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();
    private static List<Wall> walls = List.of();
    private static long landRevision = -1;
    private static long place;
    private static int waited;

    static void tick(ClientState state, Minecraft minecraft) {
        if (!state.prefs.borders.get() || !state.connected()) {
            walls = List.of();
            landRevision = -1;
            return;
        }
        long here = (long) (minecraft.player.getBlockX() >> 4) << 32 | (minecraft.player.getBlockZ() >> 4) & 0xFFFFFFFFL;
        if (++waited < REFRESH_TICKS && landRevision == state.land.revision() && here == place) {
            return;
        }
        waited = 0;
        place = here;
        landRevision = state.land.revision();
        walls = build(state, minecraft.level, minecraft.player.getBlockX() >> 4, minecraft.player.getBlockZ() >> 4, minecraft.player.getBlockY());
    }

    public static boolean visible() {
        return !walls.isEmpty();
    }

    static boolean drawing() {
        return visible() || !FactionClient.state().rallies().isEmpty();
    }

    public static List<BlockPos> places() {
        return walls.stream().filter(wall -> wall.rise == 0).map(wall -> BlockPos.containing(wall.startX, wall.floor, wall.startZ)).toList();
    }

    private static List<Wall> build(ClientState state, ClientLevel level, int centerX, int centerZ, int eye) {
        String world = Mc.dimension(level);
        int range = state.prefs.borderRange.get();
        var built = new ArrayList<Wall>();
        for (int dz = -range; dz <= range; dz++) {
            for (int dx = -range; dx <= range; dx++) {
                int x = centerX + dx;
                int z = centerZ + dz;
                UUID owner = state.land.owner(world, x, z);
                FactionCard card = owner == null ? null : state.card(owner);
                if (card == null || dx * dx + dz * dz > (range + 0.5) * (range + 0.5) || level.getChunkSource().getChunk(x, z, false) == null) {
                    continue;
                }
                float near = 1 - (float) Math.sqrt(dx * dx + dz * dz) / (range + 1);
                for (int side = 0; side < 4; side++) {
                    int stepX = side == 0 ? -1 : side == 1 ? 1 : 0;
                    int stepZ = side == 2 ? -1 : side == 3 ? 1 : 0;
                    if (!owner.equals(state.land.owner(world, x + stepX, z + stepZ))) {
                        edge(built, level, x * SIDE, z * SIDE, stepX, stepZ, eye, card.color(), near);
                    }
                }
            }
        }
        return built;
    }

    private static void edge(List<Wall> built, ClientLevel level, int baseX, int baseZ, int stepX, int stepZ, int eye, int color, float near) {
        int start = 0;
        int floor = 0;
        for (int i = 0; i <= SIDE; i++) {
            int next = i == SIDE ? Integer.MIN_VALUE : stepX != 0 ? floor(level, stepX < 0 ? baseX : baseX + SIDE - 1, baseZ + i, eye)
                : floor(level, baseX + i, stepZ < 0 ? baseZ : baseZ + SIDE - 1, eye);
            if (i > 0 && next != floor) {
                boolean last = i == SIDE;
                int low = Math.min(floor, next);
                int rise = last ? 0 : Math.abs(next - floor);
                double post = next > floor ? i - LINE : i + LINE;
                if (stepX != 0) {
                    double x = stepX < 0 ? baseX + INSET : baseX + SIDE - INSET;
                    built.add(new Wall(x, baseZ + start, x, baseZ + i, floor, 0, color, near));
                    if (rise > 0) {
                        built.add(new Wall(x, baseZ + Math.min(i, post), x, baseZ + Math.max(i, post), low, rise, color, near));
                    }
                } else {
                    double z = stepZ < 0 ? baseZ + INSET : baseZ + SIDE - INSET;
                    built.add(new Wall(baseX + start, z, baseX + i, z, floor, 0, color, near));
                    if (rise > 0) {
                        built.add(new Wall(baseX + Math.min(i, post), z, baseX + Math.max(i, post), z, low, rise, color, near));
                    }
                }
                start = i;
            }
            floor = next;
        }
    }

    private static int ground(ClientLevel level, int x, int z) {
        int lowest = Mc.minY(level);
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        while (y > lowest) {
            var state = level.getBlockState(probe.set(x, y - 1, z));
            if (!state.getFluidState().isEmpty() || !state.is(BlockTags.LEAVES) && !state.is(BlockTags.LOGS)
                && !state.getCollisionShape(level, probe).isEmpty()) {
                return y;
            }
            y--;
        }
        return y;
    }

    private static int floor(ClientLevel level, int x, int z, int eye) {
        int surface = ground(level, x, z);
        if (surface <= eye + REACH_UP) {
            return surface;
        }
        boolean open = false;
        for (int y = eye + REACH_UP; y >= eye - REACH_DOWN && y >= Mc.minY(level); y--) {
            var state = level.getBlockState(probe.set(x, y, z));
            boolean solid = !state.getCollisionShape(level, probe).isEmpty();
            if (solid && open) {
                return y + 1;
            }
            open = !solid;
        }
        return surface;
    }

    public static void draw(double cameraX, double cameraY, double cameraZ, Vertex out) {
        Prefs prefs = FactionClient.state().prefs;
        float height = prefs.borderHeight.get() == Prefs.BorderHeight.HALF_BLOCK ? 0.5f : 1;
        float pulse = prefs.motion.get() ? 0.88f + 0.12f * (float) Math.sin(System.currentTimeMillis() % (long) (PULSE_SECONDS * 1000) / 1000.0
            / PULSE_SECONDS * Math.PI * 2) : 1;
        float strength = prefs.borderOpacity.get() / 100f * pulse;
        for (Wall wall : walls) {
            float glow = strength * Math.min(1, wall.near * 2.2f);
            float x0 = (float) (wall.startX - cameraX);
            float z0 = (float) (wall.startZ - cameraZ);
            float x1 = (float) (wall.endX - cameraX);
            float z1 = (float) (wall.endZ - cameraZ);
            float y = (float) (wall.floor - cameraY);
            int edge = tint(bright(wall.color, EDGE_GLOW), Math.min(1, glow * 2));
            if (wall.rise > 0) {
                sheet(out, x0, z0, x1, z1, y, y + (float) wall.rise, edge, edge);
                continue;
            }
            int body = bright(wall.color, WALL_GLOW);
            sheet(out, x0, z0, x1, z1, y, y + LINE, edge, edge);
            sheet(out, x0, z0, x1, z1, y + LINE, y + height, tint(body, glow), tint(body, glow * CREST));
        }
        for (ToClient.Rally rally : FactionClient.state().rallies()) {
            beam(rally, cameraX, cameraY, cameraZ, out);
        }
    }

    private static void beam(ToClient.Rally rally, double cameraX, double cameraY, double cameraZ, Vertex out) {
        float x = (float) (rally.place().x() + 0.5 - cameraX);
        float y = (float) (rally.place().y() - cameraY);
        float z = (float) (rally.place().z() + 0.5 - cameraZ);
        int color = bright(FactionClient.state().own().color(), EDGE_GLOW);
        sheet(out, x - BEAM_WIDTH, z, x + BEAM_WIDTH, z, y, y + BEAM_HEIGHT, tint(color, 0.8f), tint(color, 0));
        sheet(out, x, z - BEAM_WIDTH, x, z + BEAM_WIDTH, y, y + BEAM_HEIGHT, tint(color, 0.8f), tint(color, 0));
    }

    private static int bright(int color, float white) {
        int red = color >> 16 & 255;
        int green = color >> 8 & 255;
        int blue = color & 255;
        float lift = 255f / Math.max(60, Math.max(red, Math.max(green, blue)));
        return channel(red, lift, white) << 16 | channel(green, lift, white) << 8 | channel(blue, lift, white);
    }

    private static int channel(int value, float lift, float white) {
        float lifted = Math.min(255, value * lift);
        return Math.round(lifted + (255 - lifted) * white);
    }

    private static int tint(int color, float alpha) {
        return Math.round(alpha * 255) << 24 | color & 0xFFFFFF;
    }

    private static void sheet(Vertex out, float x0, float z0, float x1, float z1, float low, float high, int bottom, int top) {
        out.at(x0, low, z0, bottom);
        out.at(x1, low, z1, bottom);
        out.at(x1, high, z1, top);
        out.at(x0, high, z0, top);
        out.at(x0, high, z0, top);
        out.at(x1, high, z1, top);
        out.at(x1, low, z1, bottom);
        out.at(x0, low, z0, bottom);
    }

    private Borders() {}
}
