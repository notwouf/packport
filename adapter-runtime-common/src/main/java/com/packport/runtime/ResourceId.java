package com.packport.runtime;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * A validated Minecraft-style resource identifier.
 *
 * <p>The validation is intentionally stricter than a generic URI parser. A
 * resource identifier must not be able to escape the virtual pack namespace or
 * introduce platform-specific path ambiguity.</p>
 */
public final class ResourceId implements Comparable<ResourceId> {
    private static final Pattern NAMESPACE = Pattern.compile("[a-z0-9_.-]+");
    private static final Pattern PATH = Pattern.compile("[a-z0-9_./-]+");

    private final String namespace;
    private final String path;

    private ResourceId(String namespace, String path) {
        this.namespace = namespace;
        this.path = path;
    }

    public static ResourceId of(String namespace, String path) {
        String checkedNamespace = requireNamespace(namespace);
        String checkedPath = requirePath(path);
        return new ResourceId(checkedNamespace, checkedPath);
    }

    public static ResourceId parse(String serialized) {
        Objects.requireNonNull(serialized, "serialized");
        int separator = serialized.indexOf(':');
        if (separator <= 0 || separator != serialized.lastIndexOf(':') || separator == serialized.length() - 1) {
            throw new IllegalArgumentException("Resource id must have exactly one non-empty ':' separator");
        }
        return of(serialized.substring(0, separator), serialized.substring(separator + 1));
    }

    public static String requireNamespace(String namespace) {
        Objects.requireNonNull(namespace, "namespace");
        if (!NAMESPACE.matcher(namespace).matches()) {
            throw new IllegalArgumentException("Invalid resource namespace: " + namespace);
        }
        return namespace;
    }

    public static String requirePath(String path) {
        Objects.requireNonNull(path, "path");
        if (!PATH.matcher(path).matches()
                || path.startsWith("/")
                || path.endsWith("/")
                || path.contains("//")
                || path.equals(".")
                || path.equals("..")) {
            throw new IllegalArgumentException("Invalid resource path: " + path);
        }
        for (String segment : path.split("/", -1)) {
            if (segment.equals(".") || segment.equals("..")) {
                throw new IllegalArgumentException("Path traversal segment in resource path: " + path);
            }
        }
        return path;
    }

    public String namespace() {
        return namespace;
    }

    public String path() {
        return path;
    }

    @Override
    public int compareTo(ResourceId other) {
        int namespaceComparison = namespace.compareTo(other.namespace);
        return namespaceComparison != 0 ? namespaceComparison : path.compareTo(other.path);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof ResourceId that)) {
            return false;
        }
        return namespace.equals(that.namespace) && path.equals(that.path);
    }

    @Override
    public int hashCode() {
        return Objects.hash(namespace, path);
    }

    @Override
    public String toString() {
        return namespace + ':' + path;
    }
}
