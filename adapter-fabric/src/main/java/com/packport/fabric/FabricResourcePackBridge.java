package com.packport.fabric;

import com.packport.runtime.VirtualResourcePack;
import com.packport.runtime.VirtualResourcePackMetadata;

/**
 * Version-specific boundary for adding a virtual pack to Fabric/Minecraft.
 *
 * <p>The implementation is expected to adapt the target release's resource
 * pack provider API (or a narrowly scoped mixin) to this interface. The common
 * adapter never reaches into Minecraft classes.</p>
 *
 * <p>The metadata argument is the immutable snapshot for the installed pack.
 * A native pack-list integration should expose its optional source version as
 * the pack's original Minecraft version. It should suppress the vanilla red
 * incompatible-pack overlay only when
 * {@link VirtualResourcePackMetadata#suppressVanillaIncompatibilityOverlay()}
 * is true; ordinary packs must keep the client's default compatibility
 * behavior. This is deliberately not a separate GUI contract.</p>
 */
public interface FabricResourcePackBridge {
    Registration install(VirtualResourcePack pack, VirtualResourcePackMetadata metadata);

    interface Registration extends AutoCloseable {
        @Override
        void close();
    }
}
