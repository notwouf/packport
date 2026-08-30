# Testing Strategy

The project tests migration semantics independently of active Minecraft rendering, supplemented by runtime and visual regression tests for behaviors that cannot be reduced strictly to static files.

## Testing Pyramid

### Core Unit Tests

- Logical identity resolution and mapping verification.
- Version detection scoring and evidence weighting.
- Model parent inheritance and texture variable resolution.
- Typed model geometry resolution (elements, faces, UVs, rotations, display transforms, and overrides).
- AST and canonical IR semantic diffing.
- Deterministic image processing primitives (crop, flip, rotate, channel split/merge).
- Deterministic atlas placement, edge extrusion, and content-addressed cache reads/writes.
- Ambiguity fallback policy execution.
- Model/texture dependency closure (semantic category filtering is deferred and
  is not part of the current runtime acceptance gate).
- Schema and migration plan serialization/deserialization.

*Note: Core unit tests must NOT load any Minecraft or mod loader classes.*

### Contract Tests

- Ingested version schemas adhere strictly to format versioning specifications.
- Migration primitives explicitly declare classification, provenance, and reversibility.
- Runtime loader adapters strictly implement common runtime interface contracts.
- Unclassified changes in vanilla release data trigger automated CI generation failures.

### Fixture Testing

Maintain isolated, minimal resource packs and reference expectations:

```text
fixtures/
  packs/
    vanilla-like-1.8/
    historical-gui-1.8/
    optifine-cit-sample/
    ambiguous-new-surface/
  schemas/
    1.8.9/
    target-mvp/
  expected/
    plans/
    reports/
    exported-packs/
```

Test fixtures must remain small, legible, and easily distributable. Large raw vanilla assets reside exclusively in the ingestion pipeline or authorized test storage.

### Official Artifact Ingestion Tests

`adapter-ingest` tests the official metadata flow with an injected deterministic HTTP client rather than a live network. The suite covers:

- manifest → version metadata → client JAR → asset index resolution;
- materialization of the client JAR's `pack.mcmeta`/`assets/` entries plus all asset-index objects;
- asset-object path resolution and checksum verification;
- verified cache reuse without another request;
- rejection and cleanup of checksum-mismatched downloads.

Live endpoint smoke tests are intentionally separate from the deterministic test suite and must never be required to publish generated schemas.

### Property-Based Testing

For generic compiler primitives:

- Splitting and re-merging sprite sheets restores identical pixel data when marked reversible.
- Applying a horizontal or vertical flip twice yields the exact input image.
- Deterministic conversion of identical inputs generates identical content hashes.
- Category filtering followed by resolution leaves zero unresolved logical dependencies.
- Plan generation never mutates input source files or archives.

### Runtime Integration Tests

For each supported mod loader and version matrix entry:

- Game resource reload with intact, unmodified source pack ZIP.
- Lazy resolution of direct un-transformed assets.
- Cache serving and cache invalidation for transformed/generated assets.
- Error handling and reporting when operations return `BEST_EFFORT` or `NON_GENERIC`.
- Verification that network container slot IDs remain unchanged.
- Native pack-list metadata exposes the original/source Minecraft version.
- Adapted packs do not receive the vanilla red incompatible-pack marker;
  ordinary packs retain the default compatibility behavior.
- No separate Packport configuration screen is required for the runtime MVP.

## Model & Mesh Testing

Compare resolved canonical IRs rather than raw JSON text:

- Models with equivalent inheritance hierarchies but different key orderings.
- Models with fully resolved texture variables.
- Model parts whose string names differ but whose structural geometry matches.
- Part rotations, mirroring flags, and UV coordinates.
- Newly introduced model surfaces explicitly flagged as unmatched.

## In-Game Screen Layout Testing

These tests concern historical Minecraft screen content and interaction, not a
standalone Packport settings GUI.

Assertions must verify at minimum:

- Screen slot coordinates and bounding dimensions.
- Hitboxes, tooltips, highlights, and rendering move together as a single unit.
- Persistent logical slot and widget roles are preserved.
- `containerSlotId` remains untouched.
- Modern controls are placed into designated free space without overlapping historical UI.

## Visual Regression Suite

Maintain controlled rendering scenes for:

```text
Blocks & Items
Particles & Paintings
Entities & Equipment
Survival Inventory / Crafting Table / Smithing Table
GUI Widget Gallery
Fonts & Typography
Sky / Sun / Moon / Custom Sky
```

Visual comparison utilizes:

- Pixel-exact comparison when output is mathematically deterministic.
- Perceptual visual metrics (with documented diff thresholds) when rasterization varies slightly across GPU hardware.
- Visual diff reports generated and archived in CI artifacts.

## Robustness & Security Testing

- ZIP path traversal protection (`..`, unusual path separators, casing collisions).
- Deeply nested or malformed JSON files.
- Exceptionally large, animated, or corrupted image files.
- ZIP archives containing duplicate path entries.
- Corrupted or interrupted disk cache states.
- Resource packs lacking detectable version indicators.
- Manual rules incompatible with target version schemas.

## CI Build Failure Gates

Continuous Integration MUST reject a pull request if:

1. `adapter-core` imports any mod loader or Minecraft runtime class.
2. A generated version schema is not 100% reproducible.
3. A primitive declared as reversible fails round-trip testing on its fixtures.
4. A vanilla resource changes across versions without explicit classification.
5. A migration report drops provenance metadata or status classification.
6. A visual regression test exceeds its documented threshold.
7. A generated database file in `compat-db/generated/` is manually edited.

The repository CI also runs `scripts/verify-schema-publication.sh` against deterministic schema fixtures. The gate treats the CLI's exit code `3` as a publication failure, so an unclassified schema change cannot be promoted silently.
CI also runs `scripts/verify-core-boundary.sh` and byte-for-byte repeats schema ingestion to catch loader coupling and non-deterministic generation.
