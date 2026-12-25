package dev.ander507.chalkline.selftest;

import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.gui.screens.Screen;

/** Key presses as the game would send them. */
final class Input {
    private Input() { }

    static void press(Screen screen, int code, int letter, boolean ctrl) {
        screen.keyPressed(new KeyEvent(code, letter, ctrl ? 64 : 0, false));
    }

    static void release(Screen screen, int code, int letter) {
        screen.keyReleased(new KeyEvent(code, letter, 0, false));
    }

    static void type(Screen screen, char c) {
        screen.charTyped(new CharacterEvent(c));
    }
}
