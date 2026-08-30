package com.packport.runtime;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

/** A deterministic snapshot implementation of {@link VirtualResourcePack}. */
public final class ImmutableVirtualResourcePack implements VirtualResourcePack {
    private final String packId;
    private final VirtualResourcePackMetadata metadata;
    private final NavigableMap<ResourceId, VirtualResource> resources;

    /**
     * Takes a defensive snapshot of both the map and every byte array in it.
     */
    public ImmutableVirtualResourcePack(String packId, Map<ResourceId, byte[]> resources) {
        this(packId, resources, VirtualResourcePackMetadata.ordinary());
    }

    /**
     * Takes a defensive snapshot of both the map and every byte array in it.
     * The metadata is immutable and is retained as the pack's presentation
     * contract for its entire lifetime.
     */
    public ImmutableVirtualResourcePack(
            String packId,
            Map<ResourceId, byte[]> resources,
            VirtualResourcePackMetadata metadata
    ) {
        this.packId = requirePackId(packId);
        Objects.requireNonNull(resources, "resources");
        this.metadata = Objects.requireNonNull(metadata, "metadata");

        NavigableMap<ResourceId, VirtualResource> snapshot = new TreeMap<>();
        resources.forEach((id, content) -> {
            ResourceId checkedId = Objects.requireNonNull(id, "resource id");
            snapshot.put(checkedId, VirtualResource.of(checkedId, content));
        });
        this.resources = Collections.unmodifiableNavigableMap(snapshot);
    }

    @Override
    public String packId() {
        return packId;
    }

    @Override
    public VirtualResourcePackMetadata metadata() {
        return metadata;
    }

    @Override
    public Optional<VirtualResource> lookup(ResourceId id) {
        return Optional.ofNullable(resources.get(Objects.requireNonNull(id, "id")));
    }

    @Override
    public Set<String> namespaces() {
        Set<String> namespaces = resources.keySet().stream()
                .map(ResourceId::namespace)
                .collect(java.util.stream.Collectors.toCollection(java.util.TreeSet::new));
        return Collections.unmodifiableSet(namespaces);
    }

    @Override
    public List<ResourceId> list(String namespace, String pathPrefix) {
        String checkedNamespace = ResourceId.requireNamespace(namespace);
        String checkedPrefix = normalizePrefix(pathPrefix);
        String descendantPrefix = checkedPrefix.isEmpty() ? "" : checkedPrefix + "/";

        List<ResourceId> result = new ArrayList<>();
        for (ResourceId id : resources.keySet()) {
            if (id.namespace().equals(checkedNamespace)
                    && (checkedPrefix.isEmpty()
                    || id.path().equals(checkedPrefix)
                    || id.path().startsWith(descendantPrefix))) {
                result.add(id);
            }
        }
        return List.copyOf(result);
    }

    private static String requirePackId(String packId) {
        Objects.requireNonNull(packId, "packId");
        if (packId.isBlank()) {
            throw new IllegalArgumentException("packId must not be blank");
        }
        return packId;
    }

    private static String normalizePrefix(String pathPrefix) {
        if (pathPrefix == null || pathPrefix.isEmpty()) {
            return "";
        }
        String prefix = pathPrefix;
        while (prefix.endsWith("/")) {
            prefix = prefix.substring(0, prefix.length() - 1);
        }
        if (prefix.isEmpty()) {
            return "";
        }
        // Validate the prefix as a path by appending a safe terminal segment.
        ResourceId.requirePath(prefix + "/__packport_prefix__");
        return prefix;
    }
}
