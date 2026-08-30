package com.packport.fabric.target.v1710;

import net.fabricmc.api.ModInitializer;

/**
 * Minimal real Legacy Fabric entrypoint for the 1.7.10 target.
 *
 * <p>This class deliberately has no dependency on newer Minecraft APIs. Its
 * purpose is to prove that the exact Legacy Fabric tuple can load a Packport
 * mod in the 1.7.10 runtime before version-specific pack-provider work is
 * added.</p>
 */
public final class PackportTargetMod implements ModInitializer {
    public static final String MOD_ID = "packport_1_7_10";
    public static final String SMOKE_MARKER = "PACKPORT_1_7_10_INITIALIZED";

    private static volatile boolean initialized;

    @Override
    public void onInitialize() {
        initialized = true;
        System.out.println(SMOKE_MARKER
                + ": Legacy Fabric target initialized (Minecraft 1.7.10, Loader 0.19.3, "
                + "Yarn build 603, Legacy Fabric API 1.13.5+1.7.10)");
    }

    /** Visible to a future in-game smoke harness without exposing mutable state. */
    public static boolean isInitialized() {
        return initialized;
    }
}
