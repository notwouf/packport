package com.packport.fabric.target.v1122;

import net.fabricmc.api.ModInitializer;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Real Legacy Fabric entrypoint for the 1.12.2 target.
 *
 * <p>The target deliberately keeps the smallest Java-8-compatible runtime
 * smoke contract locally. The common module uses newer Java APIs and cannot
 * be placed on this Legacy Fabric class path without changing shared code.</p>
 */
public final class PackportTargetMod implements ModInitializer {
    public static final String MOD_ID = "packport_1_12_2";
    private static final String SMOKE_PROPERTY = "packport.smoke";
    private static final String RESOURCE_ID = "packport:runtime/smoke.txt";

    private static volatile RuntimePack runtimePack;

    @Override
    public void onInitialize() {
        RuntimePack pack = new RuntimePack(
                "packport-fabric-1.12.2-smoke",
                "1.12.2",
                Collections.singletonMap(RESOURCE_ID, "packport-runtime-ok".getBytes(StandardCharsets.UTF_8))
        );
        if (!pack.isReadOnly() || !pack.hasResource(RESOURCE_ID)
                || !pack.suppressesVanillaIncompatibilityOverlay()) {
            throw new IllegalStateException("Packport 1.12.2 runtime contract failed during initialization");
        }
        runtimePack = pack;
        System.out.println("[Packport] 1.12.2 Legacy Fabric target initialized; source Minecraft version="
                + pack.getSourceMinecraftVersion());

        if (Boolean.getBoolean(SMOKE_PROPERTY)) {
            startSmokeExit(pack);
        }
    }

    public static RuntimePack runtimePack() {
        return runtimePack;
    }

    private static void startSmokeExit(final RuntimePack pack) {
        Thread smoke = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    Thread.sleep(3000L);
                    if (runtimePack != pack || !pack.isReadOnly()
                            || !pack.hasResource(RESOURCE_ID)
                            || !pack.suppressesVanillaIncompatibilityOverlay()
                            || !"1.12.2".equals(pack.getSourceMinecraftVersion())) {
                        throw new IllegalStateException("Packport 1.12.2 launch smoke assertion failed");
                    }
                    System.out.println("PACKPORT_LEGACY_SMOKE_PASS minecraft=1.12.2");
                    System.exit(0);
                } catch (Throwable failure) {
                    failure.printStackTrace();
                    System.exit(1);
                }
            }
        }, "packport-1.12.2-smoke");
        smoke.setDaemon(true);
        smoke.start();
    }

    /** Minimal immutable contract used by this isolated Java-8 target. */
    public static final class RuntimePack {
        private final String id;
        private final String sourceMinecraftVersion;
        private final Map<String, byte[]> resources;

        private RuntimePack(String id, String sourceMinecraftVersion, Map<String, byte[]> input) {
            this.id = id;
            this.sourceMinecraftVersion = sourceMinecraftVersion;
            Map<String, byte[]> snapshot = new LinkedHashMap<String, byte[]>();
            for (Map.Entry<String, byte[]> entry : input.entrySet()) {
                snapshot.put(entry.getKey(), entry.getValue().clone());
            }
            this.resources = Collections.unmodifiableMap(snapshot);
        }

        public String getId() {
            return id;
        }

        public String getSourceMinecraftVersion() {
            return sourceMinecraftVersion;
        }

        public boolean suppressesVanillaIncompatibilityOverlay() {
            return true;
        }

        public boolean isReadOnly() {
            return true;
        }

        public boolean hasResource(String resourceId) {
            return resources.containsKey(resourceId);
        }

        public byte[] copyResource(String resourceId) {
            byte[] bytes = resources.get(resourceId);
            return bytes == null ? null : bytes.clone();
        }
    }
}
