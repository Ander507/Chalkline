package dev.ander507.chalkline.mc;

import dev.ander507.chalkline.app.Action;
import dev.ander507.chalkline.app.Hit;
import dev.ander507.chalkline.app.Platform;
import dev.ander507.chalkline.model.Box;
import dev.ander507.chalkline.model.Face;
import dev.ander507.chalkline.ui.View;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class McPlatform implements Platform {
    private static final Logger LOG = LoggerFactory.getLogger("Chalkline");

    private final LoaderInfo loader;
    private final Keys keys;
    private final Screens screens = new Screens();

    McPlatform(LoaderInfo loader, Keys keys) {
        this.loader = loader;
        this.keys = keys;
    }

    @Override
    public Path configDir() {
        return loader.configDir();
    }

    @Override
    public String modVersion() {
        return loader.modVersion();
    }

    @Override
    public String minecraftVersion() {
        return GameCalls.minecraftVersion();
    }

    @Override
    public String loaderName() {
        return loader.loaderName();
    }

    @Override
    public String translate(String key, Object... args) {
        return I18n.get(key, args);
    }

    @Override
    public String keyName(Action action) {
        return keys.name(action);
    }

    @Override
    public Hit target(double reach) {
        Minecraft mc = Minecraft.getInstance();
        Entity camera = mc.getCameraEntity();
        ClientLevel level = mc.level;
        if (camera == null || level == null) return null;
        // An ordinary pick: outline shapes, no fluids, ends at the first block
        HitResult result = camera.pick(reach, GameCalls.partialTick(mc), false);
        if (!(result instanceof BlockHitResult hit) || result.getType() != HitResult.Type.BLOCK) return null;
        BlockPos pos = hit.getBlockPos();
        VoxelShape shape = level.getBlockState(pos).getShape(level, pos);
        Box box = Box.FULL;
        if (!shape.isEmpty()) {
            AABB b = shape.bounds();
            box = Box.of(b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ);
        }
        Vec3 at = hit.getLocation();
        return new Hit(GameCalls.dimension(level), pos.getX(), pos.getY(), pos.getZ(), Face.ALL[hit.getDirection().ordinal()],
                at.x, at.y, at.z, box, camera.getYRot());
    }

    @Override
    public Hit playerPosition() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return null;
        BlockPos pos = mc.player.blockPosition();
        return new Hit(GameCalls.dimension(mc.level), pos.getX(), pos.getY(), pos.getZ(), Face.UP,
                mc.player.getX(), mc.player.getY(), mc.player.getZ(), Box.FULL, mc.player.getYRot());
    }

    @Override
    public void open(View view) {
        screens.open(view);
    }

    @Override
    public void openControls(View back) {
        screens.openControls(back);
    }

    @Override
    public void openLink(String url, View back) {
        URI uri;
        try {
            uri = URI.create(url);
        } catch (IllegalArgumentException e) {
            log("Not a web address", e);
            return;
        }
        if (!"https".equalsIgnoreCase(uri.getScheme()) && !"http".equalsIgnoreCase(uri.getScheme())) return;
        screens.openLink(uri, back);
    }

    @Override
    public void openFolder(Path folder) {
        try {
            Files.createDirectories(folder);
            GameCalls.openPath(folder);
        } catch (IOException e) {
            log("Could not open the folder", e);
        }
    }

    @Override
    public void overlay(String text) {
        GameCalls.overlay(Component.literal(text));
    }

    @Override
    public void play(Sound sound) {
        GameCalls.play(sound);
    }

    @Override
    public String clipboard() {
        return Minecraft.getInstance().keyboardHandler.getClipboard();
    }

    @Override
    public void setClipboard(String text) {
        Minecraft.getInstance().keyboardHandler.setClipboard(text);
    }

    @Override
    public void log(String message, Throwable error) {
        if (error == null) LOG.info(message);
        else LOG.warn(message, error);
    }

    /** For Mod Menu and NeoForge's config button. */
    public Screen menuScreen(Screen parent) {
        return screens.capture(parent, () -> ChalklineClient.get().app().openMenu());
    }

    boolean noScreen() {
        return screens.none();
    }

    void tick() {
        screens.tick();
    }
}
