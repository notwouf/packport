# ADR-0003 — Expose a Virtual Resource Pack and Keep Source Pack Immutable

- **Status:** Accepted
- **Date:** 2026-08-20

## Context

Modifying or overwriting a user's original resource pack ZIP archive makes conversion destructive, complicates troubleshooting, and prevents multiple conversion profiles or target versions from coexisting cleanly. Furthermore, simple path renames should not force unnecessary image processing overhead.

## Decision

The runtime layer exposes a `VirtualResourcePack` wrapping the original source pack archive and the generated `MigrationPlan`. Direct resource lookups are handled lazily and zero-copy wherever possible. Heavy asset transformations—UV remapping, sprite sheet slicing, layer composition, JSON compilation—output generated files into a content-addressed disk cache keyed by inputs, configuration, and schema version.

An offline standalone ZIP exporter is provided via the CLI tool.

## Consequences

- Source resource packs remain completely untouched and can be reused freely.
- The game runtime converts only the specific assets requested during resource reloading.
- Disk caching must be versioned, invalidatable, and resilient against corrupted or partial writes.
- Equivalence between in-game virtual pack loading and CLI exported ZIP files must be continuously verified by tests.

## Alternatives Rejected

- Overwriting the source resource pack ZIP archive in-place.
- Generating all transformed resources in memory at game launch without disk caching.
- Maintaining transformed full copies of resource packs on disk without provenance tracking.

## Re-examination Criteria

If a specific mod loader or platform cannot support virtual resource pack interception, a thin adapter wrapper may utilize a temporary exported directory; however, this fallback must reside entirely within the runtime adapter layer and must not alter `adapter-core` contracts.
