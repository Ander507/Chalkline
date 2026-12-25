package dev.ander507.chalkline.app;

/**
 * Identifies the world being played, using only what an ordinary client knows.
 *
 * @param kind  singleplayer, server or realm
 * @param key   save folder name, normalised "host:port", or realm id
 * @param label name to show the user, for example the server list entry
 */
public record WorldId(Kind kind, String key, String label) {
    public enum Kind { SINGLEPLAYER, SERVER, REALM }
}
