package dev.ander507.chalkline.mc;

import dev.ander507.chalkline.ui.View;
import java.net.URI;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;

/** Opens and replaces screens on behalf of the shared interface. */
final class Screens {
    /** A Chalkline screen that stepped aside for a vanilla one and will come back. */
    private ChalklineScreen suspended;

    /** While a config screen is being built for a mod list: the screen to return to, and what was opened. */
    private Screen menuParent;
    private boolean capturing;
    private ChalklineScreen captured;

    private static Screen current() {
        return Minecraft.getInstance().gui.screen();
    }

    private static void show(Screen screen) {
        Minecraft.getInstance().gui.setScreen(screen);
    }

    boolean none() {
        return current() == null;
    }

    void open(View view) {
        Screen parent = current() instanceof ChalklineScreen screen ? screen.parent() : null;
        if (capturing) {
            if (view != null) captured = new ChalklineScreen(view, menuParent);
        } else if (view == null) {
            show(parent);
        } else if (!(current() instanceof ChalklineScreen screen && screen.view() == view)) {
            show(new ChalklineScreen(view, parent));
        }
    }

    /** The screen a mod list should show: whatever {@code openMenu} opens, returning to the list when closed. */
    Screen capture(Screen parent, Runnable openMenu) {
        capturing = true;
        menuParent = parent;
        captured = null;
        try {
            openMenu.run();
        } finally {
            capturing = false;
        }
        Screen result = captured != null ? captured : parent;
        captured = null;
        menuParent = null;
        return result;
    }

    void openControls(View back) {
        show(new KeyBindsScreen(stepAside(back), Minecraft.getInstance().options));
    }

    void openLink(URI uri, View back) {
        Screen parent = stepAside(back);
        show(new ConfirmLinkScreen(confirmed -> {
            if (confirmed) GameCalls.openUri(uri);
            show(parent);
        }, uri, true));
    }

    /** The screen to come back to. An open view is kept alive, so it is not told that it was closed. */
    private Screen stepAside(View back) {
        if (back == null) return current();
        if (current() instanceof ChalklineScreen screen && screen.view() == back) {
            screen.suspend();
            suspended = screen;
        } else {
            suspended = new ChalklineScreen(back, null);
        }
        return suspended;
    }

    /** Closes a suspended view that will never be returned to, for example after a disconnect. */
    void tick() {
        if (suspended == null) return;
        Screen now = current();
        if (now == suspended) {
            suspended = null;
        } else if (now == null || now instanceof TitleScreen) {
            suspended.discard();
            suspended = null;
        }
    }
}
