package dev.ander507.chalkline.mc;

import com.mojang.blaze3d.Blaze3D;
import dev.ander507.chalkline.app.Platform;
import java.net.URI;
import java.nio.file.Path;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/** One-line calls into Minecraft that have moved or been renamed between versions. */
final class GameCalls {
    private GameCalls() { }

    static String minecraftVersion() {
        return SharedConstants.getCurrentVersion().name();
    }

    static String dimension(ClientLevel level) {
        return level.dimension().identifier().toString();
    }

    static float partialTick(Minecraft mc) {
        return mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
    }

    static void overlay(Component text) {
        Minecraft.getInstance().gui.hud.setOverlayMessage(text, false);
    }

    static void openPath(Path path) {
        Blaze3D.openPath(path);
    }

    static void openUri(URI uri) {
        Blaze3D.openUri(uri);
    }

    static void play(Platform.Sound sound) {
        SoundEvent event = switch (sound) {
            case CLICK -> SoundEvents.UI_BUTTON_CLICK.value();
            case PLACE -> SoundEvents.ITEM_FRAME_ADD_ITEM;
            case REMOVE -> SoundEvents.ITEM_FRAME_REMOVE_ITEM;
            case DENY -> SoundEvents.NOTE_BLOCK_BASS.value();
        };
        float pitch = switch (sound) {
            case CLICK -> 1.4f;
            case PLACE -> 1.2f;
            case REMOVE -> 0.9f;
            case DENY -> 0.6f;
        };
        // Interface sounds: heard only by this player, nothing is sent anywhere
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(event), pitch, 0.25f));
    }
}
