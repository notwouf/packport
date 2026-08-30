# Official Minecraft Artifact Ingestion

Milestone 2 provides an ingestion path that resolves an exact Minecraft version from the official launcher metadata and produces the same `VersionSchema` contract as local fixture ingestion.

## CLI

```bash
./gradlew :adapter-cli:run --args="ingest-official 1.21.4 --cache /tmp/packport-cache --output /tmp/1.21.4.schema.json"
```

The version argument is exact. Use `--refresh-manifest` when the cached version manifest should be refreshed. If `--cache` is omitted, the CLI uses `.packport-cache` in the current directory. `--output` is optional; the generated schema is always written to standard output as JSON.

## Cache layout

```text
<cache>/
  manifests/version_manifest_v2.json
  versions/<version>.json
  versions/<version>/client.jar
  asset-indexes/<asset-index-id>.json
  objects/<sha1-prefix>/<sha1>
  materialized/<version>-<asset-index-id>-<client-sha1>/
```

Version metadata supplies the expected SHA-1 and size for the client JAR and asset index. Asset index entries supply the expected SHA-1 and size for individual asset objects. Downloads are first written to temporary files, verified, and then promoted into the cache. An invalid cached artifact is downloaded again.

The official ingestor materializes a deterministic pack directory by merging the client JAR's `pack.mcmeta` and `assets/` entries with every object named by the asset index. It ignores Java classes and other archive content, verifies each content-addressed object, and infers `pack_format` from `pack.mcmeta`. The materialized directory is cache-owned and may require substantial disk space for a full version. The generated schema records the manifest, metadata, client JAR, asset index, and pack checksums in provenance.

## Reproducibility and policy

After a successful run, preserving the cache permits subsequent resolution without network access. The repository intentionally does not commit client JARs, asset indexes, or extracted vanilla assets. Generated schema publication and any redistribution of derived data remain subject to the project's licensing and attribution policy.

The test suite uses an injected deterministic HTTP client, so checksum, cache reuse, and partial-artifact behavior are covered without requiring a live network or local TCP server.
