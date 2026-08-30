package com.packport.core.assets;

import java.util.Optional;

/**
 * Read-only source of model JSON and texture presence information.
 * Implementations may be backed by a loaded pack, a generated schema, or a
 * test fixture; no Minecraft runtime types are required.
 */
public interface AssetRepository {
    /**
     * Returns a defensive copy of the model JSON bytes when the model exists.
     */
    Optional<byte[]> findModel(ModelId modelId);

    /**
     * Returns whether the logical texture has a raster asset in this source.
     */
    boolean containsTexture(TextureId textureId);
}
