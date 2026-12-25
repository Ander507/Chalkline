package dev.ander507.chalkline.selftest;

import net.minecraft.client.InactivityFpsLimit;
import net.minecraft.client.Minecraft;

/** Without input the game slows down after a while, which would spoil frame timings and moving pictures. */
final class FullSpeed {
    private FullSpeed() { }

    static void keep(Minecraft mc) {
        mc.options.inactivityFpsLimit().set(InactivityFpsLimit.MINIMIZED);
    }
}
