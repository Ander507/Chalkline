package dev.ander507.chalkline.selftest;

import dev.ander507.chalkline.app.Action;
import dev.ander507.chalkline.app.Chalkline;
import dev.ander507.chalkline.edit.Change;
import dev.ander507.chalkline.edit.Edit;
import dev.ander507.chalkline.mc.ChalklineClient;
import dev.ander507.chalkline.model.Expiry;
import dev.ander507.chalkline.model.Symbol;
import dev.ander507.chalkline.model.Waypoint;
import dev.ander507.chalkline.store.Settings;
import dev.ander507.chalkline.ui.MenuView;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.world.level.levelgen.Heightmap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Waypoints through the real mod: its workspace, settings, menus and renderer, in a generated survival world. */
final class WaypointScenario implements Scenario {
    private static final Logger LOG = LoggerFactory.getLogger("ChalklineSelfTest");
    private static final String OVERWORLD = "minecraft:overworld";
    private final List<Step> steps = new ArrayList<>();
    /** Where the camera stands; set once the ground is known. */
    private int ground;

    private record Place(String name, Symbol icon, int rgb, Waypoint.Category category, String folder, int x, int z) { }

    private static final Place[] PLACES = {
            new Place("Home", Symbol.HOME, 0x42D68A, Waypoint.Category.BASE, "", -14, -26),
            new Place("Spawn Trap", Symbol.TRAP, 0xFF5C64, Waypoint.Category.TRAP, "Traps", 6, -48),
            new Place("Wheat farm", Symbol.FARM, 0xFFD45A, Waypoint.Category.FARM, "", 34, -58),
            new Place("Nether portal", Symbol.PORTAL, 0xAB83FF, Waypoint.Category.PORTAL, "", -52, -84),
            new Place("Pearl stasis", Symbol.PEARL, 0x35D5E8, Waypoint.Category.TRAP, "Traps", 22, -110),
            new Place("Village", Symbol.VILLAGE, 0xF1F5F9, Waypoint.Category.PLACE, "", 90, -150),
            new Place("Old base", Symbol.BASE, 0x94A3B8, Waypoint.Category.BASE, "Season 2", -120, -210),
            new Place("TNT storage", Symbol.TNT, 0xFF914D, Waypoint.Category.RESOURCE, "", 10, -400)};

    WaypointScenario(boolean bench) {
        act(100, mc -> {
            mc.gui.setScreen(null);
            mc.options.inactivityFpsLimit().set(net.minecraft.client.InactivityFpsLimit.MINIMIZED);
            mc.options.renderDistance().set(12);
            command(mc, "gamerule advance_time false");
            command(mc, "time set 2000");
            command(mc, "weather clear");
            command(mc, "gamemode creative @a");
        });
        act(20, mc -> {
            mc.gui.hud.getChat().clearMessages(true);
            ground = height(mc, 0, 0);
            LOG.info("Ground {}", ground);
        });
        if (bench) bench();
        else pictures();
    }

    private void pictures() {
        act(240, mc -> {
            stand(mc, 0, 14, 0, 180, 12);
            List<Change> add = new ArrayList<>();
            long now = 1_700_000_000_000L;
            for (Place p : PLACES) {
                int y = Math.abs(p.z) < 160 ? height(mc, p.x, p.z) : ground;
                add.add(new Change(null, new Waypoint(UUID.randomUUID(), null, p.folder, p.category, p.name, "", OVERWORLD, p.x, y, p.z, 0xFF000000 | p.rgb, p.icon,
                        true, Waypoint.Detail.DEFAULT, 0, p.icon == Symbol.FARM ? Expiry.in(30 * 60, Chalkline.now()) : Expiry.NEVER, now++)));
            }
            app().apply(new Edit("chalkline.edit.add_waypoint", add));
        });
        shot("wp-01-standard", 20, mc -> { });
        shot("wp-02-compact", 20, mc -> label(Settings.WaypointLabel.COMPACT));
        shot("wp-03-detailed", 20, mc -> label(Settings.WaypointLabel.DETAILED));
        shot("wp-04-eye-level", 60, mc -> {
            label(Settings.WaypointLabel.STANDARD);
            stand(mc, 0, 0, 0, 180, 0);
        });
        shot("wp-05-behind-wall", 60, mc -> {
            command(mc, String.format(Locale.ROOT, "fill -6 %d -5 0 %d -5 stone_bricks", ground, ground + 6));
        });
        shot("wp-06-selected-night", 60, mc -> {
            command(mc, "time set midnight");
            stand(mc, 0, 14, 0, 180, 12);
            app().waypoints().select(find("Pearl stasis"));
        });
        shot("wp-07-crowd", 60, mc -> {
            command(mc, "time set 2000");
            Random r = new Random(3);
            List<Change> add = new ArrayList<>();
            for (int i = 0; i < 150; i++) add.add(new Change(null, new Waypoint(UUID.randomUUID(), null, "Crowd", Waypoint.Category.OTHER, "Point " + (i + 1), "", OVERWORLD,
                    r.nextInt(160) - 80, ground + r.nextInt(12), -20 - r.nextInt(130), 0xFF000000 | PLACES[i % 8].rgb, Symbol.PLACES.get(i % Symbol.PLACES.size()), true,
                    Waypoint.Detail.DEFAULT, 0, Expiry.NEVER, i)));
            app().apply(new Edit("chalkline.edit.add_waypoint", add));
        });
        shot("wp-08-small-gui", 20, mc -> {
            app().undo();
            app().settings().waypointScale.set(0.75);
        });
        shot("wp-09-recording", 20, mc -> {
            app().settings().waypointScale.set(1.0);
            app().setRecording(true);
        });
        shot("wp-10-manager", 20, mc -> {
            app().setRecording(false);
            app().waypoints().select(find("Spawn Trap"));
            app().platform().open(MenuView.waypoints(app()));
        });
        shot("wp-11-create", 20, mc -> app().platform().open(MenuView.newWaypoint(app(), app().platform().target(64))));
        shot("wp-12-delete", 20, mc -> app().platform().open(MenuView.deletingWaypoint(app(), find("Old base"))));
        shot("wp-13-danish", 100, mc -> {
            mc.getLanguageManager().setSelected("da_dk");
            mc.options.languageCode = "da_dk";
            mc.reloadResourcePacks();
            app().platform().open(MenuView.waypoints(app()));
        });
        act(100, mc -> {
            mc.getLanguageManager().setSelected("en_us");
            mc.options.languageCode = "en_us";
            mc.reloadResourcePacks();
        });
        shot("wp-14-turned-off", 20, mc -> {
            app().settings().waypoints.set(false);
            app().platform().open(MenuView.waypoints(app()));
        });
        shot("wp-15-world-off", 20, mc -> mc.gui.setScreen(null));
        act(5, mc -> {
            if (!app().waypoints().layer().labels().isEmpty()) throw new AssertionError("Labels while waypoints are off");
            app().settings().waypoints.set(true);
        });
        shot("wp-16-sprinting", 10, mc -> {
            stand(mc, 0, 0, 0, 180, 0);
            mc.options.keyUp.setDown(true);
            mc.options.keySprint.setDown(true);
        });
        shot("wp-17-jumping", 7, mc -> mc.options.keyJump.setDown(true));
        act(5, mc -> {
            for (var k : new net.minecraft.client.KeyMapping[] {mc.options.keyUp, mc.options.keySprint, mc.options.keyJump}) k.setDown(false);
        });
        actions();
    }

    /** What the six keys do, without a menu. */
    private void actions() {
        int[] before = new int[1];
        act(40, mc -> stand(mc, 0, 0, 0, 180, 0));
        act(5, mc -> {
            before[0] = app().workspace().waypoints().size();
            app().press(Action.WAYPOINT_QUICK);
        });
        act(5, mc -> {
            Waypoint w = app().waypoints().selected();
            check(app().workspace().waypoints().size() == before[0] + 1 && w != null, "quick waypoint");
            check(w.x() == mc.player.getBlockX() && w.z() == mc.player.getBlockZ() && Math.abs(w.y() - mc.player.getBlockY()) <= 1, "it is where the player stands: " + w);
            app().press(Action.WAYPOINT_SELECTED_TOGGLE);
            check(!app().waypoints().selected().visible(), "selected is hidden");
            app().press(Action.WAYPOINT_SELECTED_TOGGLE);
            check(app().waypoints().selected().visible(), "selected is shown");
            app().press(Action.WAYPOINTS_TOGGLE);
            check(app().waypoints().hidden(), "all are hidden");
            app().press(Action.WAYPOINTS_TOGGLE);
            check(!app().waypoints().hidden(), "all are shown");
            app().press(Action.WAYPOINT_EDITOR);
        });
        act(5, mc -> {
            check(mc.gui.screen() != null, "editor opens");
            mc.gui.setScreen(null);
            app().press(Action.WAYPOINT_MANAGER);
        });
        act(5, mc -> {
            check(mc.gui.screen() != null, "manager opens");
            mc.gui.setScreen(null);
            app().press(Action.WAYPOINT_SELECTED_DELETE);
        });
        act(5, mc -> {
            check(mc.gui.screen() != null && app().workspace().waypoints().size() == before[0] + 1, "deleting asks first");
            mc.gui.setScreen(null);
            app().undo();
            app().undo();
            app().undo();
            check(app().workspace().waypoints().size() == before[0], "undo takes the quick waypoint back");
            app().settings().waypoints.set(false);
            app().press(Action.WAYPOINT_QUICK);
            check(app().workspace().waypoints().size() == before[0], "nothing is made while waypoints are off");
            app().settings().waypoints.set(true);
            LOG.info("CHECKED waypoint actions");
        });
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }

    private void bench() {
        act(60, mc -> {
            mc.options.framerateLimit().set(260);
            mc.options.enableVsync().set(false);
            mc.options.renderDistance().set(8);
            stand(mc, 0, 14, 0, 180, 12);
        });
        for (int n : new int[] {0, 10, 100, 1000, 10_000, 0}) {
            TimedFrames[] t = new TimedFrames[1];
            act(100, mc -> {
                List<Change> all = new ArrayList<>();
                for (Waypoint w : app().workspace().waypoints()) all.add(new Change(w, null));
                Random r = new Random(11);
                int radius = n <= 100 ? 200 : 2000;
                for (int i = 0; i < n; i++) all.add(new Change(null, new Waypoint(UUID.randomUUID(), null, "", Waypoint.Category.PLACE, "Waypoint " + i, "", OVERWORLD,
                        r.nextInt(radius * 2) - radius, ground + r.nextInt(30), r.nextInt(radius * 2) - radius, 0xFF35D5E8, Symbol.PLACES.get(i % Symbol.PLACES.size()), true,
                        Waypoint.Detail.DEFAULT, 0, Expiry.NEVER, i)));
                app().apply(new Edit("chalkline.edit.add_waypoint", all));
                t[0] = new TimedFrames(ChalklineClient.get().frames());
                ChalklineClient.get().frames(t[0]);
            });
            act(100, mc -> t[0].start());
            act(2, mc -> {
                ChalklineClient.get().frames(t[0].inner);
                long[] v = Arrays.copyOf(t[0].times, t[0].count);
                long sum = Arrays.stream(v).sum();
                Arrays.sort(v);
                int tail = Math.max(1, v.length / 100);
                double worst = Arrays.stream(v, v.length - tail, v.length).average().orElse(1);
                LOG.info(String.format(Locale.ROOT, "BENCH|%d waypoints|frames %d|avg %.4f ms|median %.4f ms|p99 %.4f ms|1%% low %.0f fps|layout %.4f ms/frame|labels %d|heap %d MiB",
                        n, v.length, sum / 1e6 / v.length, v[v.length / 2] / 1e6, v[(int) (v.length * 0.99)] / 1e6, 1e9 / worst, t[0].layout / 1e6 / v.length,
                        app().waypoints().layer().labels().size(), (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) >> 20));
            });
        }
    }

    // ---- Helpers ----

    private static Chalkline app() {
        return ChalklineClient.get().app();
    }

    private static Waypoint find(String name) {
        return app().workspace().waypoints().stream().filter(w -> w.name().equals(name)).findFirst().orElseThrow();
    }

    private static void label(Settings.WaypointLabel l) {
        app().settings().waypointLabel.set(l);
    }

    private static int height(Minecraft mc, int x, int z) {
        // From the client: the harness runs client and server in turns, so waiting for the server here never ends
        return mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
    }

    private void stand(Minecraft mc, int x, int above, int z, double yaw, double pitch) {
        if (above > 0) command(mc, String.format(Locale.ROOT, "setblock %d %d %d glass", x, ground + above - 1, z));
        command(mc, String.format(Locale.ROOT, "tp @a %d.5 %d %d.5 %.1f %.1f", x, ground + above, z, yaw, pitch));
    }

    private static void command(Minecraft mc, String command) {
        IntegratedServer server = mc.getSingleplayerServer();
        server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command));
    }

    private void act(int ticks, Consumer<Minecraft> action) {
        steps.add(new Step(action, ticks, null));
    }

    private void shot(String name, int ticks, Consumer<Minecraft> action) {
        steps.add(new Step(action, ticks, name));
    }

    @Override
    public List<Step> steps() {
        return steps;
    }
}
