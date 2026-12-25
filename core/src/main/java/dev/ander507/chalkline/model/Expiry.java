package dev.ander507.chalkline.model;

/**
 * When a marker goes away by itself. Timed markers store a wall-clock moment, so time keeps running while the game
 * is closed and a marker that ran out in the meantime is gone on the next start.
 */
public record Expiry(Kind kind, long at) {
    public enum Kind { NEVER, DISCONNECT, TIME }

    public static final Expiry NEVER = new Expiry(Kind.NEVER, 0);
    public static final Expiry DISCONNECT = new Expiry(Kind.DISCONNECT, 0);

    /** Values of {@code Preset.expirySeconds} that are not a duration. */
    public static final int SECONDS_NEVER = 0;
    public static final int SECONDS_DISCONNECT = -1;
    public static final int MAX_SECONDS = 30 * 24 * 3600;

    public static Expiry in(int seconds, long now) {
        if (seconds == SECONDS_DISCONNECT) return DISCONNECT;
        if (seconds <= 0) return NEVER;
        return new Expiry(Kind.TIME, now + Math.min(seconds, MAX_SECONDS) * 1000L);
    }

    public boolean temporary() {
        return kind != Kind.NEVER;
    }

    public boolean expired(long now) {
        return kind == Kind.TIME && now >= at;
    }
}
