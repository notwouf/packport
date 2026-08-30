package com.packport.ingest;

public record DownloadArtifact(
        String sha1,
        long size,
        String url
) {
}
