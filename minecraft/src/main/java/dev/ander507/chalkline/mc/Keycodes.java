package dev.ander507.chalkline.mc;

import com.mojang.blaze3d.platform.InputConstants;
import dev.ander507.chalkline.ui.Key;

/** Raw key codes to {@link Key}, only through Minecraft's constants since their values change between versions. */
public final class Keycodes {
    private Keycodes() { }

    /** Everything except letters. */
    public static Key special(int code) {
        if (code == InputConstants.KEY_ESCAPE) return Key.ESCAPE;
        if (code == InputConstants.KEY_RETURN || code == InputConstants.KEY_NUMPADENTER) return Key.ENTER;
        if (code == InputConstants.KEY_TAB) return Key.TAB;
        if (code == InputConstants.KEY_BACKSPACE) return Key.BACKSPACE;
        if (code == InputConstants.KEY_DELETE) return Key.DELETE;
        if (code == InputConstants.KEY_LEFT) return Key.LEFT;
        if (code == InputConstants.KEY_RIGHT) return Key.RIGHT;
        if (code == InputConstants.KEY_UP) return Key.UP;
        if (code == InputConstants.KEY_DOWN) return Key.DOWN;
        if (code == InputConstants.KEY_HOME) return Key.HOME;
        if (code == InputConstants.KEY_END) return Key.END;
        if (code == InputConstants.KEY_PAGEUP) return Key.PAGE_UP;
        if (code == InputConstants.KEY_PAGEDOWN) return Key.PAGE_DOWN;
        if (code == InputConstants.KEY_SPACE) return Key.SPACE;
        return Key.OTHER;
    }
}
