package dev.ander507.chalkline.selftest;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Development only, started with {@code gradlew :neoforge:runSelftest}. */
@Mod(value = "chalkline_selftest", dist = Dist.CLIENT)
public final class NeoForgeSelfTest {
    public NeoForgeSelfTest() {
        TickedRun run = new TickedRun();
        if (run.wanted()) NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> run.tick(Minecraft.getInstance()));
    }
}
