package com.packport.runtime;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Loader-neutral, read-only view of resources supplied by Packport.
 *
 * <p>There is deliberately no write, delete, or replace method. A loader
 * adapter may use the view to implement its version-specific resource-pack
 * provider, but it cannot mutate the source pack through this contract.</p>
 */
public interface VirtualResourcePack extends AutoCloseable {
    String packId();

    /**
     * Stable immutable metadata consumed by the native pack-list integration.
     * Implementations that do not provide Packport metadata remain ordinary
     * packs and therefore retain vanilla compatibility behavior.
     */
    default VirtualResourcePackMetadata metadata() {
        return VirtualResourcePackMetadata.ordinary();
    }

    Optional<VirtualResource> lookup(ResourceId id);

    /** Returns all namespaces exposed by this pack in deterministic order. */
    Set<String> namespaces();

    /**
     * Lists resources in deterministic order. An empty prefix lists the whole
     * namespace; a non-empty prefix matches the exact path or descendants.
     */
    List<ResourceId> list(String namespace, String pathPrefix);

    default boolean readOnly() {
        return true;
    }

    @Override
    default void close() {
        // Most virtual packs do not own external resources. Loader bridges may
        // still use close() as their lifecycle boundary.
    }
}
