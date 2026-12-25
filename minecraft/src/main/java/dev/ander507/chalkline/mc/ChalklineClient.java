package dev.ander507.chalkline.mc;

import dev.ander507.chalkline.app.Action;
import dev.ander507.chalkline.app.Chalkline;
import dev.ander507.chalkline.app.WorldId;
import dev.ander507.chalkline.geom.Scene;
import dev.ander507.chalkline.geom.WaypointLayer;
import java.util.function.ToIntFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.Connection;

/** The one object both loaders drive: forwards ticks, keys and world changes to the shared code. Client thread only. */
public final class ChalklineClient {
    private static ChalklineClient instance;

    private final Chalkline app;
    private final McPlatform platform;
    private final WorldRenderer renderer = new WorldRenderer();
    private final Keys keys;
    private FrameSource frames;

    private WorldId world;
    private Connection connection;
    private boolean stopped;

    private ChalklineClient(LoaderInfo loader, Keys keys) {
        this.keys = keys;
        this.platform = new McPlatform(loader, keys);
        this.app = new Chalkline(platform);
        this.frames = new FrameSource() {
            @Override
            public void prepare(String dimension, double x, double y, double z, double dx, double dy, double dz, double halfAngle, Scene.Uploader uploader) {
                app.prepareFrame(dimension, x, y, z, dx, dy, dz, halfAngle, uploader);
            }

            @Override
            public Scene scene() {
                return app.scene();
            }

            @Override
            public WaypointLayer waypoints(String dimension, WaypointLayer.Camera camera, ToIntFunction<String> measure) {
                app.waypoints().prepare(dimension, camera, measure);
                return app.waypoints().layer();
            }
        };
    }

    /** Called once by the loader entry point, after the keys have been created. */
    public static ChalklineClient start(LoaderInfo loader, Keys keys) {
        if (instance == null) instance = new ChalklineClient(loader, keys);
        return instance;
    }

    public static ChalklineClient get() {
        return instance;
    }

    public Chalkline app() {
        return app;
    }

    public McPlatform platform() {
        return platform;
    }

    public Keys keys() {
        return keys;
    }

    public WorldRenderer renderer() {
        return renderer;
    }

    public FrameSource frames() {
        return frames;
    }

    /** For the development-only visual tests. */
    public void frames(FrameSource source) {
        frames = source;
    }

    /** End of every client tick. */
    public void tick() {
        if (stopped) return;
        Minecraft mc = Minecraft.getInstance();
        trackWorld(mc);
        app.tick();
        platform.tick();
        boolean playing = world != null && mc.player != null && platform.noScreen();
        for (Action action : Action.values()) {
            // Always drain, so presses made while something else had the keyboard never fire later
            boolean pressed = keys.consume(action);
            if (!playing || !platform.noScreen()) continue;
            if (pressed) app.press(action);
            if (action.held() && keys.isDown(action) && platform.noScreen()) app.hold(action);
        }
    }

    /**
     * Joins and leaves are derived from the network connection rather than from loader events: the connection object
     * survives a proxy moving the player to another server (reconfiguration), so nothing is unloaded in between.
     */
    private void trackWorld(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player != null && mc.level != null) {
            Connection current = player.connection.getConnection();
            WorldId id = Worlds.current(mc, current);
            if (world != null && (current != connection || !id.kind().equals(world.kind()) || !id.key().equals(world.key()))) leave();
            connection = current;
            if (world == null) {
                world = id;
                app.joined(id);
            }
        } else if (world != null && !connection.isConnected()) {
            leave();
        }
    }

    private void leave() {
        world = null;
        connection = null;
        app.left();
    }

    /** The game is closing. */
    public void stop() {
        if (stopped) return;
        stopped = true;
        world = null;
        app.shutdown();
    }
}
