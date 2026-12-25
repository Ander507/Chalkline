package dev.ander507.chalkline.app;

import dev.ander507.chalkline.geom.Scene;
import dev.ander507.chalkline.ui.Canvas;

/** The mod itself, independent of loader and Minecraft version. Adapters create one and forward events to it. */
public final class Chalkline {
    private final Platform platform;
    private final Scene scene = new Scene();

    /** Loads the global configuration. Called once while the game starts. */
    public Chalkline(Platform platform) {
        this.platform = platform;
    }

    /** After entering a world. */
    public void joined(WorldId world) { }

    /** After leaving a world or losing the connection. Safe to call twice. */
    public void left() { }

    /** The game is closing; blocks until everything is saved. */
    public void shutdown() { }

    /** Every client tick, also in menus. */
    public void tick() { }

    /** A bound key was pressed while no screen was open. */
    public void press(Action action) { }

    /** Every tick while a {@link Action#held()} key is down and no screen is open. */
    public void hold(Action action) { }

    /** Every frame before the world is drawn. Fills {@link #scene()}. See {@link Scene#update}. */
    public void prepareFrame(String dimension, double x, double y, double z, double dx, double dy, double dz, double halfAngle, Scene.Uploader uploader) { }

    public Scene scene() {
        return scene;
    }

    /** Every frame while the HUD is visible, also under open screens. */
    public void renderHud(Canvas c, int width, int height) { }

    /** Opens the main menu, for Mod Menu and NeoForge's config button. May be called without a world. */
    public void openMenu() { }

    public Platform platform() {
        return platform;
    }
}
