package com.packport.fabric.target.v262;

import com.packport.runtime.ImmutableVirtualResourcePack;
import com.packport.runtime.ResourceId;
import com.packport.runtime.VirtualResourcePack;
import com.packport.runtime.VirtualResourcePackMetadata;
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
 * Minimal real Fabric entrypoint for the isolated 26.2 target.
 *
 * <p>This target compiles the shared loader-neutral contract directly. The
 * target-specific native provider/list hook remains a separate integration
 * boundary and is not claimed by this smoke target.</p>
 */
public final class PackportTargetMod implements ModInitializer {
    public static final String MOD_ID = "packport_26_2";
    public static final String PACK_ID = "packport-runtime-26-2";
    private static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    private static final ResourceId SMOKE_RESOURCE = ResourceId.of("packport", "runtime/smoke.txt");

    private static volatile VirtualResourcePack runtimePack;

    @Override
    public void onInitialize() {
        ImmutableVirtualResourcePack pack = new ImmutableVirtualResourcePack(
                "packport-fabric-26.2-smoke",
                Map.of(SMOKE_RESOURCE, "packport-runtime-26.2-ok".getBytes(StandardCharsets.UTF_8)),
                VirtualResourcePackMetadata.packportAdaptedFrom("1.8.9")
        );
        runtimePack = pack;
        LOGGER.info("Packport 26.2 target initialized with {} runtime resource",
                pack.list("packport", "runtime").size());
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
