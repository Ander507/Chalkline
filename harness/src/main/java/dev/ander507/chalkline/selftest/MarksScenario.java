package dev.ander507.chalkline.selftest;

import dev.ander507.chalkline.geom.Mesh;
import dev.ander507.chalkline.geom.Scene;
import dev.ander507.chalkline.mc.ChalklineClient;
import dev.ander507.chalkline.model.Face;
import dev.ander507.chalkline.model.MarkerType;
import dev.ander507.chalkline.model.Symbol;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.function.Consumer;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** The looks and the cost of marks: a fixed comparison scene, many surroundings, a slow camera move and a benchmark. */
final class MarksScenario implements Scenario {
    private static final Logger LOG = LoggerFactory.getLogger("Chalkline selftest");
    private static final int Y = -60;
    private static final String OVERWORLD = "minecraft:overworld";
    private static final int RED = 0xFF5C64, GREEN = 0x42D68A, YELLOW = 0xFFD45A, BLUE = 0x579DFF, PURPLE = 0xAB83FF, ORANGE = 0xFF914D,
            CYAN = 0x35D5E8, WHITE = 0xF1F5F9, PINK = 0xF879B8;

    private final List<Step> steps = new ArrayList<>();

    MarksScenario(String part) {
        act(20, mc -> {
            mc.gui.setScreen(null);
            mc.options.fov().set(54);
            mc.options.inactivityFpsLimit().set(net.minecraft.client.InactivityFpsLimit.MINIMIZED);
            mc.options.fovEffectScale().set(0.0);
            mc.options.bobView().set(false);
            mc.options.cloudStatus().set(CloudStatus.OFF);
            if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
            command(mc, "gamerule advance_time false");
            command(mc, "gamemode spectator @a");
            command(mc, "time set noon");
            command(mc, "weather clear");
            command(mc, "forceload add -48 -48 111 111");
        });
        act(100, mc -> camera(mc, 4.6, Y + 6, 8.6, 180, 20));
        switch (part) {
            case "compare" -> compare();
            case "places" -> places();
            case "motion" -> motion();
            default -> bench();
        }
    }

    /** The scene of the first before and after picture: same blocks, marks, camera and field of view. */
    private void compare() {
        act(40, mc -> stage(mc, OVERWORLD, 0, 0, "stone", "oak_planks", "air"));
        act(40, mc -> {
            TestFrames f = new TestFrames(OVERWORLD);
            for (int x = 0; x < 3; x++) for (int z = 0; z < 2; z++) f.mark(MarkerType.BLOCK, x, Y, z, Face.UP, "CONTOUR", x == 1 && z == 0 ? Symbol.WARNING : Symbol.NONE, RED, 0);
            for (int[] q : new int[][] {{4, 0}, {5, 0}, {6, 0}, {4, 1}, {4, 2}}) f.mark(MarkerType.BLOCK, q[0], Y, q[1], Face.UP, "SURFACE", Symbol.NONE, GREEN, 0);
            f.mark(MarkerType.BLOCK, 0, Y, 4, Face.UP, "HYBRID", Symbol.WARNING, RED, 0);
            f.mark(MarkerType.BLOCK, 2, Y, 4, Face.UP, "PRECISION", Symbol.LEVER, YELLOW, 0);
            f.mark(MarkerType.BLOCK, 4, Y, 4, Face.UP, "CHALK", Symbol.DROPLET, BLUE, 0);
            f.mark(MarkerType.BLOCK, 6, Y, 4, Face.UP, "DASHED", Symbol.PICKAXE, ORANGE, 0);
            f.mark(MarkerType.BLOCK, 8, Y, 4, Face.UP, "PRECISION", Symbol.NONE, WHITE, 0);
            for (int z = 0; z < 3; z++) f.mark(MarkerType.BLOCK, 8, Y, z, Face.UP, "BRACKETS", Symbol.NONE, CYAN, 0);
            f.mark(MarkerType.BLOCK, 1, Y + 1, -1, Face.SOUTH, "CONTOUR", Symbol.CHECK, GREEN, 0);
            f.mark(MarkerType.NUMBER, 3, Y + 1, -1, Face.SOUTH, "PRECISION", Symbol.NONE, CYAN, 1);
            f.mark(MarkerType.NUMBER, 4, Y + 1, -1, Face.SOUTH, "PRECISION", Symbol.NONE, CYAN, 2);
            f.mark(MarkerType.SYMBOL, 6, Y + 1, -1, Face.SOUTH, "PRECISION", Symbol.SKULL, WHITE, 0);
            f.mark(MarkerType.POINT, 8, Y + 1, -1, Face.SOUTH, "PRECISION", Symbol.NONE, PURPLE, 0);
            f.flush();
            ChalklineClient.get().frames(f);
        });
        double[] eye = {4.6, 4.6, 8.6};
        shot("compare", mc -> look(mc, eye[0], Y + eye[1], eye[2], 4.5, Y + 0.7, 1.6));
        shot("close", mc -> look(mc, 5.2, Y + 2.3, 6.6, 3.4, Y + 0.8, 3.5));
        shot("grazing", mc -> look(mc, -2.5, Y + 1.9, 3.4, 5, Y + 0.9, 1.0));
        shot("far", mc -> look(mc, 4.5, Y + 14, 38, 4.5, Y, 0));
    }

    /** Everything at once on one kind of floor: an irregular area with a hole and steps, all styles, a route and numbers. */
    private void marks(TestFrames f, int ox, int oz, int y) {
        int[][] island = {{0, 0}, {1, 0}, {2, 0}, {3, 0}, {0, 1}, {3, 1}, {0, 2}, {1, 2}, {2, 2}, {3, 2}, {4, 2}};
        for (int[] q : island) f.mark(MarkerType.BLOCK, ox + q[0], y, oz + q[1], Face.UP, "HYBRID", Symbol.NONE, RED, 0);
        f.mark(MarkerType.BLOCK, ox + 5, y, oz, Face.UP, "HYBRID", Symbol.CHECK, GREEN, 0);
        f.mark(MarkerType.BLOCK, ox + 6, y, oz, Face.UP, "PRECISION", Symbol.LEVER, YELLOW, 0);
        for (int x = 8; x < 11; x++) f.mark(MarkerType.BLOCK, ox + x, y, oz, Face.UP, "CHALK", x == 9 ? Symbol.DROPLET : Symbol.NONE, WHITE, 0);
        for (int i = 0; i < 3; i++) f.mark(MarkerType.BLOCK, ox + 10, y + i, oz - 1, Face.SOUTH, "CONTOUR", Symbol.NONE, BLUE, 0);
        for (int i = 0; i < 3; i++) f.mark(MarkerType.BLOCK, ox + 7 + i, y, oz + 2, Face.UP, "DASHED", i == 1 ? Symbol.BREAK : Symbol.NONE, ORANGE, 0);
        f.mark(MarkerType.BLOCK, ox + 6, y, oz + 2, Face.UP, "SURFACE", Symbol.NONE, CYAN, 0);
        for (int i = 1; i <= 3; i++) f.mark(MarkerType.NUMBER, ox + i, y + 1, oz - 1, Face.SOUTH, "PRECISION", Symbol.NONE, PINK, i);
        f.mark(MarkerType.SYMBOL, ox + 5, y + 1, oz - 1, Face.SOUTH, "PRECISION", Symbol.SKULL, WHITE, 0);
        f.mark(MarkerType.SYMBOL, ox + 6, y + 1, oz - 1, Face.SOUTH, "PRECISION", Symbol.DANGER, RED, 0);
        f.mark(MarkerType.POINT, ox + 8, y + 1, oz - 1, Face.SOUTH, "PRECISION", Symbol.NONE, PURPLE, 0);
        f.route("CHEVRONS", CYAN, ox + 0.5, y + 1.01, oz + 4.5, ox + 5.5, y + 1.01, oz + 4.5, ox + 5.5, y + 1.01, oz + 3.5, ox + 10.5, y + 1.01, oz + 3.5);
        f.flush();
        ChalklineClient.get().frames(f);
    }

    private void places() {
        String[][] places = {{"stone_cave", "stone", "stone"}, {"grass", "grass_block", "oak_log"}, {"deepslate", "deepslate", "cobbled_deepslate"},
                {"snow", "snow_block", "packed_ice"}, {"sand", "sand", "sandstone"}, {"water", "sand", "prismarine"},
                {"dark_trap", "polished_blackstone_bricks", "polished_blackstone_bricks"}, {"redstone", "smooth_stone", "white_concrete"}};
        for (String[] p : places) {
            act(20, mc -> {
                command(mc, "time set noon");
                stage(mc, OVERWORLD, 0, 32, p[1], p[2], p[0].equals("water") ? "water" : p[0].contains("cave") || p[0].contains("dark") ? "roof" : "air");
                if (p[0].equals("redstone")) redstone(mc);
            });
            act(30, mc -> marks(new TestFrames(OVERWORLD), 0, 32, Y));
            shot("place_" + p[0], mc -> look(mc, 5.4, Y + 5.2, 41, 5.4, Y + 0.7, 33.5));
        }
        act(30, mc -> {
            stage(mc, OVERWORLD, 0, 32, "grass_block", "oak_log", "air");
            command(mc, "time set midnight");
        });
        shot("place_night", mc -> look(mc, 5.4, Y + 5.2, 41, 5.4, Y + 0.7, 33.5));
        for (String[] d : new String[][] {{"nether", "the_nether", "netherrack", "nether_bricks"}, {"end", "the_end", "end_stone", "purpur_block"}}) {
            String dim = "minecraft:" + d[1];
            act(200, mc -> {
                command(mc, "execute in " + dim + " run forceload add -16 16 31 63");
                command(mc, "execute in " + dim + " run tp @a 5 105 41 180 20");
            });
            act(60, mc -> {
                command(mc, "execute in " + dim + " run fill -8 98 24 18 112 46 air");
                stageAt(mc, dim, 0, 100, 32, d[2], d[3], "air");
            });
            act(20, mc -> marks(new TestFrames(dim), 0, 32, 100));
            shot("place_" + d[0], mc -> lookIn(mc, dim, 5.4, 105.2, 41, 5.4, 100.7, 33.5));
        }
    }

    private static void redstone(Minecraft mc) {
        String[] parts = {"5 1 1 redstone_wire", "6 1 1 repeater", "7 1 1 redstone_wire", "8 1 1 comparator", "9 1 1 redstone_lamp", "3 1 3 observer",
                "4 1 3 sticky_piston[facing=up]", "1 1 1 redstone_torch", "2 1 1 redstone_wire", "7 1 -0 lever[face=floor]", "2 1 3 hopper"};
        for (String p : parts) {
            String[] w = p.split(" ");
            command(mc, "setblock " + w[0] + " " + (Y + Integer.parseInt(w[1])) + " " + (32 + Integer.parseInt(w[2])) + " " + w[3]);
        }
    }

    /** Moves in steps far smaller than a pixel, so that anything unstable shows up as flicker between pictures. */
    private void motion() {
        act(40, mc -> stage(mc, OVERWORLD, 0, 32, "stone", "oak_planks", "air"));
        act(40, mc -> marks(new TestFrames(OVERWORLD), 0, 32, Y));
        for (int i = 0; i < 16; i++) {
            double t = i * 0.004;
            steps.add(new Step(mc -> look(mc, 5.4 + t, Y + 4.2 + t * 0.4, 41, 5.4 + t, Y + 0.7 + t * 0.4, 33.5), i == 0 ? 40 : 8, String.format(Locale.ROOT, "motion_%02d", i)));
        }
        // Walking away and strafing past
        for (int i = 0; i < 8; i++) {
            double d = 4 * Math.pow(1.45, i);
            steps.add(new Step(mc -> look(mc, 5.4 + d * 0.3, Y + 1.6 + d * 0.35, 34 + d, 5.4, Y + 0.7, 33.5), 15, "distance_" + i));
        }
    }

    // ---- Benchmark ----

    private interface Load {
        void fill(TestFrames f, Random r);
    }

    private void bench() {
        act(60, mc -> {
            mc.options.framerateLimit().set(260);
            mc.options.enableVsync().set(false);
            mc.options.renderDistance().set(8);
        });
        measure("0 nothing", (f, r) -> { });
        measure("1 single", (f, r) -> f.mark(MarkerType.BLOCK, 0, Y, 0, Face.UP, "CONTOUR", Symbol.WARNING, RED, 0));
        measure("100 independent", (f, r) -> scatter(f, r, 100, 20, Symbol.WARNING));
        measure("1000 independent", (f, r) -> scatter(f, r, 1000, 30, Symbol.WARNING));
        measure("10000 scattered", (f, r) -> scatter(f, r, 10_000, 90, Symbol.WARNING));
        measure("10000 connected", (f, r) -> {
            for (int x = 0; x < 100; x++) for (int z = 0; z < 100; z++) f.mark(MarkerType.BLOCK, x - 50, Y - 1, z - 50, Face.UP, "SURFACE", Symbol.NONE, GREEN, 0);
        });
        measure("8000 irregular connected", (f, r) -> {
            for (int x = 0; x < 128; x++) for (int z = 0; z < 128; z++) if (Math.sin(x * 0.4) + Math.cos(z * 0.3) + r.nextDouble() * 0.5 > 0.25) f.mark(MarkerType.BLOCK, x - 64, Y - 1, z - 64, Face.UP, "CONTOUR", Symbol.NONE, RED, 0);
        });
        measure("100000 stored", (f, r) -> scatter(f, r, 100_000, 1500, Symbol.WARNING));
        measure("2500 dense symbols", (f, r) -> {
            for (int x = 0; x < 50; x++) for (int z = 0; z < 50; z++) f.mark(MarkerType.SYMBOL, x - 25, Y - 1, z - 25, Face.UP, "PRECISION", Symbol.values()[1 + (x + z) % 19], WHITE, 0);
        });
        measure("0 nothing again", (f, r) -> { });
    }

    private static void scatter(TestFrames f, Random r, int n, int radius, Symbol s) {
        for (int i = 0; i < n; i++) f.mark(MarkerType.BLOCK, r.nextInt(radius * 2) - radius, Y - 1 + r.nextInt(3), r.nextInt(radius * 2) - radius, Face.UP, "CONTOUR", s, CYAN, 0);
    }

    private void measure(String name, Load load) {
        TestFrames[] f = new TestFrames[1];
        long[] built = new long[1];
        act(60, mc -> {
            look(mc, 0, Y + 14, 40, 0, Y, 0);
            f[0] = new TestFrames(OVERWORLD);
            load.fill(f[0], new Random(7));
            f[0].flush();
            ChalklineClient.get().frames(f[0]);
        });
        act(100, mc -> {
            built[0] = f[0].prepared;
            f[0].prepared = 0;
            f[0].timed = 0;
            f[0].times = new long[200_000];
        });
        act(2, mc -> {
            int n = f[0].timed;
            long[] t = Arrays.copyOf(f[0].times, n);
            f[0].times = null;
            long sum = 0;
            for (long v : t) sum += v;
            Arrays.sort(t);
            long quads = 0;
            for (Scene.Draw d : f[0].scene().draws()) quads += d.quads();
            double worst = 0;
            int tail = Math.max(1, n / 100);
            for (int i = n - tail; i < n; i++) worst += t[i];
            LOG.info(String.format(Locale.ROOT, "BENCH|%s|frames %d|avg %.4f ms|median %.4f ms|p99 %.4f ms|1%% low %.0f fps|cpu %.4f ms/frame|build %.1f ms|quads %d|draws %d|gpu memory %.1f KiB|heap %d MiB",
                    name, n, sum / 1e6 / n, t[n / 2] / 1e6, t[(int) (n * 0.99)] / 1e6, 1e9 / (worst / tail), f[0].prepared / 1e6 / n, built[0] / 1e6, quads,
                    f[0].scene().draws().size(), quads * Mesh.QUAD_BYTES / 1024.0, (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) >> 20));
        });
    }

    // ---- Helpers ----

    private static void stage(Minecraft mc, String dim, int ox, int oz, String floor, String wall, String air) {
        stageAt(mc, dim, ox, Y, oz, floor, wall, air);
    }

    private static void stageAt(Minecraft mc, String dim, int ox, int y, int oz, String floor, String wall, String air) {
        String in = "execute in " + dim + " run ";
        command(mc, in + String.format("fill %d %d %d %d %d %d air", ox - 6, y, oz - 4, ox + 16, y + 9, oz + 12));
        command(mc, in + String.format("fill %d %d %d %d %d %d %s", ox - 1, y, oz, ox + 11, y, oz + 2, floor));
        if (oz == 0) for (int x = 0; x <= 8; x += 2) command(mc, in + String.format("setblock %d %d %d %s", ox + x, y, oz + 4, floor));
        else command(mc, in + String.format("fill %d %d %d %d %d %d %s", ox - 1, y, oz + 3, ox + 11, y, oz + 5, floor));
        command(mc, in + String.format("fill %d %d %d %d %d %d %s", ox - 1, y, oz - 1, ox + 11, y + 2, oz - 1, wall));
        if (air.equals("water")) {
            command(mc, in + String.format("fill %d %d %d %d %d %d glass", ox - 2, y, oz - 1, ox + 12, y + 1, oz + 6));
            command(mc, in + String.format("fill %d %d %d %d %d %d %s", ox - 1, y, oz, ox + 11, y, oz + 5, floor));
            command(mc, in + String.format("fill %d %d %d %d %d %d water", ox - 1, y + 1, oz, ox + 11, y + 1, oz + 5));
            command(mc, in + String.format("fill %d %d %d %d %d %d %s", ox - 1, y, oz - 1, ox + 11, y + 2, oz - 1, wall));
        }
        if (air.equals("roof")) {
            command(mc, in + String.format("fill %d %d %d %d %d %d %s", ox - 2, y, oz - 2, ox + 12, y + 8, oz + 11, wall));
            command(mc, in + String.format("fill %d %d %d %d %d %d air", ox - 1, y + 1, oz, ox + 11, y + 7, oz + 10));
            command(mc, in + String.format("setblock %d %d %d torch", ox + 6, y + 1, oz + 5));
        }
    }

    private void act(int ticks, Consumer<Minecraft> action) {
        steps.add(new Step(action, ticks, null));
    }

    private void shot(String name, Consumer<Minecraft> action) {
        steps.add(new Step(action, 40, name));
    }

    private static void look(Minecraft mc, double x, double y, double z, double tx, double ty, double tz) {
        lookIn(mc, OVERWORLD, x, y, z, tx, ty, tz);
    }

    private static void lookIn(Minecraft mc, String dim, double x, double y, double z, double tx, double ty, double tz) {
        double dx = tx - x, dy = ty - y, dz = tz - z;
        aim(mc, dim, x, y, z, Math.toDegrees(Math.atan2(-dx, dz)), Math.toDegrees(-Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))));
    }

    private static void camera(Minecraft mc, double x, double y, double z, double yaw, double pitch) {
        aim(mc, OVERWORLD, x, y, z, yaw, pitch);
    }

    private static void aim(Minecraft mc, String dim, double x, double y, double z, double yaw, double pitch) {
        command(mc, String.format(Locale.ROOT, "execute in %s run tp @a %.4f %.4f %.4f %.4f %.4f", dim, x, y - 1.62, z, yaw, pitch));
    }

    private static void command(Minecraft mc, String command) {
        MinecraftServer server = mc.getSingleplayerServer();
        server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command));
    }

    @Override
    public List<Step> steps() {
        return steps;
    }
}
