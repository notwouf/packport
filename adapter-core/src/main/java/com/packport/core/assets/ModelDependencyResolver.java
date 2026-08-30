package com.packport.core.assets;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.packport.core.serialization.JsonCodec;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Resolves model parent chains and effective texture bindings.
 *
 * <p>This class intentionally stops at dependency preparation. It does not
 * flatten model elements, synthesize geometry, or generate an atlas. Those
 * operations need renderer-specific policy and, for an atlas, raster data.</p>
 */
public final class ModelDependencyResolver {
    private final AssetRepository repository;

    public ModelDependencyResolver(AssetRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository");
    }

    public ModelResolutionResult resolve(ModelId modelId) {
        Objects.requireNonNull(modelId, "modelId");
        Context context = new Context();
        ModelNode root = loadModel(modelId, new ArrayDeque<>(), context);
        if (!root.valid()) {
            return ModelResolutionResult.empty(context.diagnostics());
        }

        NavigableMap<String, TextureBinding> bindings = new TreeMap<>();
        Map<String, Optional<TextureId>> resolvedTextures = new HashMap<>();
        Set<String> resolvingTextures = new LinkedHashSet<>();
        for (Map.Entry<String, String> entry : root.effectiveTextures().entrySet()) {
            Optional<TextureId> texture = resolveTexture(
                    root.id(),
                    entry.getKey(),
                    root.effectiveTextures(),
                    resolvedTextures,
                    resolvingTextures,
                    context);
            bindings.put(entry.getKey(), new TextureBinding(entry.getKey(), entry.getValue(), texture));
        }

        List<TextureReference> textureReferences = collectTextureReferences(
                root,
                root.effectiveTextures(),
                resolvedTextures,
                resolvingTextures,
                context);
        TreeSet<TextureId> textureDependencies = new TreeSet<>();
        bindings.values().forEach(binding -> binding.resolvedTexture().ifPresent(textureDependencies::add));
        textureReferences.forEach(reference -> reference.resolvedTexture().ifPresent(textureDependencies::add));
        List<ModelId> modelDependencies = root.inheritanceChain().size() <= 1
                ? List.of()
                : root.inheritanceChain().subList(1, root.inheritanceChain().size());
        ResolvedModel resolved = new ResolvedModel(
                modelId,
                root.inheritanceChain(),
                bindings,
                modelDependencies,
                new ArrayList<>(textureDependencies),
                root.sourceJson(),
                textureReferences,
                root.sourceDocuments());
        return new ModelResolutionResult(Optional.of(resolved), context.diagnostics());
    }

    /**
     * Convenience overload for callers holding a resource-location string.
     */
    public ModelResolutionResult resolve(String modelReference, String defaultNamespace) {
        try {
            return resolve(ModelId.parse(modelReference, defaultNamespace));
        } catch (IllegalArgumentException exception) {
            AssetDiagnostic diagnostic = AssetDiagnostic.error(
                    "MODEL_ID_INVALID",
                    modelReference == null ? "" : modelReference,
                    exception.getMessage());
            return ModelResolutionResult.empty(List.of(diagnostic));
        }
    }

    private ModelNode loadModel(ModelId id, Deque<ModelId> stack, Context context) {
        if (stack.contains(id)) {
            context.error(
                    "MODEL_PARENT_CYCLE",
                    id.packPath(),
                    "Model parent cycle detected at " + id.resourceLocation());
            return ModelNode.invalid(id);
        }

        Optional<byte[]> source = repository.findModel(id);
        if (source.isEmpty()) {
            String code = stack.isEmpty() ? "MODEL_MISSING" : "PARENT_MISSING";
            String message = stack.isEmpty()
                    ? "Model is not present: " + id.resourceLocation()
                    : "Parent model is not present: " + id.resourceLocation();
            context.error(code, id.packPath(), message);
            return ModelNode.invalid(id);
        }

        JsonNode json;
        try {
            json = JsonCodec.mapper()
                    .reader()
                    .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                    .readTree(source.get());
        } catch (IOException | RuntimeException exception) {
            context.error(
                    "MODEL_JSON_INVALID",
                    id.packPath(),
                    "Invalid model JSON: " + safeMessage(exception));
            return ModelNode.invalid(id);
        }
        if (json == null || !json.isObject()) {
            context.error(
                    "MODEL_JSON_INVALID",
                    id.packPath(),
                    "Model JSON root must be an object");
            return ModelNode.invalid(id);
        }

        stack.addLast(id);
        ModelId parent = parseParent(id, json, context);
        ModelNode parentNode = parent == null ? null : loadModel(parent, stack, context);
        NavigableMap<String, String> localTextures = parseTextures(id, json, context);
        stack.removeLast();

        NavigableMap<String, String> effectiveTextures = new TreeMap<>();
        List<ModelId> inheritanceChain = new ArrayList<>();
        inheritanceChain.add(id);
        if (parentNode != null) {
            effectiveTextures.putAll(parentNode.effectiveTextures());
            appendDistinct(inheritanceChain, parentNode.inheritanceChain());
        }
        effectiveTextures.putAll(localTextures);
        NavigableMap<ModelId, JsonNode> sourceDocuments = new TreeMap<>();
        if (parentNode != null) {
            sourceDocuments.putAll(parentNode.sourceDocuments());
        }
        sourceDocuments.put(id, json);
        return ModelNode.valid(id, json, effectiveTextures, inheritanceChain, sourceDocuments);
    }

    private ModelId parseParent(ModelId id, JsonNode json, Context context) {
        JsonNode parentNode = json.get("parent");
        if (parentNode == null) {
            return null;
        }
        if (!parentNode.isTextual() || parentNode.textValue().isBlank()) {
            context.error(
                    "PARENT_VALUE_INVALID",
                    id.packPath() + ".parent",
                    "Model parent must be a non-blank resource location");
            return null;
        }
        try {
            return ModelId.parse(parentNode.textValue(), id.namespace());
        } catch (IllegalArgumentException exception) {
            context.error(
                    "PARENT_ID_INVALID",
                    id.packPath() + ".parent",
                    exception.getMessage());
            return null;
        }
    }

    private NavigableMap<String, String> parseTextures(ModelId id, JsonNode json, Context context) {
        NavigableMap<String, String> textures = new TreeMap<>();
        JsonNode textureNode = json.get("textures");
        if (textureNode == null) {
            return textures;
        }
        if (!textureNode.isObject()) {
            context.error(
                    "MODEL_TEXTURES_INVALID",
                    id.packPath() + ".textures",
                    "Model textures must be an object");
            return textures;
        }

        textureNode.fields().forEachRemaining(entry -> {
            String variable = entry.getKey();
            JsonNode value = entry.getValue();
            if (variable.isBlank() || !value.isTextual() || value.textValue().isBlank()) {
                context.error(
                        "MODEL_TEXTURE_VALUE_INVALID",
                        id.packPath() + ".textures." + variable,
                        "Texture binding must have a non-blank string value");
                return;
            }
            textures.put(variable, value.textValue());
        });
        return textures;
    }

    private Optional<TextureId> resolveTexture(
            ModelId modelId,
            String variable,
            NavigableMap<String, String> values,
            Map<String, Optional<TextureId>> resolved,
            Set<String> resolving,
            Context context
    ) {
        if (resolved.containsKey(variable)) {
            return resolved.get(variable);
        }
        if (!values.containsKey(variable)) {
            context.error(
                    "TEXTURE_REFERENCE_MISSING",
                    textureDiagnosticPath(modelId, variable),
                    "Texture variable is not defined: #" + variable);
            return Optional.empty();
        }
        if (!resolving.add(variable)) {
            context.error(
                    "TEXTURE_REFERENCE_CYCLE",
                    textureDiagnosticPath(modelId, variable),
                    "Texture reference cycle detected at #" + variable);
            return Optional.empty();
        }

        String rawValue = values.get(variable);
        Optional<TextureId> result;
        result = resolveTextureValue(
                modelId,
                textureDiagnosticPath(modelId, variable),
                rawValue,
                values,
                resolved,
                resolving,
                context);

        resolving.remove(variable);
        resolved.put(variable, result);
        return result;
    }

    private Optional<TextureId> resolveTextureValue(
            ModelId modelId,
            String diagnosticPath,
            String rawValue,
            NavigableMap<String, String> values,
            Map<String, Optional<TextureId>> resolved,
            Set<String> resolving,
            Context context
    ) {
        if (rawValue.startsWith("#")) {
            String referencedVariable = rawValue.substring(1);
            if (referencedVariable.isBlank() || !values.containsKey(referencedVariable)) {
                context.error(
                        "TEXTURE_REFERENCE_MISSING",
                        diagnosticPath,
                        "Texture variable references an undefined variable: " + rawValue);
                return Optional.empty();
            }
            return resolveTexture(modelId, referencedVariable, values, resolved, resolving, context);
        }
        try {
            TextureId textureId = TextureId.parse(rawValue, modelId.namespace());
            if (!repository.containsTexture(textureId)) {
                context.error(
                        "TEXTURE_MISSING",
                        diagnosticPath,
                        "Texture is not present: " + textureId.resourceLocation());
                return Optional.empty();
            }
            return Optional.of(textureId);
        } catch (IllegalArgumentException exception) {
            context.error("TEXTURE_ID_INVALID", diagnosticPath, exception.getMessage());
            return Optional.empty();
        }
    }

    private List<TextureReference> collectTextureReferences(
            ModelNode root,
            NavigableMap<String, String> effectiveTextures,
            Map<String, Optional<TextureId>> resolved,
            Set<String> resolving,
            Context context
    ) {
        List<TextureReference> references = new ArrayList<>();
        for (ModelId sourceModel : root.inheritanceChain()) {
            JsonNode sourceJson = root.sourceDocuments().get(sourceModel);
            if (sourceJson == null || !sourceJson.has("elements") || !sourceJson.path("elements").isArray()) {
                continue;
            }
            JsonNode elements = sourceJson.path("elements");
            for (int elementIndex = 0; elementIndex < elements.size(); elementIndex++) {
                JsonNode faces = elements.get(elementIndex).get("faces");
                if (faces == null || !faces.isObject()) {
                    continue;
                }
                List<String> faceNames = new ArrayList<>();
                faces.fieldNames().forEachRemaining(faceNames::add);
                Collections.sort(faceNames);
                for (String faceName : faceNames) {
                    JsonNode face = faces.get(faceName);
                    if (face == null || !face.isObject() || !face.has("texture")) {
                        continue;
                    }
                    String diagnosticPath = sourceModel.packPath()
                            + ".elements[" + elementIndex + "].faces." + faceName + ".texture";
                    JsonNode texture = face.get("texture");
                    if (!texture.isTextual() || texture.textValue().isBlank()) {
                        context.error(
                                "MODEL_TEXTURE_REFERENCE_INVALID",
                                diagnosticPath,
                                "A model face texture reference must be a non-blank string");
                        references.add(new TextureReference(sourceModel, diagnosticPath, texture.toString(), Optional.empty()));
                        continue;
                    }
                    Optional<TextureId> resolvedTexture = resolveTextureValue(
                            sourceModel,
                            diagnosticPath,
                            texture.textValue(),
                            effectiveTextures,
                            resolved,
                            resolving,
                            context);
                    references.add(new TextureReference(
                            sourceModel,
                            diagnosticPath,
                            texture.textValue(),
                            resolvedTexture));
                }
            }
        }
        return List.copyOf(references);
    }

    private static String textureDiagnosticPath(ModelId modelId, String variable) {
        return modelId.packPath() + ".textures.#" + variable;
    }

    private static void appendDistinct(List<ModelId> target, List<ModelId> additions) {
        for (ModelId addition : additions) {
            if (!target.contains(addition)) {
                target.add(addition);
            }
        }
    }

    private static String safeMessage(Exception exception) {
        String message = exception.getMessage();
        return message == null || message.isBlank() ? exception.getClass().getSimpleName() : message;
    }

    private record ModelNode(
            ModelId id,
            boolean valid,
            JsonNode sourceJson,
            NavigableMap<String, String> effectiveTextures,
            List<ModelId> inheritanceChain,
            NavigableMap<ModelId, JsonNode> sourceDocuments
    ) {
        private ModelNode {
            effectiveTextures = effectiveTextures == null
                    ? Collections.unmodifiableNavigableMap(new TreeMap<>())
                    : Collections.unmodifiableNavigableMap(new TreeMap<>(effectiveTextures));
            inheritanceChain = inheritanceChain == null ? List.of() : List.copyOf(inheritanceChain);
            sourceJson = sourceJson == null ? JsonCodec.mapper().createObjectNode() : sourceJson.deepCopy();
            TreeMap<ModelId, JsonNode> documents = new TreeMap<>();
            if (sourceDocuments != null) {
                sourceDocuments.forEach((modelId, document) -> documents.put(modelId, document.deepCopy()));
            }
            sourceDocuments = Collections.unmodifiableNavigableMap(documents);
        }

        private static ModelNode valid(
                ModelId id,
                JsonNode sourceJson,
                NavigableMap<String, String> effectiveTextures,
                List<ModelId> inheritanceChain,
                NavigableMap<ModelId, JsonNode> sourceDocuments
        ) {
            return new ModelNode(id, true, sourceJson, effectiveTextures, inheritanceChain, sourceDocuments);
        }

        private static ModelNode invalid(ModelId id) {
            return new ModelNode(
                    id,
                    false,
                    JsonCodec.mapper().createObjectNode(),
                    new TreeMap<>(),
                    List.of(id),
                    new TreeMap<>());
        }
    }

    private static final class Context {
        private final TreeMap<String, AssetDiagnostic> diagnostics = new TreeMap<>();

        private void error(String code, String path, String message) {
            AssetDiagnostic diagnostic = AssetDiagnostic.error(code, path, message);
            diagnostics.putIfAbsent(key(diagnostic), diagnostic);
        }

        private List<AssetDiagnostic> diagnostics() {
            List<AssetDiagnostic> result = new ArrayList<>(diagnostics.values());
            result.sort(AssetDiagnostic.deterministicOrder());
            return List.copyOf(result);
        }

        private static String key(AssetDiagnostic diagnostic) {
            return diagnostic.path() + "\u0000"
                    + diagnostic.code() + "\u0000"
                    + diagnostic.message();
        }
    }
}
