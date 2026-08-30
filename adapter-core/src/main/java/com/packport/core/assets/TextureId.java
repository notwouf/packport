package com.packport.core.assets;

import java.util.Objects;

/**
 * Canonical logical identifier of a texture, without the {@code textures/}
 * prefix or {@code .png} suffix.
 */
public record TextureId(String namespace, String path) implements Comparable<TextureId> {
    public TextureId {
        namespace = ModelId.requireNamespace(namespace);
        path = normalizeTexturePath(path);
    }

    public static TextureId of(String namespace, String path) {
        return new TextureId(namespace, path);
    }

    /**
     * Parses either {@code namespace:path} or a path in the supplied namespace.
     * Both logical paths and pack-relative {@code textures/...png} paths are
     * accepted so repositories can expose either representation at their API
     * boundary.
     */
    public static TextureId parse(String reference, String defaultNamespace) {
        Objects.requireNonNull(reference, "reference");
        Objects.requireNonNull(defaultNamespace, "defaultNamespace");
        int separator = reference.indexOf(':');
        if (separator < 0) {
            return new TextureId(defaultNamespace, reference);
        }
        if (separator != reference.lastIndexOf(':')) {
            throw new IllegalArgumentException("Texture identifier contains multiple namespace separators: " + reference);
        }
        return new TextureId(reference.substring(0, separator), reference.substring(separator + 1));
    }

    public String resourceLocation() {
        return namespace + ":" + path;
    }

    public String packPath() {
        return "assets/" + namespace + "/textures/" + path + ".png";
    }

    @Override
    public int compareTo(TextureId other) {
        return resourceLocation().compareTo(other.resourceLocation());
    }

    @Override
    public String toString() {
        return resourceLocation();
    }

    private static String normalizeTexturePath(String value) {
        Objects.requireNonNull(value, "texture path");
        String normalized = value.replace('\\', '/');
        while (normalized.startsWith("./")) {
            normalized = normalized.substring(2);
        }
        if (normalized.startsWith("textures/")) {
            normalized = normalized.substring("textures/".length());
        }
        if (normalized.endsWith(".png")) {
            normalized = normalized.substring(0, normalized.length() - ".png".length());
        }
        if (normalized.isBlank()
                || normalized.startsWith("/")
                || normalized.contains("../")
                || normalized.equals("..")
                || normalized.contains("/..")
                || normalized.contains("//")
                || normalized.indexOf(':') >= 0
                || normalized.indexOf('#') >= 0) {
            throw new IllegalArgumentException("Invalid texture path: " + value);
        }
        return normalized;
    }
}
