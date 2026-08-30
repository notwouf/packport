package com.packport.core.assets;

import java.util.Objects;
import java.util.Optional;

/**
 * A texture value used by a model element face (or another model-owned JSON
 * location) after variable resolution has been attempted.
 */
public record TextureReference(
        ModelId sourceModel,
        String jsonPath,
        String rawValue,
        Optional<TextureId> resolvedTexture
) {
    public TextureReference {
        Objects.requireNonNull(sourceModel, "sourceModel");
        Objects.requireNonNull(jsonPath, "jsonPath");
        Objects.requireNonNull(rawValue, "rawValue");
        resolvedTexture = resolvedTexture == null ? Optional.empty() : resolvedTexture;
    }
}
