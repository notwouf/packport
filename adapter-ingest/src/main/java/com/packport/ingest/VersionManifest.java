package com.packport.ingest;

import java.util.List;

public record VersionManifest(
        ManifestLatest latest,
        List<ManifestVersion> versions
) {
    public VersionManifest {
        versions = versions == null ? List.of() : List.copyOf(versions);
    }

    public record ManifestLatest(String release, String snapshot) {
    }
}
