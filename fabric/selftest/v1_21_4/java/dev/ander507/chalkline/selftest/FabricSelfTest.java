package dev.ander507.chalkline.selftest;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

/** Development only, started with {@code gradlew :fabric:runClientGameTest}. Fabric's own client tests begin with 1.21.4. */
public final class FabricSelfTest implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        TickedRun run = new TickedRun();
        if (run.wanted()) ClientTickEvents.END_CLIENT_TICK.register(run::tick);
    }
}
