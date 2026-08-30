package com.packport.core.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Objects;

public record VersionId(String value) {
    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    public VersionId {
        Objects.requireNonNull(value, "value");
        value = value.trim();
        if (value.isEmpty()) {
            throw new IllegalArgumentException("Minecraft version cannot be empty");
        }
    }

    public static VersionId of(String value) {
        return new VersionId(value);
    }

    @Override
    @JsonValue
    public String value() {
        return value;
    }
}
