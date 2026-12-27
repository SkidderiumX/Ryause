package omg.depchaivl.ryause.util;

/**
 * Millisecond stopwatch, extracted from KillAuraModule's private timer and shared by the modules
 * that used to carry their own {@code long last...} fields.
 *
 * <p>Semantics match the original code: a fresh timer starts at {@code last = 0}, so {@link #passed(long)}
 * is true and {@link #elapsed()} reports the epoch distance until the first {@link #reset()}.
 */
public final class TimerUtils {
    private volatile long last;

    public void reset() {
        this.last = System.currentTimeMillis();
    }

    /** Negative offsets backdate the start (WTap's 50 ms head start), positive ones schedule ahead. */
    public void reset(long offset) {
        this.last = System.currentTimeMillis() + offset;
    }

    public void set(long timestamp) {
        this.last = timestamp;
    }

    public long get() {
        return this.last;
    }

    /** Back to the initial state, i.e. {@link #passed(long)} is true. */
    public void clear() {
        this.last = 0L;
    }

    public void copyFrom(TimerUtils other) {
        this.last = other.last;
    }

    public long elapsed() {
        return System.currentTimeMillis() - this.last;
    }

    /** Time left until {@link #get()}; negative once it has passed. */
    public long remaining() {
        return this.last - System.currentTimeMillis();
    }

    public boolean passed(long ms) {
        return System.currentTimeMillis() - this.last >= ms;
    }

    /** {@code Math.abs(now - last) < ms}: true for timestamps slightly in the future too. */
    public boolean within(long ms) {
        return Math.abs(System.currentTimeMillis() - this.last) < ms;
    }

    /** True once the clock reaches {@link #get()} (for deadlines set with {@link #reset(long)}). */
    public boolean due() {
        return System.currentTimeMillis() >= this.last;
    }

    /* Static helpers for timestamps that have to stay plain longs (maps, shared records). */

    public static long now() {
        return System.currentTimeMillis();
    }

    public static boolean passed(long last, long ms) {
        return System.currentTimeMillis() - last >= ms;
    }

    public static boolean within(long last, long ms) {
        return Math.abs(System.currentTimeMillis() - last) < ms;
    }

    public static long elapsed(long last) {
        return System.currentTimeMillis() - last;
    }
}
