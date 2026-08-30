package com.packport.fabric.target.v1144;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Java 8-compatible target-local virtual pack fixture.
 *
 * <p>It preserves the product contract needed by this historical launch
 * target: immutable resources, adapted-pack provenance, source version, and
 * adapted-only suppression of the vanilla incompatibility marker.</p>
 */
public final class TargetVirtualResourcePack {
    private static final String PACK_ID = "packport-1-14-4-runtime-smoke";
    private static final String SOURCE_VERSION = "1.8.9";
    private static final String SMOKE_RESOURCE_ID = "packport:runtime/smoke.txt";
    private static final byte[] SMOKE_CONTENT = "packport-1-14-4-runtime-ok"
            .getBytes(StandardCharsets.UTF_8);

    private final Map<String, byte[]> resources;

    private TargetVirtualResourcePack(Map<String, byte[]> resources) {
        Map<String, byte[]> snapshot = new LinkedHashMap<String, byte[]>();
        for (Map.Entry<String, byte[]> entry : resources.entrySet()) {
            snapshot.put(entry.getKey(), entry.getValue().clone());
        }
        this.resources = Collections.unmodifiableMap(snapshot);
    }

    public static TargetVirtualResourcePack createSmokePack() {
        Map<String, byte[]> resources = new LinkedHashMap<String, byte[]>();
        resources.put(SMOKE_RESOURCE_ID, SMOKE_CONTENT.clone());
        return new TargetVirtualResourcePack(resources);
    }

    public String packId() {
        return PACK_ID;
    }

    public String sourceMinecraftVersion() {
        return SOURCE_VERSION;
    }

    public boolean suppressVanillaIncompatibilityOverlay() {
        return true;
    }

    public String smokeResourceId() {
        return SMOKE_RESOURCE_ID;
    }

    public byte[] lookup(String resourceId) {
        byte[] content = resources.get(resourceId);
        return content == null ? null : content.clone();
    }

    public boolean readOnly() {
        return true;
    }

    public void assertSmokeContract() {
        if (!readOnly()) {
            throw new IllegalStateException("The target virtual pack must be read-only");
        }
        if (!suppressVanillaIncompatibilityOverlay()) {
            throw new IllegalStateException("Adapted pack must suppress the incompatibility marker");
        }
        if (!SOURCE_VERSION.equals(sourceMinecraftVersion())) {
            throw new IllegalStateException("Source version was not retained");
        }
        byte[] content = lookup(SMOKE_RESOURCE_ID);
        String actual = content == null ? null : new String(content, StandardCharsets.UTF_8);
        if (!"packport-1-14-4-runtime-ok".equals(actual)) {
            throw new IllegalStateException("Unexpected smoke resource content: " + actual);
        }
        if (lookup("packport:missing.txt") != null) {
            throw new IllegalStateException("Missing resources must not resolve");
        }
    }
}

