package com.packport.ingest;

public record ManifestVersion(
        String id,
        String type,
        String url,
        String sha1
) {
}
