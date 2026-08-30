package com.packport.core.assets;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.packport.core.serialization.JsonCodec;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeMap;

/**
 * Parses the data-bearing portion of a texture {@code .mcmeta} file without
 * depending on Minecraft classes. Unknown fields are retained as JSON AST
 * values, including unknown fields attached to frame objects.
 */
public final class AnimationMetadataParser {
    private static final int DEFAULT_FRAME_TIME = 1;
    private static final Set<String> KNOWN_ROOT_FIELDS = Set.of("animation");
    private static final Set<String> KNOWN_ANIMATION_FIELDS = Set.of(
            "frametime", "interpolate", "width", "height", "frames");
    private static final Set<String> KNOWN_FRAME_FIELDS = Set.of("index", "time");

    public AnimationParseResult parse(byte[] bytes, String sourcePath) {
        Objects.requireNonNull(bytes, "bytes");
        String path = sourcePath == null ? "" : sourcePath;
        JsonNode root;
        try {
            root = JsonCodec.mapper()
                    .reader()
                    .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                    .readTree(bytes);
        } catch (IOException | RuntimeException exception) {
            return invalid(path, "Invalid animation metadata JSON: " + safeMessage(exception));
        }
        return parse(root, path);
    }

    public AnimationParseResult parse(JsonNode root, String sourcePath) {
        String path = sourcePath == null ? "" : sourcePath;
        if (root == null || !root.isObject()) {
            return invalid(path, "Animation metadata JSON root must be an object");
        }

        List<AssetDiagnostic> diagnostics = new ArrayList<>();
        NavigableMap<String, JsonNode> rootExtraFields = unknownFields(root, KNOWN_ROOT_FIELDS);
        JsonNode animationNode = root.get("animation");
        if (animationNode != null && !animationNode.isObject()) {
            error(diagnostics, "ANIMATION_SECTION_INVALID", path + ".animation",
                    "The animation field must be an object");
        }

        int frameTime = DEFAULT_FRAME_TIME;
        boolean interpolate = false;
        OptionalInt width = OptionalInt.empty();
        OptionalInt height = OptionalInt.empty();
        List<AnimationFrame> frames = new ArrayList<>();
        NavigableMap<String, JsonNode> animationExtraFields = new TreeMap<>();

        if (animationNode != null && animationNode.isObject()) {
            frameTime = positiveInt(animationNode.get("frametime"), DEFAULT_FRAME_TIME,
                    path + ".animation.frametime", diagnostics, "ANIMATION_FRAMETIME_INVALID");
            interpolate = booleanValue(animationNode.get("interpolate"), false,
                    path + ".animation.interpolate", diagnostics);
            width = optionalPositiveInt(animationNode.get("width"),
                    path + ".animation.width", diagnostics, "ANIMATION_WIDTH_INVALID");
            height = optionalPositiveInt(animationNode.get("height"),
                    path + ".animation.height", diagnostics, "ANIMATION_HEIGHT_INVALID");
            frames.addAll(parseFrames(animationNode.get("frames"), path + ".animation.frames", diagnostics));
            animationExtraFields = unknownFields(animationNode, KNOWN_ANIMATION_FIELDS);
        }

        if (!diagnostics.isEmpty()) {
            return new AnimationParseResult(Optional.empty(), diagnostics);
        }
        AnimationMetadata metadata = new AnimationMetadata(
                animationNode != null,
                frameTime,
                interpolate,
                width,
                height,
                frames,
                rootExtraFields,
                animationExtraFields);
        return new AnimationParseResult(Optional.of(metadata), List.of());
    }

    private static List<AnimationFrame> parseFrames(
            JsonNode framesNode,
            String path,
            List<AssetDiagnostic> diagnostics
    ) {
        if (framesNode == null) {
            return List.of();
        }
        if (!framesNode.isArray()) {
            error(diagnostics, "ANIMATION_FRAMES_INVALID", path,
                    "The frames field must be an array");
            return List.of();
        }

        List<AnimationFrame> frames = new ArrayList<>();
        for (int index = 0; index < framesNode.size(); index++) {
            JsonNode frameNode = framesNode.get(index);
            String framePath = path + "[" + index + "]";
            if (frameNode.isIntegralNumber()) {
                if (!frameNode.canConvertToInt() || frameNode.intValue() < 0) {
                    error(diagnostics, "ANIMATION_FRAME_INDEX_INVALID", framePath,
                            "Frame index must be a non-negative 32-bit integer");
                } else {
                    frames.add(new AnimationFrame(frameNode.intValue(), OptionalInt.empty(), new TreeMap<>()));
                }
                continue;
            }
            if (!frameNode.isObject()) {
                error(diagnostics, "ANIMATION_FRAME_INVALID", framePath,
                        "A frame must be an integer or an object");
                continue;
            }

            JsonNode frameIndexNode = frameNode.get("index");
            Integer frameIndex = nonNegativeInt(frameIndexNode, framePath + ".index", diagnostics,
                    "ANIMATION_FRAME_INDEX_INVALID", true);
            OptionalInt frameTime = optionalPositiveInt(frameNode.get("time"),
                    framePath + ".time", diagnostics, "ANIMATION_FRAME_TIME_INVALID");
            NavigableMap<String, JsonNode> extraFields = unknownFields(frameNode, KNOWN_FRAME_FIELDS);
            if (frameIndex != null) {
                frames.add(new AnimationFrame(frameIndex, frameTime, extraFields));
            }
        }
        return List.copyOf(frames);
    }

    private static int positiveInt(
            JsonNode node,
            int defaultValue,
            String path,
            List<AssetDiagnostic> diagnostics,
            String code
    ) {
        if (node == null) {
            return defaultValue;
        }
        Integer value = nonNegativeInt(node, path, diagnostics, code, false);
        if (value == null || value == 0) {
            if (value != null) {
                error(diagnostics, code, path, "Value must be a positive 32-bit integer");
            }
            return defaultValue;
        }
        return value;
    }

    private static OptionalInt optionalPositiveInt(
            JsonNode node,
            String path,
            List<AssetDiagnostic> diagnostics,
            String code
    ) {
        if (node == null) {
            return OptionalInt.empty();
        }
        Integer value = nonNegativeInt(node, path, diagnostics, code, false);
        if (value == null || value == 0) {
            if (value != null) {
                error(diagnostics, code, path, "Value must be a positive 32-bit integer");
            }
            return OptionalInt.empty();
        }
        return OptionalInt.of(value);
    }

    private static Integer nonNegativeInt(
            JsonNode node,
            String path,
            List<AssetDiagnostic> diagnostics,
            String code,
            boolean required
    ) {
        if (node == null) {
            if (required) {
                error(diagnostics, code, path, "A non-negative integer is required");
            }
            return null;
        }
        if (!node.isIntegralNumber() || !node.canConvertToInt() || node.intValue() < 0) {
            error(diagnostics, code, path, "Value must be a non-negative 32-bit integer");
            return null;
        }
        return node.intValue();
    }

    private static boolean booleanValue(
            JsonNode node,
            boolean defaultValue,
            String path,
            List<AssetDiagnostic> diagnostics
    ) {
        if (node == null) {
            return defaultValue;
        }
        if (!node.isBoolean()) {
            error(diagnostics, "ANIMATION_INTERPOLATE_INVALID", path,
                    "Interpolate must be a boolean");
            return defaultValue;
        }
        return node.booleanValue();
    }

    private static NavigableMap<String, JsonNode> unknownFields(JsonNode object, Set<String> knownFields) {
        NavigableMap<String, JsonNode> result = new TreeMap<>();
        object.fields().forEachRemaining(entry -> {
            if (!knownFields.contains(entry.getKey())) {
                result.put(entry.getKey(), entry.getValue().deepCopy());
            }
        });
        return result;
    }

    private static AnimationParseResult invalid(String path, String message) {
        return new AnimationParseResult(
                Optional.empty(),
                List.of(AssetDiagnostic.error("ANIMATION_JSON_INVALID", path, message)));
    }

    private static void error(List<AssetDiagnostic> diagnostics, String code, String path, String message) {
        diagnostics.add(AssetDiagnostic.error(code, path, message));
    }

    private static String safeMessage(Exception exception) {
        String message = exception.getMessage();
        return message == null || message.isBlank() ? exception.getClass().getSimpleName() : message;
    }
}
