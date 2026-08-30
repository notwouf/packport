package com.packport.core.assets;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Canonical logical identifier of a model, without the {@code .json} suffix.
 */
public record ModelId(String namespace, String path) implements Comparable<ModelId> {
    private static final Pattern NAMESPACE = Pattern.compile("[a-z0-9._-]+");

    public ModelId {
        namespace = requireNamespace(namespace);
        path = normalizePath(path, "model");
    }

    public static ModelId of(String namespace, String path) {
        return new ModelId(namespace, path);
    }

    /**
     * Parses either {@code namespace:path} or a path in the supplied namespace.
     */
    public static ModelId parse(String reference, String defaultNamespace) {
        Objects.requireNonNull(reference, "reference");
        Objects.requireNonNull(defaultNamespace, "defaultNamespace");
        int separator = reference.indexOf(':');
        if (separator < 0) {
            return new ModelId(defaultNamespace, reference);
        }
        if (separator != reference.lastIndexOf(':')) {
            throw new IllegalArgumentException("Model identifier contains multiple namespace separators: " + reference);
        }
        return new ModelId(reference.substring(0, separator), reference.substring(separator + 1));
    }

    public String resourceLocation() {
        return namespace + ":" + path;
    }

    public String packPath() {
        return "assets/" + namespace + "/models/" + path + ".json";
    }

    @Override
    public int compareTo(ModelId other) {
        return resourceLocation().compareTo(other.resourceLocation());
    }

    @Override
    public String toString() {
        return resourceLocation();
    }

    static String requireNamespace(String value) {
        Objects.requireNonNull(value, "namespace");
        if (!NAMESPACE.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid resource namespace: " + value);
        }
        return value;
    }

    static String normalizePath(String value, String kind) {
        Objects.requireNonNull(value, kind + " path");
        String normalized = value.replace('\\', '/');
        while (normalized.startsWith("./")) {
            normalized = normalized.substring(2);
        }
        if (normalized.endsWith(".json")) {
            normalized = normalized.substring(0, normalized.length() - ".json".length());
        }
        if (normalized.isBlank()
                || normalized.startsWith("/")
                || normalized.contains("../")
                || normalized.equals("..")
                || normalized.contains("/..")
                || normalized.contains("//")
                || normalized.indexOf(':') >= 0) {
            throw new IllegalArgumentException("Invalid " + kind + " path: " + value);
        }
        return normalized;
    }
}
