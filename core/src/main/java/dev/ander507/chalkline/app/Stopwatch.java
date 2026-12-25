package dev.ander507.chalkline.app;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Wall-clock stopwatch. Its tick count is elapsed time times 20, not a measurement of the server. */
public final class Stopwatch {
    public static final int MAX_LAPS = 99;

    private long startedAt;
    private long accumulated;
    private boolean running;
    private boolean used;
    private final List<Long> laps = new ArrayList<>();

    public void toggle(long nanos) {
        if (running) accumulated = elapsedNanos(nanos);
        else startedAt = nanos;
        running = !running;
        used = true;
    }

    /** Remembers the total time so far. */
    public void lap(long nanos) {
        if (running && laps.size() < MAX_LAPS) laps.add(elapsedNanos(nanos) / 1_000_000);
    }

    public void reset() {
        running = false;
        used = false;
        accumulated = 0;
        laps.clear();
    }

    private long elapsedNanos(long nanos) {
        return accumulated + (running ? nanos - startedAt : 0);
    }

    public long millis(long nanos) {
        return elapsedNanos(nanos) / 1_000_000;
    }

    public boolean running() {
        return running;
    }

    /** Started at least once since the last reset. */
    public boolean used() {
        return used;
    }

    public List<Long> laps() {
        return laps;
    }

    public static long ticks(long millis) {
        return millis / 50;
    }

    public static String format(long millis) {
        long s = millis / 1000;
        return s >= 60 ? String.format(Locale.ROOT, "%d:%02d.%02d", s / 60, s % 60, millis % 1000 / 10) : String.format(Locale.ROOT, "%d.%02d", s, millis % 1000 / 10);
    }
}
