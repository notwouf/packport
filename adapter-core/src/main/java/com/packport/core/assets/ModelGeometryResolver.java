package com.packport.core.assets;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.packport.core.serialization.JsonCodec;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.TreeMap;

/**
 * Converts resolved standard model JSON into a deterministic typed geometry
 * representation. It deliberately reports malformed or unsupported fields
 * rather than silently dropping them.
 */
public final class ModelGeometryResolver {
    private final ModelDependencyResolver dependencies;

    public ModelGeometryResolver(AssetRepository repository) {
        this.dependencies = new ModelDependencyResolver(Objects.requireNonNull(repository, "repository"));
    }

    public ModelGeometryResolutionResult resolve(ModelId modelId) {
        Objects.requireNonNull(modelId, "modelId");
        ModelResolutionResult dependencyResult = dependencies.resolve(modelId);
        List<AssetDiagnostic> diagnostics = new ArrayList<>(dependencyResult.diagnostics());
        if (dependencyResult.model().isEmpty()) {
            return new ModelGeometryResolutionResult(Optional.empty(), diagnostics);
        }

        ResolvedModel resolved = dependencyResult.model().orElseThrow();
        JsonNode effective = effectiveDocument(resolved);
        Map<String, TextureReference> references = new HashMap<>();
        resolved.textureReferences().forEach(reference -> references.put(reference.jsonPath(), reference));

        List<CanonicalModel.Element> elements = parseElements(
                effective.get("elements"), resolved, references, diagnostics);
        NavigableMap<String, CanonicalModel.DisplayTransform> display = parseDisplay(
                effective.get("display"), resolved.rootModel(), diagnostics);
        List<CanonicalModel.Override> overrides = parseOverrides(
                effective.get("overrides"), resolved.rootModel(), diagnostics);
        Optional<Boolean> ambientOcclusion = optionalBoolean(
                effective.get("ambientocclusion"), resolved.rootModel().packPath() + ".ambientocclusion", diagnostics);
        Optional<String> guiLight = optionalText(
                effective.get("gui_light"), resolved.rootModel().packPath() + ".gui_light", diagnostics);
        Optional<String> renderType = optionalText(
                effective.get("render_type"), resolved.rootModel().packPath() + ".render_type", diagnostics);

        NavigableMap<String, TextureId> textures = new TreeMap<>();
        resolved.textures().forEach((variable, binding) ->
                binding.resolvedTexture().ifPresent(texture -> textures.put(variable, texture)));
        CanonicalModel model = new CanonicalModel(
                resolved.rootModel(),
                resolved.inheritanceChain(),
                textures,
                elements,
                display,
                overrides,
                ambientOcclusion,
                guiLight,
                renderType);
        return new ModelGeometryResolutionResult(Optional.of(model), diagnostics);
    }

    public ModelGeometryResolutionResult resolve(String modelReference, String defaultNamespace) {
        try {
            return resolve(ModelId.parse(modelReference, defaultNamespace));
        } catch (IllegalArgumentException exception) {
            return new ModelGeometryResolutionResult(
                    Optional.empty(),
                    List.of(AssetDiagnostic.error(
                            "MODEL_ID_INVALID",
                            modelReference == null ? "" : modelReference,
                            exception.getMessage())));
        }
    }

    private static JsonNode effectiveDocument(ResolvedModel resolved) {
        ObjectNode effective = JsonCodec.mapper().createObjectNode();
        List<ModelId> chain = resolved.inheritanceChain();
        NavigableMap<ModelId, JsonNode> documents = resolved.sourceDocuments();
        for (int index = chain.size() - 1; index >= 0; index--) {
            JsonNode document = documents.get(chain.get(index));
            if (document == null || !document.isObject()) {
                continue;
            }
            document.fields().forEachRemaining(entry -> {
                String name = entry.getKey();
                if (name.equals("parent") || name.equals("textures")) {
                    return;
                }
                if (name.equals("display") && entry.getValue().isObject()) {
                    JsonNode existing = effective.get("display");
                    ObjectNode display = existing != null && existing.isObject()
                            ? (ObjectNode) existing
                            : JsonCodec.mapper().createObjectNode();
                    effective.set("display", display);
                    mergeDisplay(display, entry.getValue());
                } else {
                    effective.set(name, entry.getValue().deepCopy());
                }
            });
        }
        return effective;
    }

    private static void mergeDisplay(ObjectNode target, JsonNode incoming) {
        incoming.fields().forEachRemaining(entry -> {
            JsonNode oldValue = target.get(entry.getKey());
            if (oldValue != null && oldValue.isObject() && entry.getValue().isObject()) {
                ObjectNode merged = (ObjectNode) oldValue.deepCopy();
                entry.getValue().fields().forEachRemaining(field ->
                        merged.set(field.getKey(), field.getValue().deepCopy()));
                target.set(entry.getKey(), merged);
            } else {
                target.set(entry.getKey(), entry.getValue().deepCopy());
            }
        });
    }

    private static List<CanonicalModel.Element> parseElements(
            JsonNode elementsNode,
            ResolvedModel resolved,
            Map<String, TextureReference> references,
            List<AssetDiagnostic> diagnostics
    ) {
        if (elementsNode == null) {
            return List.of();
        }
        String basePath = resolved.rootModel().packPath() + ".elements";
        if (!elementsNode.isArray()) {
            error(diagnostics, "MODEL_ELEMENTS_INVALID", basePath, "Model elements must be an array");
            return List.of();
        }
        List<CanonicalModel.Element> result = new ArrayList<>();
        for (int index = 0; index < elementsNode.size(); index++) {
            JsonNode element = elementsNode.get(index);
            String path = basePath + "[" + index + "]";
            if (!element.isObject()) {
                error(diagnostics, "MODEL_ELEMENT_INVALID", path, "A model element must be an object");
                continue;
            }
            CanonicalModel.Vector3 from = vector(element.get("from"), path + ".from", diagnostics, true);
            CanonicalModel.Vector3 to = vector(element.get("to"), path + ".to", diagnostics, true);
            if (from == null || to == null) {
                continue;
            }
            Optional<CanonicalModel.Rotation> rotation = parseRotation(
                    element.get("rotation"), path + ".rotation", diagnostics);
            boolean shade = booleanValue(element.get("shade"), true, path + ".shade", diagnostics);
            NavigableMap<CanonicalModel.FaceDirection, CanonicalModel.Face> faces = parseFaces(
                    element.get("faces"), path + ".faces", resolved, references, diagnostics);
            result.add(new CanonicalModel.Element(from, to, rotation, shade, faces));
        }
        return List.copyOf(result);
    }

    private static NavigableMap<CanonicalModel.FaceDirection, CanonicalModel.Face> parseFaces(
            JsonNode facesNode,
            String basePath,
            ResolvedModel resolved,
            Map<String, TextureReference> references,
            List<AssetDiagnostic> diagnostics
    ) {
        NavigableMap<CanonicalModel.FaceDirection, CanonicalModel.Face> result = new TreeMap<>();
        if (facesNode == null) {
            return result;
        }
        if (!facesNode.isObject()) {
            error(diagnostics, "MODEL_FACES_INVALID", basePath, "Model faces must be an object");
            return result;
        }
        List<String> names = new ArrayList<>();
        facesNode.fieldNames().forEachRemaining(names::add);
        names.sort(Comparator.naturalOrder());
        for (String name : names) {
            String path = basePath + "." + name;
            CanonicalModel.FaceDirection direction = direction(name, path, diagnostics);
            if (direction == null) {
                continue;
            }
            JsonNode faceNode = facesNode.get(name);
            if (!faceNode.isObject()) {
                error(diagnostics, "MODEL_FACE_INVALID", path, "A model face must be an object");
                continue;
            }
            Optional<TextureId> texture = faceTexture(faceNode.get("texture"), path + ".texture",
                    resolved, references, diagnostics);
            Optional<CanonicalModel.Uv> uv = parseUv(faceNode.get("uv"), path + ".uv", diagnostics);
            Optional<CanonicalModel.FaceDirection> cullFace = optionalDirection(
                    faceNode.get("cullface"), path + ".cullface", diagnostics);
            int rotation = faceRotation(faceNode.get("rotation"), path + ".rotation", diagnostics);
            OptionalInt tintIndex = optionalNonNegativeInt(
                    faceNode.get("tintindex"), path + ".tintindex", diagnostics, "MODEL_TINT_INDEX_INVALID");
            result.put(direction, new CanonicalModel.Face(texture, uv, cullFace, rotation, tintIndex));
        }
        return result;
    }

    private static Optional<TextureId> faceTexture(
            JsonNode node,
            String path,
            ResolvedModel resolved,
            Map<String, TextureReference> references,
            List<AssetDiagnostic> diagnostics
    ) {
        if (node == null || !node.isTextual() || node.textValue().isBlank()) {
            error(diagnostics, "MODEL_FACE_TEXTURE_INVALID", path,
                    "A model face texture must be a non-blank string");
            return Optional.empty();
        }
        TextureReference reference = references.get(path);
        if (reference != null) {
            return reference.resolvedTexture();
        }
        String raw = node.textValue();
        if (raw.startsWith("#")) {
            String variable = raw.substring(1);
            TextureBinding binding = resolved.textures().get(variable);
            if (binding != null) {
                return binding.resolvedTexture();
            }
        }
        try {
            return Optional.of(TextureId.parse(raw, resolved.rootModel().namespace()));
        } catch (IllegalArgumentException exception) {
            error(diagnostics, "TEXTURE_ID_INVALID", path, exception.getMessage());
            return Optional.empty();
        }
    }

    private static Optional<CanonicalModel.Rotation> parseRotation(
            JsonNode node,
            String path,
            List<AssetDiagnostic> diagnostics
    ) {
        if (node == null) {
            return Optional.empty();
        }
        if (!node.isObject()) {
            error(diagnostics, "MODEL_ROTATION_INVALID", path, "Element rotation must be an object");
            return Optional.empty();
        }
        CanonicalModel.Vector3 origin = vector(node.get("origin"), path + ".origin", diagnostics, true);
        JsonNode axisNode = node.get("axis");
        CanonicalModel.Axis axis = null;
        if (axisNode == null || !axisNode.isTextual()) {
            error(diagnostics, "MODEL_ROTATION_AXIS_INVALID", path + ".axis",
                    "Element rotation axis must be x, y, or z");
        } else {
            try {
                axis = CanonicalModel.Axis.valueOf(axisNode.textValue().toUpperCase(java.util.Locale.ROOT));
            } catch (IllegalArgumentException exception) {
                error(diagnostics, "MODEL_ROTATION_AXIS_INVALID", path + ".axis",
                        "Element rotation axis must be x, y, or z");
            }
        }
        Double angle = number(node.get("angle"), path + ".angle", diagnostics, true);
        boolean rescale = booleanValue(node.get("rescale"), false, path + ".rescale", diagnostics);
        if (origin == null || axis == null || angle == null) {
            return Optional.empty();
        }
        return Optional.of(new CanonicalModel.Rotation(origin, axis, angle, rescale));
    }

    private static NavigableMap<String, CanonicalModel.DisplayTransform> parseDisplay(
            JsonNode displayNode,
            ModelId root,
            List<AssetDiagnostic> diagnostics
    ) {
        NavigableMap<String, CanonicalModel.DisplayTransform> result = new TreeMap<>();
        if (displayNode == null) {
            return result;
        }
        String basePath = root.packPath() + ".display";
        if (!displayNode.isObject()) {
            error(diagnostics, "MODEL_DISPLAY_INVALID", basePath, "Model display must be an object");
            return result;
        }
        List<String> names = new ArrayList<>();
        displayNode.fieldNames().forEachRemaining(names::add);
        names.sort(Comparator.naturalOrder());
        for (String name : names) {
            String path = basePath + "." + name;
            JsonNode value = displayNode.get(name);
            if (!value.isObject()) {
                error(diagnostics, "MODEL_DISPLAY_ENTRY_INVALID", path,
                        "A display transform must be an object");
                continue;
            }
            CanonicalModel.Vector3 rotation = vectorOrDefault(value.get("rotation"),
                    path + ".rotation", diagnostics, new CanonicalModel.Vector3(0, 0, 0));
            CanonicalModel.Vector3 translation = vectorOrDefault(value.get("translation"),
                    path + ".translation", diagnostics, new CanonicalModel.Vector3(0, 0, 0));
            CanonicalModel.Vector3 scale = vectorOrDefault(value.get("scale"),
                    path + ".scale", diagnostics, new CanonicalModel.Vector3(1, 1, 1));
            result.put(name, new CanonicalModel.DisplayTransform(rotation, translation, scale));
        }
        return result;
    }

    private static List<CanonicalModel.Override> parseOverrides(
            JsonNode overridesNode,
            ModelId root,
            List<AssetDiagnostic> diagnostics
    ) {
        if (overridesNode == null) {
            return List.of();
        }
        String basePath = root.packPath() + ".overrides";
        if (!overridesNode.isArray()) {
            error(diagnostics, "MODEL_OVERRIDES_INVALID", basePath, "Model overrides must be an array");
            return List.of();
        }
        List<CanonicalModel.Override> result = new ArrayList<>();
        for (int index = 0; index < overridesNode.size(); index++) {
            String path = basePath + "[" + index + "]";
            JsonNode overrideNode = overridesNode.get(index);
            if (!overrideNode.isObject()) {
                error(diagnostics, "MODEL_OVERRIDE_INVALID", path, "A model override must be an object");
                continue;
            }
            NavigableMap<String, Double> predicates = new TreeMap<>();
            JsonNode predicateNode = overrideNode.get("predicate");
            if (predicateNode == null || !predicateNode.isObject()) {
                error(diagnostics, "MODEL_PREDICATE_INVALID", path + ".predicate",
                        "Override predicate must be an object");
            } else {
                predicateNode.fields().forEachRemaining(entry -> {
                    Double value = number(entry.getValue(), path + ".predicate." + entry.getKey(),
                            diagnostics, true);
                    if (value != null) {
                        predicates.put(entry.getKey(), value);
                    }
                });
            }
            JsonNode modelNode = overrideNode.get("model");
            if (modelNode == null || !modelNode.isTextual() || modelNode.textValue().isBlank()) {
                error(diagnostics, "MODEL_OVERRIDE_TARGET_INVALID", path + ".model",
                        "Override model must be a non-blank resource location");
                continue;
            }
            try {
                result.add(new CanonicalModel.Override(
                        predicates, ModelId.parse(modelNode.textValue(), root.namespace())));
            } catch (IllegalArgumentException exception) {
                error(diagnostics, "MODEL_OVERRIDE_TARGET_INVALID", path + ".model", exception.getMessage());
            }
        }
        return List.copyOf(result);
    }

    private static CanonicalModel.Vector3 vectorOrDefault(
            JsonNode node,
            String path,
            List<AssetDiagnostic> diagnostics,
            CanonicalModel.Vector3 defaultValue
    ) {
        if (node == null) {
            return defaultValue;
        }
        CanonicalModel.Vector3 value = vector(node, path, diagnostics, true);
        return value == null ? defaultValue : value;
    }

    private static CanonicalModel.Vector3 vector(
            JsonNode node,
            String path,
            List<AssetDiagnostic> diagnostics,
            boolean required
    ) {
        if (node == null) {
            if (required) {
                error(diagnostics, "MODEL_VECTOR_MISSING", path, "A three-component vector is required");
            }
            return null;
        }
        if (!node.isArray() || node.size() != 3) {
            error(diagnostics, "MODEL_VECTOR_INVALID", path, "A model vector must contain exactly three numbers");
            return null;
        }
        Double x = number(node.get(0), path + "[0]", diagnostics, true);
        Double y = number(node.get(1), path + "[1]", diagnostics, true);
        Double z = number(node.get(2), path + "[2]", diagnostics, true);
        return x == null || y == null || z == null ? null : new CanonicalModel.Vector3(x, y, z);
    }

    private static Optional<CanonicalModel.Uv> parseUv(
            JsonNode node,
            String path,
            List<AssetDiagnostic> diagnostics
    ) {
        if (node == null) {
            return Optional.empty();
        }
        if (!node.isArray() || node.size() != 4) {
            error(diagnostics, "MODEL_UV_INVALID", path, "A face UV must contain exactly four numbers");
            return Optional.empty();
        }
        Double minU = number(node.get(0), path + "[0]", diagnostics, true);
        Double minV = number(node.get(1), path + "[1]", diagnostics, true);
        Double maxU = number(node.get(2), path + "[2]", diagnostics, true);
        Double maxV = number(node.get(3), path + "[3]", diagnostics, true);
        return minU == null || minV == null || maxU == null || maxV == null
                ? Optional.empty()
                : Optional.of(new CanonicalModel.Uv(minU, minV, maxU, maxV));
    }

    private static CanonicalModel.FaceDirection direction(
            String value,
            String path,
            List<AssetDiagnostic> diagnostics
    ) {
        try {
            return CanonicalModel.FaceDirection.valueOf(value.toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            error(diagnostics, "MODEL_FACE_DIRECTION_INVALID", path,
                    "Face direction must be down, up, north, south, west, or east");
            return null;
        }
    }

    private static Optional<CanonicalModel.FaceDirection> optionalDirection(
            JsonNode node,
            String path,
            List<AssetDiagnostic> diagnostics
    ) {
        if (node == null) {
            return Optional.empty();
        }
        if (!node.isTextual()) {
            error(diagnostics, "MODEL_CULLFACE_INVALID", path, "Cull face must be a face direction");
            return Optional.empty();
        }
        return Optional.ofNullable(direction(node.textValue(), path, diagnostics));
    }

    private static int faceRotation(JsonNode node, String path, List<AssetDiagnostic> diagnostics) {
        if (node == null) {
            return 0;
        }
        if (!node.isIntegralNumber() || !node.canConvertToInt()) {
            error(diagnostics, "MODEL_FACE_ROTATION_INVALID", path, "Face rotation must be an integer right angle");
            return 0;
        }
        int value = node.intValue();
        int normalized = Math.floorMod(value, 360);
        if (normalized % 90 != 0) {
            error(diagnostics, "MODEL_FACE_ROTATION_INVALID", path, "Face rotation must be a multiple of 90 degrees");
            return 0;
        }
        return normalized;
    }

    private static Optional<Boolean> optionalBoolean(JsonNode node, String path, List<AssetDiagnostic> diagnostics) {
        if (node == null) {
            return Optional.empty();
        }
        if (!node.isBoolean()) {
            error(diagnostics, "MODEL_BOOLEAN_INVALID", path, "Model field must be boolean");
            return Optional.empty();
        }
        return Optional.of(node.booleanValue());
    }

    private static Optional<String> optionalText(JsonNode node, String path, List<AssetDiagnostic> diagnostics) {
        if (node == null) {
            return Optional.empty();
        }
        if (!node.isTextual() || node.textValue().isBlank()) {
            error(diagnostics, "MODEL_TEXT_INVALID", path, "Model field must be a non-blank string");
            return Optional.empty();
        }
        return Optional.of(node.textValue());
    }

    private static boolean booleanValue(JsonNode node, boolean defaultValue, String path,
                                       List<AssetDiagnostic> diagnostics) {
        if (node == null) {
            return defaultValue;
        }
        if (!node.isBoolean()) {
            error(diagnostics, "MODEL_BOOLEAN_INVALID", path, "Model field must be boolean");
            return defaultValue;
        }
        return node.booleanValue();
    }

    private static OptionalInt optionalNonNegativeInt(
            JsonNode node,
            String path,
            List<AssetDiagnostic> diagnostics,
            String code
    ) {
        if (node == null) {
            return OptionalInt.empty();
        }
        if (!node.isIntegralNumber() || !node.canConvertToInt() || node.intValue() < 0) {
            error(diagnostics, code, path, "Value must be a non-negative 32-bit integer");
            return OptionalInt.empty();
        }
        return OptionalInt.of(node.intValue());
    }

    private static Double number(JsonNode node, String path, List<AssetDiagnostic> diagnostics, boolean required) {
        if (node == null) {
            if (required) {
                error(diagnostics, "MODEL_NUMBER_MISSING", path, "A finite number is required");
            }
            return null;
        }
        if (!node.isNumber() || !Double.isFinite(node.doubleValue())) {
            error(diagnostics, "MODEL_NUMBER_INVALID", path, "Value must be a finite number");
            return null;
        }
        return node.doubleValue();
    }

    private static void error(List<AssetDiagnostic> diagnostics, String code, String path, String message) {
        diagnostics.add(AssetDiagnostic.error(code, path, message));
    }
}
