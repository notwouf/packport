package com.packport.runtime;

import java.util.Objects;
import java.util.Optional;

/**
 * Immutable presentation and compatibility metadata for a virtual pack.
 *
 * <p>This is data for the loader's existing resource-pack integration, not a
 * GUI model. A native pack-list implementation may show
 * {@link #sourceMinecraftVersion()} when present. Only
 * {@link ResourcePackOrigin#PACKPORT_ADAPTED} requests suppression of the
 * vanilla incompatible-pack overlay; ordinary packs retain the client's
 * default behavior.</p>
 */
public record VirtualResourcePackMetadata(
        ResourcePackOrigin origin,
        Optional<MinecraftVersion> sourceMinecraftVersion
) {
    public VirtualResourcePackMetadata {
        Objects.requireNonNull(origin, "origin");
        Objects.requireNonNull(sourceMinecraftVersion, "sourceMinecraftVersion");
    }

    /** Metadata for a pack that must keep vanilla compatibility behavior. */
    public static VirtualResourcePackMetadata ordinary() {
        return new VirtualResourcePackMetadata(ResourcePackOrigin.ORDINARY, Optional.empty());
    }

    /** Metadata for a Packport pack whose original version is not available. */
    public static VirtualResourcePackMetadata packportAdapted() {
        return new VirtualResourcePackMetadata(ResourcePackOrigin.PACKPORT_ADAPTED, Optional.empty());
    }

    /** Metadata for a Packport pack with a known original Minecraft version. */
    public static VirtualResourcePackMetadata packportAdaptedFrom(String sourceMinecraftVersion) {
        return packportAdaptedFrom(MinecraftVersion.of(sourceMinecraftVersion));
    }

    /** Metadata for a Packport pack with a validated original Minecraft version. */
    public static VirtualResourcePackMetadata packportAdaptedFrom(MinecraftVersion sourceMinecraftVersion) {
        return new VirtualResourcePackMetadata(
                ResourcePackOrigin.PACKPORT_ADAPTED,
                Optional.of(Objects.requireNonNull(sourceMinecraftVersion, "sourceMinecraftVersion"))
        );
    }

    /**
     * Whether the native loader integration must suppress its incompatible
     * pack marker for this Packport-provided pack.
     */
    public boolean suppressVanillaIncompatibilityOverlay() {
        return origin == ResourcePackOrigin.PACKPORT_ADAPTED;
    }
}
