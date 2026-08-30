package com.packport.runtime;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * A validated Minecraft version identifier suitable for pack provenance.
 *
 * <p>The value is kept in the same spelling as the launcher/resource-pack
 * metadata so that a native pack list can display it without a lossy
 * conversion. Release versions, snapshots, pre-releases, release
 * candidates, and the historical alpha/beta identifiers are supported.</p>
 */
public record MinecraftVersion(String value) {
    private static final Pattern VERSION = Pattern.compile(
            "(?:\\d+\\.\\d+(?:\\.\\d+)?|\\d{2}w\\d{2}[a-z]|[ab]\\d+(?:\\.\\d+)+|(?:rd|inf)-\\d+(?:-\\d+)?)(?:[-+][A-Za-z0-9]+(?:[.-][A-Za-z0-9]+)*)?"
    );
    private static final int MAX_LENGTH = 64;

    public MinecraftVersion {
        Objects.requireNonNull(value, "value");
        if (value.length() > MAX_LENGTH || !VERSION.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid Minecraft version: " + value);
        }
    }

    public static MinecraftVersion of(String value) {
        return new MinecraftVersion(value);
    }

    @Override
    public String toString() {
        return value;
    }
}
