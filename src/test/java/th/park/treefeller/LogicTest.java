package th.park.treefeller;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class LogicTest {
    // ---- charge ----
    @Test void fiveTapsFill() {
        Charge c = new Charge(5, 15);
        for (int i = 0; i < 4; i++) assertFalse(c.tap(i * 3));
        assertTrue(c.tap(12));
    }
    @Test void decaysWhenIdle() {
        Charge c = new Charge(5, 15);
        c.tap(0); c.tap(2); c.tap(4);
        assertEquals(3, c.level(4));
        assertEquals(2, c.level(19));
        assertEquals(0, c.level(100));
    }
    @Test void slowTapsNeverFill() {
        Charge c = new Charge(5, 15);
        boolean full = false;
        for (int i = 0; i < 20; i++) full |= c.tap(i * 16);
        assertFalse(full);
    }
    @Test void resetsAfterFilling() {
        Charge c = new Charge(3, 15);
        c.tap(0); c.tap(1);
        assertTrue(c.tap(2));
        assertEquals(0, c.level(2));
    }
    @Test void bar() {
        assertEquals("▰▰▰▱▱", Charge.bar(3, 5));
    }

    // ---- tree scan ----
    record P(int x, int y, int z) {}

    private static List<int[]> scan(Set<P> logs, int[] start, int max) {
        return TreeScan.find(start[0], start[1], start[2], max,
            (x, y, z) -> logs.contains(new P(x, y, z)));
    }

    @Test void straightTrunk() {
        Set<P> logs = new HashSet<>();
        for (int y = 0; y < 6; y++) logs.add(new P(0, y, 0));
        assertEquals(6, scan(logs, new int[]{0, 0, 0}, 128).size());
    }
    @Test void diagonalBranchIsIncluded() {
        Set<P> logs = new HashSet<>(Set.of(new P(0, 0, 0), new P(0, 1, 0), new P(1, 2, 1)));
        assertEquals(3, scan(logs, new int[]{0, 0, 0}, 128).size());
    }
    @Test void nothingBelowTheCut() {
        Set<P> logs = new HashSet<>();
        for (int y = -3; y < 4; y++) logs.add(new P(0, y, 0));
        List<int[]> found = scan(logs, new int[]{0, 0, 0}, 128);
        assertEquals(4, found.size());
        for (int[] b : found) assertTrue(b[1] >= 0);
    }
    @Test void capped() {
        Set<P> logs = new HashSet<>();
        for (int y = 0; y < 300; y++) logs.add(new P(0, y, 0));
        assertEquals(128, scan(logs, new int[]{0, 0, 0}, 128).size());
    }
    @Test void nearestFirst() {
        Set<P> logs = new HashSet<>();
        for (int y = 0; y < 5; y++) logs.add(new P(0, y, 0));
        List<int[]> found = scan(logs, new int[]{0, 0, 0}, 128);
        assertEquals(0, found.get(0)[1]);
        assertEquals(4, found.get(found.size() - 1)[1]);
    }
}
