package me.danialisntcool.factionfriction.core.claim;

import me.danialisntcool.factionfriction.core.model.ChunkRef;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;

public final class Rectangles {
    public record Rect(int minX, int minZ, int endX, int endZ) {}

    private record Run(int start, int end) {}

    public static List<Rect> merge(Collection<ChunkRef> land, String world) {
        var sorted = land.stream().filter(chunk -> world.equals(chunk.world()))
            .sorted(Comparator.comparingInt(ChunkRef::z).thenComparingInt(ChunkRef::x)).toList();
        var rectangles = new ArrayList<Rect>();
        var latest = new HashMap<Run, Integer>();
        for (int i = 0; i < sorted.size(); ) {
            ChunkRef first = sorted.get(i++);
            int end = first.x() + 1;
            while (i < sorted.size() && sorted.get(i).z() == first.z() && sorted.get(i).x() == end) {
                i++;
                end++;
            }
            var run = new Run(first.x(), end);
            Integer index = latest.get(run);
            if (index != null && rectangles.get(index).endZ() == first.z()) {
                Rect above = rectangles.get(index);
                rectangles.set(index, new Rect(above.minX(), above.minZ(), above.endX(), first.z() + 1));
            } else {
                latest.put(run, rectangles.size());
                rectangles.add(new Rect(first.x(), first.z(), end, first.z() + 1));
            }
        }
        return rectangles;
    }

    private Rectangles() {}
}
