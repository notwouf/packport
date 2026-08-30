package com.packport.core.assets;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.TreeMap;

/**
 * Loader-neutral, fully typed representation of the standard block/item
 * model fields that can be compared without loading Minecraft classes.
 *
 * <p>Missing texture bindings remain absent in {@link Face#texture()} and are
 * reported by the resolver. This lets callers inspect a best-effort model
 * while still being forced to handle the diagnostic.</p>
 */
public record CanonicalModel(
        ModelId rootModel,
        List<ModelId> inheritanceChain,
        NavigableMap<String, TextureId> textures,
        List<Element> elements,
        NavigableMap<String, DisplayTransform> display,
        List<Override> overrides,
        Optional<Boolean> ambientOcclusion,
        Optional<String> guiLight,
        Optional<String> renderType
) {
    public CanonicalModel {
        Objects.requireNonNull(rootModel, "rootModel");
        inheritanceChain = inheritanceChain == null ? List.of() : List.copyOf(inheritanceChain);
        textures = immutableMap(textures);
        elements = elements == null ? List.of() : List.copyOf(elements);
        display = immutableMap(display);
        overrides = overrides == null ? List.of() : List.copyOf(overrides);
        ambientOcclusion = ambientOcclusion == null ? Optional.empty() : ambientOcclusion;
        guiLight = guiLight == null ? Optional.empty() : guiLight;
        renderType = renderType == null ? Optional.empty() : renderType;
    }

    private static <V> NavigableMap<String, V> immutableMap(Map<String, V> values) {
        TreeMap<String, V> copy = new TreeMap<>();
        if (values != null) {
            values.forEach((key, value) -> copy.put(
                    Objects.requireNonNull(key, "map key"), Objects.requireNonNull(value, "map value")));
        }
        return Collections.unmodifiableNavigableMap(copy);
    }

    public record Vector3(double x, double y, double z) {
        public Vector3 {
            if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
                throw new IllegalArgumentException("Model vector values must be finite");
            }
        }
    }

    public record Uv(double minU, double minV, double maxU, double maxV) {
        public Uv {
            if (!Double.isFinite(minU) || !Double.isFinite(minV)
                    || !Double.isFinite(maxU) || !Double.isFinite(maxV)) {
                throw new IllegalArgumentException("Model UV values must be finite");
            }
        }
    }

    public record Rotation(Vector3 origin, Axis axis, double angle, boolean rescale) {
        public Rotation {
            Objects.requireNonNull(origin, "rotation origin");
            Objects.requireNonNull(axis, "rotation axis");
            if (!Double.isFinite(angle)) {
                throw new IllegalArgumentException("Model rotation angle must be finite");
            }
        }
    }

    public record Element(
            Vector3 from,
            Vector3 to,
            Optional<Rotation> rotation,
            boolean shade,
            NavigableMap<FaceDirection, Face> faces
    ) {
        public Element {
            Objects.requireNonNull(from, "element from");
            Objects.requireNonNull(to, "element to");
            rotation = rotation == null ? Optional.empty() : rotation;
            TreeMap<FaceDirection, Face> copy = new TreeMap<>();
            if (faces != null) {
                faces.forEach((direction, face) -> copy.put(
                        Objects.requireNonNull(direction, "face direction"),
                        Objects.requireNonNull(face, "face")));
            }
            faces = Collections.unmodifiableNavigableMap(copy);
        }
    }

    public record Face(
            Optional<TextureId> texture,
            Optional<Uv> uv,
            Optional<FaceDirection> cullFace,
            int rotation,
            OptionalInt tintIndex
    ) {
        public Face {
            texture = texture == null ? Optional.empty() : texture;
            uv = uv == null ? Optional.empty() : uv;
            cullFace = cullFace == null ? Optional.empty() : cullFace;
            if (rotation != 0 && rotation != 90 && rotation != 180 && rotation != 270) {
                throw new IllegalArgumentException("Face rotation must be a right angle");
            }
            tintIndex = tintIndex == null ? OptionalInt.empty() : tintIndex;
            if (tintIndex.isPresent() && tintIndex.getAsInt() < 0) {
                throw new IllegalArgumentException("Face tint index must not be negative");
            }
        }
    }

    public record DisplayTransform(Vector3 rotation, Vector3 translation, Vector3 scale) {
        public DisplayTransform {
            Objects.requireNonNull(rotation, "display rotation");
            Objects.requireNonNull(translation, "display translation");
            Objects.requireNonNull(scale, "display scale");
        }
    }

    public record Override(NavigableMap<String, Double> predicates, ModelId model) {
        public Override {
            TreeMap<String, Double> copy = new TreeMap<>();
            if (predicates != null) {
                predicates.forEach((key, value) -> {
                    Objects.requireNonNull(key, "predicate key");
                    Objects.requireNonNull(value, "predicate value");
                    if (!Double.isFinite(value)) {
                        throw new IllegalArgumentException("Override predicate must be finite");
                    }
                    copy.put(key, value);
                });
            }
            predicates = Collections.unmodifiableNavigableMap(copy);
            Objects.requireNonNull(model, "override model");
        }
    }

    public enum Axis {
        X,
        Y,
        Z
    }

    public enum FaceDirection {
        DOWN,
        UP,
        NORTH,
        SOUTH,
        WEST,
        EAST
    }
}
