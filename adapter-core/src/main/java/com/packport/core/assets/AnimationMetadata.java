package com.packport.core.assets;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.Collections;
import java.util.List;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.TreeMap;

/**
 * Immutable animation metadata. Known fields are normalized while unknown
 * root and animation fields remain available as defensive AST copies.
 */
public record AnimationMetadata(
        boolean animationSectionPresent,
        int defaultFrameTime,
        boolean interpolate,
        OptionalInt width,
        OptionalInt height,
        List<AnimationFrame> frames,
        NavigableMap<String, JsonNode> rootExtraFields,
        NavigableMap<String, JsonNode> extraFields
) {
    public AnimationMetadata {
        if (defaultFrameTime <= 0) {
            throw new IllegalArgumentException("Default animation frame time must be positive");
        }
        width = width == null ? OptionalInt.empty() : width;
        height = height == null ? OptionalInt.empty() : height;
        frames = frames == null ? List.of() : List.copyOf(frames);
        rootExtraFields = immutableJsonMap(rootExtraFields);
        extraFields = immutableJsonMap(extraFields);
    }

    @Override
    public NavigableMap<String, JsonNode> rootExtraFields() {
        return immutableJsonMap(rootExtraFields);
    }

    @Override
    public NavigableMap<String, JsonNode> extraFields() {
        return immutableJsonMap(extraFields);
    }

    public int frameTime(AnimationFrame frame) {
        Objects.requireNonNull(frame, "frame");
        return frame.frameTime().orElse(defaultFrameTime);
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
