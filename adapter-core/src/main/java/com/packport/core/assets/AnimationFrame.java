package com.packport.core.assets;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.Collections;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.TreeMap;

/** One explicit or implicit frame entry from an animation metadata file. */
public record AnimationFrame(
        int index,
        OptionalInt frameTime,
        NavigableMap<String, JsonNode> extraFields
) {
    public AnimationFrame {
        if (index < 0) {
            throw new IllegalArgumentException("Animation frame index must not be negative");
        }
        frameTime = frameTime == null ? OptionalInt.empty() : frameTime;
        if (frameTime.isPresent() && frameTime.getAsInt() <= 0) {
            throw new IllegalArgumentException("Animation frame time must be positive");
        }
        extraFields = immutableJsonMap(extraFields);
    }

    /** Returns defensive AST copies so callers cannot mutate the immutable value. */
    @Override
    public NavigableMap<String, JsonNode> extraFields() {
        return immutableJsonMap(extraFields);
    }

    private static NavigableMap<String, JsonNode> immutableJsonMap(NavigableMap<String, JsonNode> values) {
        TreeMap<String, JsonNode> copy = new TreeMap<>();
        if (values != null) {
            values.forEach((key, value) -> copy.put(
                    Objects.requireNonNull(key, "extra field name"),
                    Objects.requireNonNull(value, "extra field value").deepCopy()));
        }
        return Collections.unmodifiableNavigableMap(copy);
    }
}
