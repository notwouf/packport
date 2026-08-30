# Target Architecture

## System Overview

The system is designed as a resource compiler and adapter, supplemented by runtime hooks for features that extend beyond standard resource pack file formats.

```mermaid
flowchart TD
    V[Minecraft Versions] --> I[Ingestion & Extractors]
    I --> S[VersionSchema / RenderSchema / ScreenSchema]
    S --> D[Semantic Diff Engine]
    D --> C[Compatibility Database]

    P[Original Resource Pack] --> VD[Version Detector]
    VD --> MP[Migration Planner]
    C --> MP
    MP --> VRP[Virtual Resource Pack]
    MP --> SL[ScreenLayout Adapter]
    MP --> RA[Renderer Adapter]
    VRP --> MC[Target Minecraft Client]
    SL --> MC
    RA --> MC
```

The nominal workflow is:

```text
Resource Pack + User Config
  → Source Version (Detected or Overridden)
  → Source Schema + Target Schema Comparison
  → Resource Graph & Canonical IRs
  → Migration Plan Generation
  → Virtual Resource Pack & Runtime Hooks
  → Target Minecraft Client
```

## Proposed Module Boundaries

### `adapter-core`

Pure Java library with zero dependencies on Fabric, Forge, NeoForge, or Minecraft classes. It contains:

- Version identifiers and semantic category definitions.
- `VersionSchema`, `RenderSchema`, and `ScreenSchema` data models.
- Canonical Intermediate Representations (IRs) for resources, models, meshes, atlases, fonts, and screens.
- Dependency graph builder and logical identity resolution.
- Semantic diff engine.
- Migration primitives and migration planner.
- Ambiguity policies, fallbacks, and diagnostic logging.
- Cache and resource resolution contracts.

### `adapter-ingest`

Offline build tooling that downloads or extracts raw Minecraft version artifacts, analyzes vanilla resources, and outputs immutable generated schema data. It is not required at runtime: published or cached schemas are consumed as immutable data artifacts.

### `adapter-runtime-common`

Common Minecraft-side abstractions: virtual resource pack implementation,
resource reload lifecycle integration, pack presentation metadata, screen access
wrappers, and render injection hooks. It contains no loader-specific mapping or
API code and does not define a separate Packport configuration UI. The native
Minecraft resource-pack list remains the presentation surface.

### `adapter-fabric`, `adapter-forge`, `adapter-neoforge`

Thin, isolated integration modules. They bridge events, registries, mixins/access wideners, and resource loading APIs of their respective mod loaders to the common runtime contracts.

### `adapter-cli`

Command-line application for version detection, migration planning, pack conversion/export, diagnostic reporting, and CI test execution.

### `compat-db`

Separated into two distinct namespaces:

```text
compat-db/generated/   Generated schemas, diffs, meshes, screens, and derived mappings
compat-db/manual/      Reviewed semantic rules, render emulations, and ambiguity policies
```

Generated files must never be edited manually.

## Intermediate Representations (IRs)

Raw Minecraft file formats are treated as inputs and outputs, never as central internal abstractions.

- `LogicalResource` assigns a persistent semantic identity independent of raw physical file paths.
- `CanonicalModel` fully resolves parent inheritance, texture variables, elements, rotations, and UVs prior to comparison.
- `CanonicalMesh` describes model parts, hierarchy, bounding cubes, faces, pivots, texture dimensions, and mirroring.
- `ScreenLayout` models slots, widgets, labels, text fields, sprites, and dynamic regions with explicit logical roles.
- `CanonicalAtlas`, `CanonicalFont`, and dialect IRs (`CanonicalCIT`, `CanonicalCTM`, `CanonicalSky`, etc.) isolate remaining format changes.

For exact definitions and invariants, see [Domain Model & IR](domain-model.md).

## Migration Execution Pipeline

### 1. Detection

Combines `pack_format`, file paths, known filenames, JSON schemas, asset presence, image dimensions, vanilla fingerprints, and third-party extension syntax. Returns candidate version, confidence score, and supporting evidence. User override always takes precedence.

### 2. Analysis

The pack is indexed in memory without altering files on disk. JSON files are parsed into ASTs, dependency graphs are constructed, and assets are mapped to logical identities where possible.

### 3. Planning

Compares the pack graph against source and target version schemas to assemble generic migration primitives: file renames, sprite slicing/extraction, AST rewriting, UV remapping, model compilation, slot relocation, etc. Every primitive tracks its origin and classification.

### 4. Execution

Direct lookups remain lazy and zero-copy. Expensive operations output compiled assets to a cache keyed by inputs, version schemas, and configuration. Collisions, ambiguities, and information loss are recorded in the migration report.

### 5. Runtime (target architecture)

Each version-specific binding exposes the virtual resource pack to the
Minecraft `ResourceManager` and adapts the native pack-list presentation using
immutable Packport metadata: source Minecraft version and an explicit
adapted/target-compatible state. The 1.21.4 and 26.2 targets implement and
GameTest this boundary; future targets must provide their own mapping-specific
equivalent. The ScreenLayout and Renderer adapters trigger only for historical
behaviors that cannot be expressed via static modern pack files. No separate
Packport configuration screen is part of this boundary.

## Architectural Invariants

1. No pairwise `legacyVersion → modernVersion` mapping matrix shall ever be used as the primary architecture.
2. Migrations must be described by generic primitives and schema data whenever possible.
3. Logical container slot indexing and network protocol slot IDs must NEVER be reordered to achieve a visual layout change.
4. Source resource packs are strictly read-only.
5. An unclassified semantic change in a supported schema is a blocking CI error.
6. Generated artifacts must be 100% reproducible from their source inputs and provenance metadata.
7. Manual rules must compensate for genuine conceptual rendering ruptures, not disguise simple file renames.
8. Adapted packs may suppress the vanilla incompatible-pack marker only through
   explicit compatibility metadata; ordinary packs retain the client default.
9. The original/source Minecraft version is part of adapted-pack presentation
   metadata and must be available to the native pack-list integration.

## Dependency Flow

```text
adapter-fabric  ─┐
adapter-forge   ─┼─> adapter-runtime-common ─> adapter-core
adapter-neoforge┘                 ↑
adapter-cli  ─────────────────────┘
adapter-ingest ────────────────> compat-db/generated
compat-db/manual ─────────────> adapter-core / runtime-common
```

The strict unidirectional dependency flow prevents `adapter-core` from knowing any mod loader APIs or Minecraft classes. This allows the vast majority of conversion and migration logic to be tested offline with mock fixtures.

## Architectural Risks

- **Screen & Rendering Access:** Integration points vary across Minecraft releases; initial spikes must validate a single screen and loader before scaling up.
- **Generated Asset Data:** Derived data artifacts must retain clear provenance and follow explicit caching/distribution rules.
- **Dialect Expansion:** MCPatcher/OptiFine features must be handled as isolated dialect compilers targeting shared IRs.
- **Image Processing Cost:** Transformations must be deterministic, bounded in image size, and safe against malformed inputs.
