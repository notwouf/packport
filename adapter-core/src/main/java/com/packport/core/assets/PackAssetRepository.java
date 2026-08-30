package com.packport.core.assets;

import com.packport.core.pack.PackSnapshot;

import java.util.Objects;
import java.util.Optional;

/**
 * Adapter from the core pack snapshot to the asset resolver contracts.
 */
public final class PackAssetRepository implements AssetRepository {
    private final PackSnapshot pack;

    public PackAssetRepository(PackSnapshot pack) {
        this.pack = Objects.requireNonNull(pack, "pack");
    }

    @Override
    public Optional<byte[]> findModel(ModelId modelId) {
        return pack.contains(modelId.packPath())
                ? Optional.of(pack.read(modelId.packPath()))
                : Optional.empty();
    }

    @Override
    public boolean containsTexture(TextureId textureId) {
        String canonicalPath = textureId.packPath();
        if (pack.contains(canonicalPath)) {
            return true;
        }
        // Legacy packs use plural block/item texture directories. The logical
        // texture id remains singular so the resolver can compare both eras.
        if (canonicalPath.contains("/textures/block/")) {
            return pack.contains(canonicalPath.replace("/textures/block/", "/textures/blocks/"));
        }
        if (canonicalPath.contains("/textures/item/")) {
            return pack.contains(canonicalPath.replace("/textures/item/", "/textures/items/"));
        }
        return false;
    }
}
