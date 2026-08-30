package com.packport.ingest;

import com.packport.core.model.VersionId;
import com.packport.core.model.VersionKind;

import java.nio.file.Path;
import java.util.Map;

public record SchemaIngestRequest(
        VersionId minecraftVersion,
        VersionKind kind,
        int packFormat,
        Path input,
        String sourceLabel,
        Map<String, String> artifactHashes
) {
    public SchemaIngestRequest {
        if (minecraftVersion == null) {
            throw new IllegalArgumentException("minecraftVersion is required");
        }
        if (kind == null) {
            throw new IllegalArgumentException("kind is required");
        }
        if (packFormat < 0) {
            throw new IllegalArgumentException("packFormat must not be negative");
        }
        if (input == null) {
            throw new IllegalArgumentException("input is required");
        }
        sourceLabel = sourceLabel == null || sourceLabel.isBlank() ? input.toString() : sourceLabel;
        artifactHashes = artifactHashes == null ? Map.of() : Map.copyOf(artifactHashes);
    }

    public SchemaIngestRequest(
            VersionId minecraftVersion,
            VersionKind kind,
            int packFormat,
            Path input,
            String sourceLabel
    ) {
        this(minecraftVersion, kind, packFormat, input, sourceLabel, Map.of());
    }
}
