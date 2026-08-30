package com.packport.fabric.target.v1214;

import com.packport.runtime.ImmutableVirtualResourcePack;
import com.packport.runtime.ResourceId;
import com.packport.runtime.VirtualResourcePackMetadata;
import com.packport.runtime.VirtualResourcePack;
import net.fabricmc.api.ModInitializer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.flag.FeatureFlagSet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Minimal real Fabric entrypoint for the 1.21.4 target.
 *
 * <p>The entrypoint builds the same loader-neutral virtual-pack contract used
 * by the root runtime module. The GameTest source set verifies that Fabric
 * loaded this class and that the contract is usable inside Minecraft.</p>
 */
public final class PackportTargetMod implements ModInitializer {
    public static final String MOD_ID = "packport_1_21_4";
    public static final String PACK_ID = "packport-runtime-1-21-4";
    private static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    private static final ResourceId SMOKE_RESOURCE = ResourceId.of("packport", "runtime/smoke.txt");

    private static volatile VirtualResourcePack runtimePack;

    @Override
    public void onInitialize() {
        ImmutableVirtualResourcePack pack = new ImmutableVirtualResourcePack(
                "packport-fabric-1.21.4-smoke",
                Map.of(SMOKE_RESOURCE, "packport-runtime-ok".getBytes(StandardCharsets.UTF_8)),
                VirtualResourcePackMetadata.packportAdaptedFrom("1.8.9")
        );
        runtimePack = pack;
        LOGGER.info("Packport 1.21.4 target initialized with {} runtime resource", pack.list("packport", "runtime").size());
    }

    static VirtualResourcePack runtimePack() {
        return runtimePack;
    }

    static ResourceId smokeResource() {
        return SMOKE_RESOURCE;
    }

    /** Builds the pack object consumed by Minecraft's native pack repository. */
    public static Pack createNativePack() {
        VirtualResourcePack pack = runtimePack;
        if (pack == null) {
            return null;
        }

        PackLocationInfo location = new PackLocationInfo(
                PACK_ID,
                Component.literal("Packport adapted pack"),
                PackSource.DEFAULT,
                Optional.empty()
        );
        Pack.Metadata metadata = new Pack.Metadata(
                Component.literal("Packport source Minecraft version: "
                        + pack.metadata().sourceMinecraftVersion().map(version -> version.value()).orElse("unknown")),
                PackCompatibility.COMPATIBLE,
                FeatureFlagSet.of(),
                List.of()
        );
        PackSelectionConfig selection = new PackSelectionConfig(false, Pack.Position.TOP, false);
        Pack.ResourcesSupplier resources = new Pack.ResourcesSupplier() {
            @Override
            public net.minecraft.server.packs.PackResources openPrimary(PackLocationInfo ignored) {
                return new PackportVirtualPackResources(pack, location);
            }

            @Override
            public net.minecraft.server.packs.PackResources openFull(
                    PackLocationInfo ignored,
                    Pack.Metadata ignoredMetadata
            ) {
                return new PackportVirtualPackResources(pack, location);
            }
        };
        return new Pack(location, resources, metadata, selection);
    }
}
