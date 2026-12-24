package me.danialisntcool.factionfriction.core.client;

import me.danialisntcool.factionfriction.core.model.ChunkRef;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

public final class Terrain {
    public static final String TEXTURE = "terrain";
    public static final int TILE = 16;
    public static final int COLUMNS = 64;
    private static final int PIXELS = TILE * COLUMNS;
    private static final int CACHE = 6144;
    private static final long BUDGET = 1_500_000L;
    private static final int WANDER = 7;

    private final ClientPort port;
    private final Map<Long, int[]> known = new LinkedHashMap<>(256, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, int[]> eldest) {
            return size() > CACHE;
        }
    };
    private final long[] slots = new long[COLUMNS * COLUMNS];
    private final long[] refreshAt = new long[COLUMNS * COLUMNS];
    private final int[] order = java.util.stream.IntStream.range(0, COLUMNS * COLUMNS).boxed()
        .sorted(java.util.Comparator.comparingInt(Terrain::distance)).mapToInt(Integer::intValue).toArray();
    private final int[] sample = new int[TILE * TILE];
    private String world = "";
    private boolean ready;
    private int cursor;
    private long focus = Long.MIN_VALUE;
    private int step;

    Terrain(ClientPort port) {
        this.port = port;
    }

    private static int distance(int slot) {
        int dx = slot % COLUMNS - COLUMNS / 2;
        int dz = slot / COLUMNS - COLUMNS / 2;
        return dx * dx + dz * dz;
    }

    void clear() {
        known.clear();
        world = "";
        if (ready) {
            port.dropTexture(TEXTURE);
            ready = false;
        }
    }

    private void enter(String current) {
        if (!current.equals(world)) {
            known.clear();
            world = current;
            reset();
        }
    }

    private void reset() {
        Arrays.fill(slots, Long.MIN_VALUE);
        Arrays.fill(refreshAt, 0);
        focus = Long.MIN_VALUE;
        if (ready) {
            port.texture(TEXTURE, PIXELS, PIXELS, new int[PIXELS * PIXELS]);
        }
    }

    void wander() {
        enter(port.world());
        int side = WANDER * 2 + 1;
        step = (step + 1) % (side * side);
        int x = ((int) Math.floor(port.playerX()) >> 4) + step % side - WANDER;
        int z = ((int) Math.floor(port.playerZ()) >> 4) + step / side - WANDER;
        if (!known.containsKey(ChunkRef.pack(x, z)) && port.sample(x, z, sample)) {
            known.put(ChunkRef.pack(x, z), sample.clone());
        }
    }

    public void prepare(String shown, int centerX, int centerZ) {
        if (!ready) {
            ready = true;
            enter(port.world());
            reset();
        }
        enter(port.world());
        if (!shown.equals(world)) {
            return;
        }
        long now = System.currentTimeMillis();
        long deadline = System.nanoTime() + BUDGET;
        int left = centerX - COLUMNS / 2;
        int top = centerZ - COLUMNS / 2;
        if (focus != ChunkRef.pack(centerX, centerZ)) {
            focus = ChunkRef.pack(centerX, centerZ);
            cursor = 0;
        }
        for (int visited = 0; visited < slots.length; visited++) {
            int offset = order[cursor];
            cursor = (cursor + 1) % slots.length;
            int x = left + offset % COLUMNS;
            int z = top + offset / COLUMNS;
            int slot = Math.floorMod(z, COLUMNS) * COLUMNS + Math.floorMod(x, COLUMNS);
            long key = ChunkRef.pack(x, z);
            boolean moved = slots[slot] != key;
            if (!moved && now < refreshAt[slot]) {
                continue;
            }
            boolean fresh = port.sample(x, z, sample);
            int[] tile = fresh ? sample.clone() : known.get(key);
            if (fresh) {
                known.put(key, tile);
            }
            if (moved || fresh) {
                slots[slot] = key;
                upload(slot, tile);
            }
            refreshAt[slot] = now + (fresh ? 10_000 : 1500);
            if (System.nanoTime() > deadline) {
                return;
            }
        }
    }

    private void upload(int slot, int[] tile) {
        port.texturePart(TEXTURE, slot % COLUMNS * TILE, slot / COLUMNS * TILE, TILE, TILE, tile == null ? new int[TILE * TILE] : tile);
    }
}
