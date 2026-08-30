package com.packport.core.assets;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.Collections;
import java.util.List;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Partial or complete resolution of a root model. The original root JSON is
 * retained so later compiler stages can interpret model fields without this
 * core layer inventing rendering semantics.
 */
public record ResolvedModel(
        ModelId rootModel,
        List<ModelId> inheritanceChain,
        NavigableMap<String, TextureBinding> textures,
        List<ModelId> modelDependencies,
        List<TextureId> textureDependencies,
        JsonNode sourceJson,
        List<TextureReference> textureReferences,
        NavigableMap<ModelId, JsonNode> sourceDocuments
) {
    /**
     * Compatibility constructor for callers interested only in dependency and
     * texture resolution. Geometry-aware callers should use the full value
     * returned by {@link ModelDependencyResolver}.
     */
    public ResolvedModel(
            ModelId rootModel,
            List<ModelId> inheritanceChain,
            NavigableMap<String, TextureBinding> textures,
            List<ModelId> modelDependencies,
            List<TextureId> textureDependencies,
            JsonNode sourceJson,
            List<TextureReference> textureReferences
    ) {
        this(rootModel, inheritanceChain, textures, modelDependencies, textureDependencies,
                sourceJson, textureReferences, new TreeMap<>());
    }

    public ResolvedModel {
        Objects.requireNonNull(rootModel, "rootModel");
        inheritanceChain = inheritanceChain == null ? List.of() : List.copyOf(inheritanceChain);
        NavigableMap<String, TextureBinding> textureCopy = new TreeMap<>();
        if (textures != null) {
            textureCopy.putAll(textures);
        }
        textures = Collections.unmodifiableNavigableMap(textureCopy);
        modelDependencies = modelDependencies == null ? List.of() : List.copyOf(modelDependencies);
        if (textureDependencies == null) {
            textureDependencies = List.of();
        } else {
            textureDependencies = List.copyOf(new TreeSet<>(textureDependencies));
        }
        textureReferences = textureReferences == null ? List.of() : List.copyOf(textureReferences);
        Objects.requireNonNull(sourceJson, "sourceJson");
        sourceJson = sourceJson.deepCopy();
        TreeMap<ModelId, JsonNode> documentCopy = new TreeMap<>();
        if (sourceDocuments != null) {
            sourceDocuments.forEach((modelId, document) -> documentCopy.put(
                    Objects.requireNonNull(modelId, "source document model id"),
                    Objects.requireNonNull(document, "source document").deepCopy()));
        }
        sourceDocuments = Collections.unmodifiableNavigableMap(documentCopy);
    }

    /**
     * Returns a defensive AST copy because Jackson nodes are mutable.
     */
    @Override
    public JsonNode sourceJson() {
        return sourceJson.deepCopy();
    }

    /** Returns defensive copies of every valid document in the inheritance chain. */
    @Override
    public NavigableMap<ModelId, JsonNode> sourceDocuments() {
        TreeMap<ModelId, JsonNode> copy = new TreeMap<>();
        sourceDocuments.forEach((modelId, document) -> copy.put(modelId, document.deepCopy()));
        return Collections.unmodifiableNavigableMap(copy);
    }

    public Optional<TextureId> texture(String variable) {
        TextureBinding binding = textures.get(variable);
        return binding == null ? Optional.empty() : binding.resolvedTexture();
    }

    public boolean hasUnresolvedTextures() {
        return textures.values().stream().anyMatch(binding -> binding.resolvedTexture().isEmpty())
                || textureReferences.stream().anyMatch(reference -> reference.resolvedTexture().isEmpty());
    }
}
