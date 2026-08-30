package com.packport.ingest;

import java.util.Map;

public record VersionMetadata(
        String id,
        String type,
        String releaseTime,
        AssetIndexDescriptor assetIndex,
        Map<String, DownloadArtifact> downloads
) {
    public VersionMetadata {
        downloads = downloads == null ? Map.of() : Map.copyOf(downloads);
    }
}
