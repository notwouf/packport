package com.packport.ingest;

import com.packport.core.model.VersionId;
import com.packport.core.model.VersionKind;
import com.packport.core.model.VersionSchema;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;

public final class OfficialVersionIngestor {
    private final MinecraftArtifactClient artifacts;
    private final SchemaIngestor schemaIngestor;

    public OfficialVersionIngestor(MinecraftArtifactClient artifacts) {
        this(artifacts, new SchemaIngestor());
    }

    public OfficialVersionIngestor(MinecraftArtifactClient artifacts, SchemaIngestor schemaIngestor) {
        this.artifacts = artifacts;
        this.schemaIngestor = schemaIngestor;
    }

    public VersionSchema ingest(VersionId version) throws IOException {
        return ingest(version, false);
    }

    public VersionSchema ingest(VersionId version, boolean refreshManifest) throws IOException {
        OfficialVersionArtifacts resolved = artifacts.resolveVersion(version, refreshManifest);
        VersionKind kind = "snapshot".equalsIgnoreCase(resolved.manifestVersion().type())
                ? VersionKind.SNAPSHOT
                : VersionKind.RELEASE;
        Path materializedPack = artifacts.materializeVersionPack(resolved);
        return schemaIngestor.ingest(new SchemaIngestRequest(
                version,
                kind,
                0,
                materializedPack,
                "official-minecraft:" + version.value(),
                Map.of(
                        "manifest", resolved.manifestSha256(),
                        "versionMetadata", resolved.metadataSha1(),
                        "clientJar", resolved.clientJarSha1(),
                        "assetIndex", resolved.assetIndexSha1())));
    }
}
