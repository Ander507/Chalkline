package dev.ander507.chalkline.model;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Attempts the player records by hand. Nothing here is detected from gameplay. */
public record PracticeSession(UUID id, String name, String notes, List<Attempt> attempts, long created) implements Entity {
    public static final int MAX_ATTEMPTS = 10_000;

    /** @param millis how long the attempt took, or 0 when not timed */
    public record Attempt(boolean success, long millis, long at) { }

    public record Stats(int total, int successes, int streak, int bestStreak, long bestMillis) {
        public double successRate() {
            return total == 0 ? 0 : successes / (double) total;
        }
    }

    public PracticeSession {
        name = Text.line(name, Text.NAME);
        notes = Text.body(notes, Text.BODY);
        attempts = List.copyOf(attempts);
    }

    /** Best time only counts successful, timed attempts. */
    public Stats stats() {
        int ok = 0, streak = 0, best = 0;
        long bestMillis = 0;
        for (Attempt a : attempts) {
            if (a.success) {
                ok++;
                best = Math.max(best, ++streak);
                if (a.millis > 0 && (bestMillis == 0 || a.millis < bestMillis)) bestMillis = a.millis;
            } else {
                streak = 0;
            }
        }
        return new Stats(attempts.size(), ok, streak, best, bestMillis);
    }

    public PracticeSession withText(String name, String notes) {
        return new PracticeSession(id, name, notes, attempts, created);
    }

    public PracticeSession withAttempt(Attempt a) {
        List<Attempt> list = new ArrayList<>(attempts);
        list.add(a);
        return new PracticeSession(id, name, notes, list, created);
    }

    public PracticeSession withoutLastAttempt() {
        return attempts.isEmpty() ? this : new PracticeSession(id, name, notes, attempts.subList(0, attempts.size() - 1), created);
    }
}
