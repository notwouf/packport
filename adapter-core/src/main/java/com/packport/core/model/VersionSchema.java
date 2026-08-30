package com.packport.core.model;

import java.util.List;
import java.util.Map;
import java.util.Objects;

public record VersionSchema(
        int schemaVersion,
        VersionId minecraftVersion,
        VersionKind kind,
        int packFormat,
        SchemaProvenance provenance,
        Map<ResourceCategory, String> textureDirectories,
        List<LogicalResource> resources
) {
    public VersionSchema {
        if (schemaVersion < 1) {
            throw new IllegalArgumentException("schemaVersion must be positive");
        }
        Objects.requireNonNull(minecraftVersion, "minecraftVersion");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(provenance, "provenance");
        textureDirectories = textureDirectories == null ? Map.of() : Map.copyOf(textureDirectories);
        resources = resources == null ? List.of() : List.copyOf(resources);
    }
}
