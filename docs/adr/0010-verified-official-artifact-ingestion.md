# ADR-0010: Resolve Official Minecraft Artifacts Through a Verified Local Cache

## Status

Accepted.

## Context

Milestone 2 needs version schemas derived from Minecraft releases rather than from a manually maintained pairwise path-mapping table. The official launcher metadata provides the version manifest, version metadata, client JAR, and asset index. Individual asset objects are addressed by their content hash.

The ingestion process must also remain safe to rerun. A partial download or a changed upstream response must not silently become generated compatibility data, and official asset data must not be committed to the source repository.

## Decision

Implement `MinecraftArtifactClient` in `adapter-ingest` with a filesystem cache rooted at a caller-selected directory:

- resolve an exact `VersionId` through the official version manifest;
- cache manifest, version metadata, client JAR, and asset-index files under stable versioned paths;
- validate every cached or newly downloaded artifact against the SHA-1 and size published by the preceding metadata document;
- validate individual asset objects against their content hash;
- use temporary files and an atomic move when promoting a verified download;
- record the resolved artifact hashes in `VersionSchema` provenance;
- keep network access out of `adapter-core` and keep downloaded vanilla data out of Git.

`OfficialVersionIngestor` then reuses the local `SchemaIngestor` contract and materializes a deterministic pack directory by merging the client JAR's `pack.mcmeta` and `assets/` entries with every asset-index object. The pack format is inferred from `pack.mcmeta` when the caller does not provide one, so the ingestion path does not hard-code a release table.

## Consequences

Positive consequences:

- repeated ingestion can run offline after the cache is populated;
- corrupt or truncated artifacts fail before schema generation;
- provenance can explain exactly which upstream artifacts produced a schema;
- the same schema and diff contracts serve local fixtures and official releases.

Trade-offs:

- the first official ingestion requires network access and local disk space;
- the cache layout and HTTP client become part of the ingestion maintenance surface;
- checksum verification protects integrity, but licensing and redistribution policy still apply to any generated or published data.

## Rejected Alternatives

- **Commit Mojang artifacts to the repository:** rejected because of repository size and redistribution concerns.
- **Trust HTTP responses without verification:** rejected because a partial or unexpected response could poison generated schemas.
- **Maintain a hard-coded version-to-path mapping:** rejected because it recreates the pairwise maintenance problem this project is intended to avoid.

## Re-examination Criteria

Revisit this decision if Mojang changes the launcher metadata contract, if a dedicated artifact mirror is required, or if schema publication needs a content-addressed remote cache rather than a local filesystem cache.
