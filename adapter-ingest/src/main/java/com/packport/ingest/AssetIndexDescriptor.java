package com.packport.ingest;

public record AssetIndexDescriptor(
        String id,
        String sha1,
        long size,
        long totalSize,
        String url
) {
}
