package com.packport.core.assets;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Map;
import java.util.NavigableMap;
import java.util.NavigableSet;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Small immutable repository useful for callers that already have extracted
 * JSON and texture inventory data, and for deterministic unit tests.
 */
public final class InMemoryAssetRepository implements AssetRepository {
    private final NavigableMap<ModelId, byte[]> models;
    private final NavigableSet<TextureId> textures;

    private InMemoryAssetRepository(Map<ModelId, byte[]> models, Set<TextureId> textures) {
        NavigableMap<ModelId, byte[]> modelCopy = new TreeMap<>();
        models.forEach((id, bytes) -> modelCopy.put(id, bytes.clone()));
        this.models = Collections.unmodifiableNavigableMap(modelCopy);
        this.textures = Collections.unmodifiableNavigableSet(new TreeSet<>(textures));
    }

    public static Builder builder() {
        return new Builder();
    }

    @Override
    public Optional<byte[]> findModel(ModelId modelId) {
        byte[] bytes = models.get(modelId);
        return bytes == null ? Optional.empty() : Optional.of(bytes.clone());
    }

    @Override
    public boolean containsTexture(TextureId textureId) {
        return textures.contains(textureId);
    }

    public static final class Builder {
        private final NavigableMap<ModelId, byte[]> models = new TreeMap<>();
        private final NavigableSet<TextureId> textures = new TreeSet<>();

        public Builder model(ModelId id, String json) {
            return model(id, json.getBytes(StandardCharsets.UTF_8));
        }

        public Builder model(ModelId id, byte[] json) {
            models.put(id, json.clone());
            return this;
        }

        public Builder model(String reference, String defaultNamespace, String json) {
            return model(ModelId.parse(reference, defaultNamespace), json);
        }

        public Builder texture(TextureId id) {
            textures.add(id);
            return this;
        }

        public Builder texture(String reference, String defaultNamespace) {
            return texture(TextureId.parse(reference, defaultNamespace));
        }

        public InMemoryAssetRepository build() {
            return new InMemoryAssetRepository(models, textures);
        }
    }
}
