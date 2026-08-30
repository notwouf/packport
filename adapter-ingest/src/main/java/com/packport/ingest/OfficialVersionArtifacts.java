package com.packport.ingest;

import java.nio.file.Path;

public record OfficialVersionArtifacts(
        ManifestVersion manifestVersion,
        VersionMetadata metadata,
        Path clientJar,
        Path assetIndexFile,
        AssetIndex assetIndex,
        String manifestSha256,
        String metadataSha1,
        String clientJarSha1,
        String assetIndexSha1
) {
}
