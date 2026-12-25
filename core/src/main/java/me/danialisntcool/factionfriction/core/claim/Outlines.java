package me.danialisntcool.factionfriction.core.claim;

import me.danialisntcool.factionfriction.core.model.ChunkRef;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class Outlines {
    public record Corner(int x, int z) {}

    public record Plot(List<Corner> edge, List<List<Corner>> holes) {}

    public static List<Plot> trace(Collection<ChunkRef> land, String world) {
        var left = new HashSet<Corner>();
        for (ChunkRef chunk : land) {
            if (world.equals(chunk.world())) {
                left.add(new Corner(chunk.x(), chunk.z()));
            }
        }
        var plots = new ArrayList<Plot>();
        while (!left.isEmpty()) {
            plots.add(plot(piece(left)));
        }
        return plots;
    }

    private static Set<Corner> piece(Set<Corner> left) {
        var piece = new HashSet<Corner>();
        var open = new ArrayDeque<Corner>();
        Corner first = left.iterator().next();
        left.remove(first);
        open.add(first);
        while (!open.isEmpty()) {
            Corner cell = open.poll();
            piece.add(cell);
            for (Corner next : List.of(new Corner(cell.x + 1, cell.z), new Corner(cell.x - 1, cell.z),
                new Corner(cell.x, cell.z + 1), new Corner(cell.x, cell.z - 1))) {
                if (left.remove(next)) {
                    open.add(next);
                }
            }
        }
        return piece;
    }

    private static Plot plot(Set<Corner> piece) {
        Map<Corner, List<Corner>> sides = new HashMap<>();
        for (Corner cell : piece) {
            int x = cell.x;
            int z = cell.z;
            side(sides, piece, x, z - 1, new Corner(x, z), new Corner(x + 1, z));
            side(sides, piece, x + 1, z, new Corner(x + 1, z), new Corner(x + 1, z + 1));
            side(sides, piece, x, z + 1, new Corner(x + 1, z + 1), new Corner(x, z + 1));
            side(sides, piece, x - 1, z, new Corner(x, z + 1), new Corner(x, z));
        }
        var loops = new ArrayList<List<Corner>>();
        while (!sides.isEmpty()) {
            loops.add(loop(sides));
        }
        int outer = 0;
        for (int i = 1; i < loops.size(); i++) {
            if (Math.abs(area(loops.get(i))) > Math.abs(area(loops.get(outer)))) {
                outer = i;
            }
        }
        List<Corner> edge = loops.remove(outer);
        return new Plot(edge, List.copyOf(loops));
    }

    private static void side(Map<Corner, List<Corner>> sides, Set<Corner> piece, int x, int z, Corner from, Corner to) {
        if (!piece.contains(new Corner(x, z))) {
            sides.computeIfAbsent(from, corner -> new ArrayList<>(2)).add(to);
        }
    }

    private static Corner take(Map<Corner, List<Corner>> sides, Corner from, int stepX, int stepZ) {
        List<Corner> ways = sides.get(from);
        Corner next = ways.get(0);
        for (Corner way : ways) {
            if (way.x - from.x == -stepZ && way.z - from.z == stepX) {
                next = way;
            }
        }
        ways.remove(next);
        if (ways.isEmpty()) {
            sides.remove(from);
        }
        return next;
    }

    private static List<Corner> loop(Map<Corner, List<Corner>> sides) {
        Corner start = sides.keySet().iterator().next();
        var walked = new ArrayList<Corner>();
        Corner at = start;
        int stepX = 0;
        int stepZ = 0;
        do {
            Corner next = take(sides, at, stepX, stepZ);
            walked.add(at);
            stepX = next.x - at.x;
            stepZ = next.z - at.z;
            at = next;
        } while (!at.equals(start));
        var corners = new ArrayList<Corner>();
        for (int i = 0; i < walked.size(); i++) {
            Corner before = walked.get((i + walked.size() - 1) % walked.size());
            Corner after = walked.get((i + 1) % walked.size());
            if (before.x != after.x && before.z != after.z) {
                corners.add(walked.get(i));
            }
        }
        return List.copyOf(corners);
    }

    private static long area(List<Corner> loop) {
        long twice = 0;
        for (int i = 0; i < loop.size(); i++) {
            Corner from = loop.get(i);
            Corner to = loop.get((i + 1) % loop.size());
            twice += (long) from.x * to.z - (long) to.x * from.z;
        }
        return twice;
    }

    private Outlines() {}
}
