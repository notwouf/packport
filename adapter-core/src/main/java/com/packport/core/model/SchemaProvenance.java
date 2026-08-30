package com.packport.core.model;

import java.util.Map;
import java.util.Objects;

public record SchemaProvenance(
        String source,
        Map<String, String> artifactHashes
) {
    public SchemaProvenance {
        Objects.requireNonNull(source, "source");
        artifactHashes = artifactHashes == null ? Map.of() : Map.copyOf(artifactHashes);
    }
}
