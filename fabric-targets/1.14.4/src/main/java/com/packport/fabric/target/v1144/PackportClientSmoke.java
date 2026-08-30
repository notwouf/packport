package com.packport.fabric.target.v1144;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.concurrent.atomic.AtomicInteger;

/** Client launch smoke for the pre-GameTest 1.14.4 target. */
public final class PackportClientSmoke implements ClientModInitializer {
    private static final Logger LOGGER = LogManager.getLogger(PackportTargetMod.MOD_ID);

    @Override
    public void onInitializeClient() {
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
            try {
                PackportTargetMod.runtimePack().assertSmokeContract();
                SmokeMarker.write("client", PackportTargetMod.runtimePack());
                LOGGER.info("PACKPORT_CLIENT_SMOKE_OK");
            } catch (RuntimeException exception) {
                SmokeMarker.writeFailure("client", exception);
                throw exception;
            }
        });

        if (SmokeMarker.autoStopEnabled()) {
            AtomicInteger ticks = new AtomicInteger();
            ClientTickEvents.END_CLIENT_TICK.register(client -> {
                if (ticks.incrementAndGet() >= 5) {
                    client.stop();
                }
            });
        }
    }
}

