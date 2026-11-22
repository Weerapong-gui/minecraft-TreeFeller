package th.park.treefeller;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Finds the logs connected to a cut log (diagonals included), never below it, nearest first. Pure. */
public final class TreeScan {
    private TreeScan() {}

    @FunctionalInterface
    public interface IsLog { boolean at(int x, int y, int z); }

    public static List<int[]> find(int sx, int sy, int sz, int max, IsLog isLog) {
        List<int[]> out = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        queue.add(new int[]{sx, sy, sz});
        seen.add(key(sx, sy, sz));
        while (!queue.isEmpty() && out.size() < max) {
            int[] b = queue.poll();
            out.add(b);
            for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dy == 0 && dz == 0) continue;
                int x = b[0] + dx, y = b[1] + dy, z = b[2] + dz;
                if (y < sy || !seen.add(key(x, y, z)) || !isLog.at(x, y, z)) continue;
                queue.add(new int[]{x, y, z});
            }
        }
        return out;
    }

    private static long key(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFF);
    }
}
