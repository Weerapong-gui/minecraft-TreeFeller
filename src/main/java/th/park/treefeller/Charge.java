package th.park.treefeller;

/**
 * The sneak-tap charge meter: each tap adds one, a level drains every {@code decayTicks} without a tap,
 * and reaching {@code size} fills it (then it empties). Pure, so it is unit-testable.
 */
public final class Charge {
    private final int size;
    private final long decayTicks;
    private int level;
    private long lastTick;

    public Charge(int size, long decayTicks) {
        this.size = size;
        this.decayTicks = decayTicks;
    }

    /** Current level at {@code tick}, after idle decay. */
    public int level(long tick) {
        if (level > 0 && tick > lastTick) {
            long drained = (tick - lastTick) / decayTicks;
            if (drained > 0) {
                level = (int) Math.max(0, level - drained);
                lastTick += drained * decayTicks;
            }
        }
        return level;
    }

    /** Adds a tap; returns true when this tap fills the meter (which then resets). */
    public boolean tap(long tick) {
        level(tick);
        level++;
        lastTick = tick;
        if (level >= size) {
            level = 0;
            return true;
        }
        return false;
    }

    public static String bar(int level, int size) {
        return "▰".repeat(Math.max(0, level)) + "▱".repeat(Math.max(0, size - level));
    }
}
