package com.packport.core.assets;

import java.util.Objects;
import java.util.Optional;

/**
 * Effective value of one model texture variable. An empty resolved texture
 * means the binding was syntactically present but could not be resolved; the
 * corresponding diagnostics explain why.
 */
public record TextureBinding(
        String variable,
        String rawValue,
        Optional<TextureId> resolvedTexture
) {
    public TextureBinding {
        Objects.requireNonNull(variable, "variable");
        Objects.requireNonNull(rawValue, "rawValue");
        resolvedTexture = resolvedTexture == null ? Optional.empty() : resolvedTexture;
    }
}
