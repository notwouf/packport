package com.packport.fabric.target.v1144;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.MinecraftServer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Real Fabric entrypoint for the isolated Minecraft 1.14.4 target.
 *
 * <p>This target cannot compile the current common runtime contract because
 * that module uses Java 17 APIs while the official 1.14.4 tuple targets Java
 * 8. {@link TargetVirtualResourcePack} is therefore a small Java-8-compatible
 * compatibility fixture kept inside this target only. The newer targets and
 * the root tests remain the authorities for the shared implementation.</p>
 */
public final class PackportTargetMod implements ModInitializer {
    public static final String MOD_ID = "packport_1_14_4";
    private static final Logger LOGGER = LogManager.getLogger(MOD_ID);

    private static final TargetVirtualResourcePack RUNTIME_PACK =
            TargetVirtualResourcePack.createSmokePack();

    @Override
    public void onInitialize() {
        RUNTIME_PACK.assertSmokeContract();
        LOGGER.info("Packport 1.14.4 target initialized: packId={}, sourceMinecraftVersion={}, "
                        + "suppressVanillaIncompatibilityOverlay={}, resource={}",
                RUNTIME_PACK.packId(),
                RUNTIME_PACK.sourceMinecraftVersion(),
                RUNTIME_PACK.suppressVanillaIncompatibilityOverlay(),
                RUNTIME_PACK.smokeResourceId());

        ServerLifecycleEvents.SERVER_STARTED.register(PackportTargetMod::onServerStarted);
    }

    public static TargetVirtualResourcePack runtimePack() {
        return RUNTIME_PACK;
    }

    private static void onServerStarted(MinecraftServer server) {
        try {
            RUNTIME_PACK.assertSmokeContract();
            SmokeMarker.write("server", RUNTIME_PACK);
            LOGGER.info("PACKPORT_SERVER_SMOKE_OK");
            if (SmokeMarker.autoStopEnabled()) {
                // Minecraft 1.14.4 can leave chunk-worker tasks alive after
                // close(), and its launcher may delay System.exit while those
                // workers drain. The hard stop is strictly smoke-only and is
                // performed after the marker has been closed; normal servers
                // never set this property.
                Runtime.getRuntime().halt(0);
            }
        } catch (RuntimeException exception) {
            SmokeMarker.writeFailure("server", exception);
            throw exception;
        }
    }
}
