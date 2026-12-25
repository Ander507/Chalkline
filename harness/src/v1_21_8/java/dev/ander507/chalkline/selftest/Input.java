package dev.ander507.chalkline.selftest;

import net.minecraft.client.gui.screens.Screen;

/** Key presses as the game would send them. */
final class Input {
    private Input() { }

    static void press(Screen screen, int code, int letter, boolean ctrl) {
        screen.keyPressed(code, 0, ctrl ? 2 : 0);
    }

    static void release(Screen screen, int code, int letter) {
        screen.keyReleased(code, 0, 0);
    }

    static void type(Screen screen, char c) {
        screen.charTyped(c, 0);
    }
}
