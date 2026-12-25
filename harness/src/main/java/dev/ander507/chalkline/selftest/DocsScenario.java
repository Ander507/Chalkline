package dev.ander507.chalkline.selftest;

import dev.ander507.chalkline.app.Chalkline;
import dev.ander507.chalkline.edit.Change;
import dev.ander507.chalkline.edit.Edit;
import dev.ander507.chalkline.mc.ChalklineClient;
import dev.ander507.chalkline.model.*;
import dev.ander507.chalkline.ui.MenuView;
import dev.ander507.chalkline.ui.WheelView;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;

/** The pictures in the documentation: the real mod with a small worked example in it. */
final class DocsScenario implements Scenario {
    private static final int Y = -60;
    private static final String OVERWORLD = "minecraft:overworld";
    private static final int RED = 0xFF5C64, GREEN = 0x42D68A, YELLOW = 0xFFD45A, BLUE = 0x579DFF, PURPLE = 0xAB83FF, ORANGE = 0xFF914D,
            CYAN = 0x35D5E8, WHITE = 0xF1F5F9, PINK = 0xF879B8;
    private static final String[] PAGES = {"mark", "markers", "waypoints", "profiles", "routes", "sequences", "styles", "notes", "practice", "share", "settings", "help", "about"};

    private final List<Step> steps = new ArrayList<>();
    private final List<Change> adding = new ArrayList<>();
    private UUID trap, gallery, numbers;
    private long time;

    DocsScenario() {
        act(20, mc -> {
            mc.gui.setScreen(null);
            FullSpeed.keep(mc);
            mc.options.fov().set(60);
            mc.options.fovEffectScale().set(0.0);
            mc.options.bobView().set(false);
            mc.options.cloudStatus().set(CloudStatus.OFF);
            if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
            command(mc, "gamerule advance_time false");
            command(mc, "gamemode spectator @a");
            command(mc, "time set 4000");
            command(mc, "weather clear");
            command(mc, "forceload add -32 -32 63 63");
        });
        act(60, mc -> {
            // A walkway with a water stream, a pressure plate and TNT below
            fill(mc, 0, Y - 1, 0, 12, Y - 1, 8, "deepslate_tiles");
            fill(mc, 0, Y, 0, 12, Y + 3, 0, "stone_bricks");
            fill(mc, 0, Y, 1, 0, Y + 2, 8, "stone_bricks");
            fill(mc, 3, Y, 1, 3, Y, 2, "polished_andesite");
            fill(mc, 5, Y - 1, 3, 7, Y - 1, 5, "smooth_stone");
            fill(mc, 9, Y, 1, 11, Y, 2, "polished_andesite");
            block(mc, 6, Y, 4, "stone_pressure_plate");
            block(mc, 2, Y + 1, 1, "lever[face=wall,facing=south,powered=false]");
            fill(mc, 10, Y - 1, 5, 11, Y - 1, 7, "water");
            // A row of blocks for the outlines, and a wall for symbols
            fill(mc, 30, Y - 1, -2, 54, Y - 1, 12, "deepslate_tiles");
            for (int i = 0; i < 8; i++) block(mc, 32 + i * 2, Y, 4, "stone");
            fill(mc, 31, Y, 0, 49, Y + 3, 0, "spruce_planks");
        });
        act(20, mc -> {
            profiles();
            for (int x = 5; x <= 7; x++) for (int z = 3; z <= 5; z++)
                mark(trap, null, MarkerType.BLOCK, x, Y - 1, z, Face.UP, Style.of(Outline.CONTOUR, x == 6 && z == 3 ? Symbol.WARNING : Symbol.NONE, RED), x == 6 && z == 3 ? "Do not step here" : "", 0);
            mark(trap, null, MarkerType.BLOCK, 3, Y, 2, Face.UP, Style.of(Outline.HYBRID, Symbol.CHECK, GREEN), "Stand here", 0);
            mark(trap, null, MarkerType.FACE, 2, Y + 1, 0, Face.SOUTH, Style.of(Outline.CONTOUR, Symbol.LEVER, YELLOW), "Trigger", 0);
            for (int x = 10; x <= 11; x++) for (int z = 5; z <= 7; z++) mark(trap, null, MarkerType.BLOCK, x, Y - 1, z, Face.UP, Style.of(Outline.SURFACE, Symbol.NONE, BLUE), "", 0);
            UUID[] n = new UUID[3];
            n[0] = mark(trap, numbers, MarkerType.NUMBER, 1, Y - 1, 6, Face.UP, Style.of(Outline.PRECISION, Symbol.NONE, CYAN), "", 1);
            n[1] = mark(trap, numbers, MarkerType.NUMBER, 3, Y, 1, Face.UP, Style.of(Outline.PRECISION, Symbol.NONE, CYAN), "", 2);
            n[2] = mark(trap, numbers, MarkerType.NUMBER, 9, Y, 2, Face.UP, Style.of(Outline.PRECISION, Symbol.NONE, CYAN), "", 3);
            add(new Route(UUID.randomUUID(), trap, null, OVERWORLD, "Way out", List.of(new Route.Point(1.5, Y + 0.02, 7.5, ""), new Route.Point(8.5, Y + 0.02, 7.5, ""),
                    new Route.Point(8.5, Y + 0.02, 1.5, "")), 0xFF000000 | PURPLE, 2, RouteStyle.ARROWS, false, false, false, true, false, 0));
            add(new Sequence(UUID.randomUUID(), trap, "Reset the trap", "", List.of(new Sequence.Step("Pick up the dropped items", n[0]),
                    new Sequence.Step("Flip the lever back", n[1]), new Sequence.Step("Refill the dispenser", n[2])), 0));
            Outline[] all = Outline.values();
            int[] color = {WHITE, CYAN, GREEN, PINK, ORANGE, YELLOW, BLUE, RED};
            for (int i = 0; i < all.length; i++) mark(gallery, null, MarkerType.BLOCK, 32 + i * 2, Y, 4, Face.UP, Style.of(all[i], Symbol.NONE, color[i]), "", 0);
            Symbol[] s = {Symbol.CROSS, Symbol.CHECK, Symbol.WARNING, Symbol.SKULL, Symbol.LEVER, Symbol.PEARL, Symbol.PICKAXE, Symbol.CHEST, Symbol.TNT};
            for (int i = 0; i < s.length; i++) mark(gallery, null, MarkerType.SYMBOL, 32 + i * 2, Y + 2, 0, Face.SOUTH, Style.of(Outline.MINIMAL, s[i], color[i % 8]), "", 0);
            PointShape[] p = PointShape.values();
            for (int i = 0; i < p.length; i++) mark(gallery, null, MarkerType.POINT, 32 + i * 2, Y + 1, 0, Face.SOUTH, Style.of(Outline.MINIMAL, Symbol.NONE, PURPLE).withPoint(p[i]), "", 0);
            Waypoint.Category[] kind = {Waypoint.Category.BASE, Waypoint.Category.TRAP, Waypoint.Category.PORTAL, Waypoint.Category.FARM};
            Symbol[] icon = {Symbol.HOME, Symbol.TRAP, Symbol.PORTAL, Symbol.FARM};
            String[] name = {"Home", "Practice trap", "Nether portal", "Wheat farm"};
            int[] tint = {GREEN, RED, PURPLE, YELLOW};
            for (int i = 0; i < 4; i++) add(new Waypoint(UUID.randomUUID(), i == 1 ? trap : null, i == 1 ? "Traps" : "", kind[i], name[i], "", OVERWORLD, 20 + i * 35, Y, -40 - i * 25,
                    0xFF000000 | tint[i], icon[i], true, Waypoint.Detail.DEFAULT, 0, Expiry.NEVER, time++));
            add(new Note(UUID.randomUUID(), "Timing", "Wait two seconds after the plate clicks.\nThe water needs that long to clear.", OVERWORLD, 6, Y, 4, 0, 0));
            List<PracticeSession.Attempt> tries = new ArrayList<>();
            boolean[] won = {false, false, true, false, true, true, false, true, true, true};
            for (boolean w : won) tries.add(new PracticeSession.Attempt(w, w ? 5200 - tries.size() * 130L : 0, 0));
            add(new PracticeSession(UUID.randomUUID(), "Escape run", "", tries, 0));
            app().apply(new Edit("chalkline.edit.add_marker", new ArrayList<>(adding)));
            // Out of the way of the pictures of marks
            app().settings().waypoints.set(false);
            app().settings().tooltips.set(false);
            mc.gui.hud.getChat().clearMessages(true);
        });
        shot("example", 10, mc -> look(mc, 11.6, Y + 4.4, 10.6, 6.2, Y - 0.4, 3.9));
        shot("joined", 10, mc -> look(mc, 8.4, Y + 3.4, 8.6, 6.2, Y - 0.2, 4.2));
        shot("outlines", 10, mc -> {
            mc.options.fov().set(40);
            look(mc, 39.5, Y + 3.2, 17.5, 39.5, Y + 0.3, 4.5);
        });
        shot("symbols", 10, mc -> look(mc, 40.5, Y + 1.2, 15.6, 40.5, Y + 2.0, 0));
        shot("sequence", 10, mc -> {
            mc.options.fov().set(60);
            mc.gui.hud.toggle();
            app().runner().start(app().workspace(), app().workspace().sequences().iterator().next());
            look(mc, 11.6, Y + 4.4, 10.6, 6.2, Y - 0.4, 3.9);
        });
        shot("wheel", 3, mc -> app().platform().open(new WheelView(app())));
        act(5, mc -> {
            mc.gui.setScreen(null);
            app().runner().stop(app().workspace());
            app().settings().waypoints.set(true);
        });
        for (int i = 0; i < PAGES.length; i++) {
            int page = i;
            shot("menu-" + PAGES[i], 10, mc -> app().platform().open(page(page)));
        }
    }

    private void profiles() {
        trap = app().workspace().activeProfile().id();
        gallery = UUID.randomUUID();
        add(new Profile(gallery, "Examples", "", "", Symbol.STAR, 0xFF000000 | PINK, 0, 0, true, false, 1));
        numbers = UUID.randomUUID();
        add(new Group(numbers, trap, "Steps", 0xFF000000 | CYAN, true, false, 0));
    }

    private static MenuView page(int i) {
        try {
            MenuView v = new MenuView(app());
            var field = MenuView.class.getDeclaredField("page");
            field.setAccessible(true);
            field.setInt(v, i);
            return v;
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private UUID mark(UUID profile, UUID group, MarkerType type, int x, int y, int z, Face face, Style style, String label, int number) {
        UUID id = UUID.randomUUID();
        float px = face == Face.UP ? 0.5f : 0.5f, py = face == Face.UP ? 1 : 0.5f, pz = face == Face.UP ? 0.5f : 1;
        add(new Marker(id, profile, group, type, OVERWORLD, x, y, z, face, px, py, pz, Box.FULL, 0, style, label, "", number, true, false, time++, Expiry.NEVER));
        return id;
    }

    private void add(Entity e) {
        adding.add(new Change(null, e));
    }

    private static Chalkline app() {
        return ChalklineClient.get().app();
    }

    private static void fill(Minecraft mc, int x0, int y0, int z0, int x1, int y1, int z1, String block) {
        command(mc, String.format(Locale.ROOT, "fill %d %d %d %d %d %d %s", x0, y0, z0, x1, y1, z1, block));
    }

    private static void block(Minecraft mc, int x, int y, int z, String block) {
        command(mc, String.format(Locale.ROOT, "setblock %d %d %d %s", x, y, z, block));
    }

    private static void look(Minecraft mc, double x, double y, double z, double tx, double ty, double tz) {
        double dx = tx - x, dy = ty - y - 1.62, dz = tz - z;
        command(mc, String.format(Locale.ROOT, "tp @a %.3f %.3f %.3f %.2f %.2f", x, y, z, Math.toDegrees(Math.atan2(-dx, dz)),
                -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)))));
    }

    private static void command(Minecraft mc, String command) {
        MinecraftServer server = mc.getSingleplayerServer();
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
