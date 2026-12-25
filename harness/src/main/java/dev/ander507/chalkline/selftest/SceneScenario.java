package dev.ander507.chalkline.selftest;

import com.mojang.blaze3d.platform.InputConstants;
import dev.ander507.chalkline.app.Action;
import dev.ander507.chalkline.app.Hit;
import dev.ander507.chalkline.mc.ChalklineClient;
import dev.ander507.chalkline.mc.FrameSource;
import dev.ander507.chalkline.model.Box;
import dev.ander507.chalkline.model.Face;
import dev.ander507.chalkline.model.MarkerType;
import dev.ander507.chalkline.model.Symbol;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.phys.AABB;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Marks on different block shapes, some behind a wall, glass or water, on the flat world (ground surface at y = -60),
 * once near the origin and once ten million blocks away. Then the screen adapter.
 */
final class SceneScenario implements Scenario {
    private static final Logger LOG = LoggerFactory.getLogger("Chalkline selftest");
    private static final int Y = -60;
    private static final int FAR = 10_000_000;

    private final List<Step> steps = new ArrayList<>();
    private final TestView view = new TestView();
    private FrameSource real;

    SceneScenario() {
        act(20, mc -> {
            mc.gui.setScreen(null);
            // Same picture every run: fixed field of view, no moving clouds, no HUD or chat
            mc.options.fov().set(70);
            mc.options.fovEffectScale().set(0.0);
            mc.options.cloudStatus().set(CloudStatus.OFF);
            if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
            command(mc, "gamemode spectator @a");
            command(mc, "time set noon");
            command(mc, "weather clear");
        });
        act(1, mc -> real = ChalklineClient.get().frames());
        scene(0);
        shot("1_front", mc -> camera(mc, 0.5, -58.6, 0.5, 0, 16));
        shot("2_water_glass", mc -> camera(mc, 6.5, -58.2, 2.8, 12, 20));
        shot("3_behind_wall", mc -> camera(mc, -7.5, -58.4, 14.5, 180, 16));
        shot("4_side", mc -> camera(mc, -13.5, -57.0, 2.5, -55, 20));
        act(10, mc -> camera(mc, -1.5, -58.5, 4.5, 0, 20));
        act(5, mc -> {
            Hit hit = ChalklineClient.get().platform().target(8);
            LOG.info("target: {}", hit);
            check(hit != null && hit.x() == -2 && hit.y() == Y && hit.z() == 8 && hit.box().y1() == 0.5f, "crosshair target on the slab, with its shape");
        });
        act(5, mc -> camera(mc, 0.5, 40, 0.5, 0, -60));
        act(2, mc -> check(ChalklineClient.get().platform().target(8) == null, "no target when looking at the sky"));

        scene(FAR);
        shot("5_far_coordinates", mc -> camera(mc, FAR + 0.5, -58.6, 0.5, 0, 16));

        act(10, mc -> {
            camera(mc, 0.5, -58.6, 0.5, 0, 16);
            ChalklineClient.get().platform().open(view);
        });
        steps.add(new Step(mc -> { }, 10, "6_screen"));
        act(2, mc -> {
            var screen = mc.gui.screen();
            screen.keyPressed(new KeyEvent(InputConstants.KEY_Z, 'z', 64, false));
            screen.keyPressed(new KeyEvent(InputConstants.KEY_LEFT, 0, 0, false));
            screen.charTyped(new CharacterEvent('q'));
            screen.keyReleased(new KeyEvent(InputConstants.KEY_J, 'j', 0, false));
            screen.keyPressed(new KeyEvent(InputConstants.KEY_ESCAPE, 27, 0, false));
        });
        act(5, mc -> {
            LOG.info("view events: {}", view.events);
            check(mc.gui.screen() == null, "escape closes the screen");
            check(Collections.frequency(view.events, "closed") == 1, "closed exactly once");
            check(view.events.contains("key Z ctrl") && view.events.contains("key LEFT"), "keys translated");
            check(view.events.contains("released MARK"), "release of a bound key reported");
        });

        // The real mod, without the test frames: mark the slab the way the key does, then open its menu
        act(10, mc -> {
            ChalklineClient.get().frames(real);
            mc.gui.hud.toggle();
            camera(mc, -1.5, -58.5, 4.5, 0, 20);
        });
        act(10, mc -> ChalklineClient.get().app().press(Action.MARK));
        steps.add(new Step(mc -> { }, 20, "7_real_mod_mark"));
        act(10, mc -> ChalklineClient.get().app().openMenu());
        steps.add(new Step(mc -> { }, 20, "8_real_mod_menu"));
        act(5, mc -> mc.gui.setScreen(null));
    }

    @Override
    public List<Step> steps() {
        return steps;
    }

    private void act(int ticks, java.util.function.Consumer<Minecraft> action) {
        steps.add(new Step(action, ticks, null));
    }

    private void shot(String name, java.util.function.Consumer<Minecraft> action) {
        steps.add(new Step(action, 40, name));
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError("Self test failed: " + what);
        LOG.info("ok: {}", what);
    }

    private static void camera(Minecraft mc, double x, double y, double z, float yaw, float pitch) {
        // Spectators are placed by their feet, the camera sits 1.62 above
        command(mc, String.format(java.util.Locale.ROOT, "tp @a %.3f %.3f %.3f %.1f %.1f", x, y - 1.62, z, yaw, pitch));
    }

    private static void command(Minecraft mc, String command) {
        MinecraftServer server = mc.getSingleplayerServer();
        server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command));
    }

    /** Builds the blocks around x = ox and, once the client has them, installs the matching marks. */
    private void scene(int ox) {
        act(200, mc -> {
            camera(mc, ox + 0.5, -57, 0.5, 0, 20);
            // setblock silently does nothing in chunks the server has not loaded yet
            command(mc, "forceload add " + (ox - 16) + " -16 " + (ox + 16) + " 31");
        });
        act(60, mc -> {
            set(mc, ox - 4, Y, "stone");
            set(mc, ox - 2, Y, "stone_slab");
            set(mc, ox, Y, "oak_stairs[facing=south]");
            set(mc, ox + 2, Y, "oak_fence");
            set(mc, ox + 4, Y, "stone");
            command(mc, "setblock " + (ox + 4) + " " + Y + " 6 glass");
            set(mc, ox + 6, Y, "stone");
            command(mc, "setblock " + (ox + 5) + " " + Y + " 7 barrier");
            command(mc, "setblock " + (ox + 7) + " " + Y + " 7 barrier");
            command(mc, "setblock " + (ox + 6) + " " + Y + " 6 barrier");
            command(mc, "setblock " + (ox + 6) + " " + Y + " 7 water");
            command(mc, "setblock " + (ox - 7) + " " + Y + " 10 stone_bricks");
            command(mc, "fill " + (ox - 9) + " " + Y + " 8 " + (ox - 6) + " " + (Y + 2) + " 8 cobblestone");
        });
        act(20, mc -> {
            TestFrames frames = new TestFrames();
            frames.marker(MarkerType.BLOCK, ox - 4, Y, 8, Face.NORTH, box(mc, ox - 4, 8), 0x22C55E, Symbol.NONE, "Block \u00a74not <red>", 0);
            frames.marker(MarkerType.BLOCK, ox - 2, Y, 8, Face.NORTH, box(mc, ox - 2, 8), 0x3B82F6, Symbol.NONE, "Slab", 0);
            frames.marker(MarkerType.FACE, ox, Y, 8, Face.NORTH, box(mc, ox, 8), 0xEF4444, Symbol.ARROW, "Face", 0);
            frames.marker(MarkerType.BLOCK, ox + 2, Y, 8, Face.NORTH, box(mc, ox + 2, 8), 0xF59E0B, Symbol.NONE, "Fence", 0);
            frames.marker(MarkerType.SYMBOL, ox + 4, Y, 8, Face.NORTH, Box.FULL, 0xA855F7, Symbol.SKULL, "Behind glass", 0);
            frames.marker(MarkerType.NUMBER, ox + 6, Y, 8, Face.NORTH, Box.FULL, 0xEC4899, Symbol.NONE, "Behind water", 42);
            frames.marker(MarkerType.POINT, ox - 4, Y, 8, Face.UP, Box.FULL, 0xFFFFFF, Symbol.NONE, "Point", 0);
            frames.marker(MarkerType.BLOCK, ox - 7, Y, 10, Face.NORTH, Box.FULL, 0x06B6D4, Symbol.WARNING, "Hidden", 0);
            frames.route(0x84CC16, ox - 4.5, Y + 0.05, 5.5, ox + 0.5, Y + 0.05, 6.5, ox + 3.5, Y + 0.05, 5.5, ox - 7.5, Y + 0.6, 11.5);
            ChalklineClient.get().frames(frames);
        });
    }

    private static void set(Minecraft mc, int x, int y, String block) {
        command(mc, "setblock " + x + " " + y + " 8 " + block);
    }

    private static Box box(Minecraft mc, int x, int z) {
        BlockPos pos = new BlockPos(x, Y, z);
        var shape = mc.level.getBlockState(pos).getShape(mc.level, pos);
        check(!shape.isEmpty(), "block placed at " + x);
        AABB b = shape.bounds();
        return Box.of(b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ);
    }
}
