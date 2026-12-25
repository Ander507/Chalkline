package dev.ander507.chalkline.app;

import dev.ander507.chalkline.ui.View;
import java.nio.file.Path;

/** What the shared code needs from Minecraft and the loader. Client thread only unless noted. */
public interface Platform {
    enum Sound { CLICK, PLACE, REMOVE, DENY }

    /** The loader's config folder; Chalkline uses the "chalkline" folder inside it on both loaders. */
    Path configDir();

    String modVersion();

    String minecraftVersion();

    /** "Fabric" or "NeoForge". */
    String loaderName();

    /** Translates with Minecraft's language system, arguments as %s. */
    String translate(String key, Object... args);

    /** Name of the key bound to an action, as shown in the controls menu; empty when unbound. */
    String keyName(Action action);

    /** Block surface under the crosshair within reach, or null. Must ignore fluids and never look past the first block. */
    Hit target(double reach);

    /** Block position of the player and its dimension id, or null outside a world. */
    Hit playerPosition();

    /** Opens a view, or closes the current screen when null. */
    void open(View view);

    /** Opens Minecraft's own controls screen, returning to the given view afterwards. */
    void openControls(View back);

    /** Opens a web page after Minecraft's usual confirmation. */
    void openLink(String url, View back);

    void openFolder(Path folder);

    /** Short text above the hotbar. */
    void overlay(String text);

    void play(Sound sound);

    String clipboard();

    void setClipboard(String text);

    /** Logs without coordinates or server addresses. Callable from any thread. */
    void log(String message, Throwable error);
}
