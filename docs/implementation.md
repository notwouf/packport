# Initial Implementation Plan

This document converts the design architecture into an actionable, verifiable vertical slice. The goal is to rapidly achieve a functional offline CLI conversion tool, then integrate version-pinned mod loader runtimes once core contracts are stabilized. The runtime user experience is deliberately embedded in Minecraft’s native resource-pack list; no separate Packport GUI is required.

## Recommended Vertical Slice

```text
Minecraft 1.8.9 Pack
  → Source Version Detection / Manual Override
  → Target Schema Fixed for MVP Release
  → Logical Resource Indexing
  → File Renames + Textures + .mcmeta Animations
  → Common Block & Item Models
  → JSON Migration Plan & Report Generation
  → Deterministic ZIP Export
```

The initial slice must not start with GLSL shaders, complex GUIs, or entity model remapping, as those depend on harder-to-validate contracts and would delay testing the core compiler engine.

## M1 Bootstrap Delivered

The first implementation slice uses the following temporary-but-reproducible baseline:

- Gradle 9.1.0 wrapper;
- Java 21 bytecode target (`--release 21`), compiled with the local JDK when newer;
- Jackson 2.18.3 for deterministic JSON parsing and serialization;
- source fixture detected as Minecraft 1.8.9;
- built-in target schema fixed at Minecraft 1.21.4 for the first CLI flow;
- no loader or Minecraft runtime dependency in `adapter-core`.

The slice currently handles resource indexing, source detection, `textures/blocks` → `textures/block`, `textures/items` → `textures/item`, JSON texture-reference rewrites, `pack.mcmeta` migration, internal dependency-closure checks, and deterministic ZIP export. Category filtering remains an internal planner capability for fixtures; the player-facing items/blocks/entities filter is deliberately deferred. The built-in schemas are bootstrap fixtures; they are not a substitute for the Milestone 2 ingestion pipeline.

## Work Packages

### Package A — Project Bootstrap & Core Contracts

- Select target Java version and configure multi-project Gradle build.
- Establish module directory structure and unidirectional dependency rules.
- Define error structures, diagnostic logging, version identifiers, and report format.
- Add minimal schema templates and versioned test fixtures.

**Deliverable:** Project compiles, executes core unit tests, and serializes a baseline `MigrationPlan`.

### Package B — Domain Model & Canonical IRs

- Implement `VersionSchema`, `LogicalResource`, `CanonicalModel`, `CanonicalMesh`, and `ScreenLayout`. **Delivered for the current M3 slice:** `CanonicalModel` now represents resolved standard block/item elements, faces, UVs, rotations, display transforms, and item overrides without Minecraft classes.
- Enforce validation rules and invariant checks.
- Attach provenance metadata to all domain artifacts.
- Write unit tests for syntactically different yet semantically identical JSON models.

**Deliverable:** Canonical domain types can be manipulated without loading Minecraft or mod loader classes.

### Package C — Version Ingestion Pipeline & Diff Engine

**Slices delivered in M2:** `adapter-ingest` can scan a local pack/directory, generate deterministic resource records with content/semantic hashes, canonical JSON, dependencies, and provenance, and `adapter-cli diff` performs deterministic path/identity matching, JSON AST comparison, and dependency-graph comparison. `MinecraftArtifactClient` additionally resolves official launcher metadata, downloads the version metadata, client JAR, asset index, and individual asset objects into a verified local cache. `OfficialVersionIngestor` materializes the client JAR's `pack.mcmeta`/`assets/` entries together with all asset-index objects into the same schema contract. The local path remains available for deterministic fixture-driven tests.

- Implement ingestion logic for version manifests, client JARs, and asset indices. **Delivered for the first official-artifact slice:** cache entries are checked against the hashes and sizes published by the preceding metadata document, and generated schema provenance records the resolved artifact hashes.
- Extract vanilla assets and generate version schema artifacts with content checksums.
- Build semantic diff engine: additions, deletions, moves, hash equivalence, JSON AST changes, and dependency-graph changes. **Delivered for the current M2 slice.**
- Ensure unclassified semantic changes trigger CI build failures.

**Deliverable:** Clear, legible version diff report for any supported pair of Minecraft releases.

### Package D — Migration Engine & Offline CLI

- Build asset dependency graph resolver.
- Implement primitives: `MoveResource`, `RewriteJsonAST`, `GenerateAnimationMetadata`, and core image transformations.
- Integrate version detection, manual override, model/texture dependency closure, and ZIP export.
- Keep semantic category filtering (items, blocks, entities) behind a deferred product milestone.
- [x] Provide a content-addressed byte cache for generated assets.
- [ ] Add the compiler-keyed transformation index (schema version, pack hash, user config, and compiler version).

**Deliverable:** Deterministic, inspectable offline CLI converter operating on test fixtures.

### Package E — Mod Loader Runtime & Virtual Resource Pack

- Implement resource reload lifecycle hooks for the first target mod loader (Fabric target modules are version-pinned and isolated).
- Serve direct un-transformed resources lazily from the source pack ZIP.
- Serve transformed/generated assets from the disk cache.
- Publish adapted-pack metadata to the native pack list: original/source Minecraft version and an explicit target-compatible state that suppresses the vanilla red incompatible-pack marker for adapted packs only.
- Surface diagnostics and warnings in logs and the native client flow; do not add a separate Packport configuration screen.
- Verify that source pack ZIPs remain strictly read-only.
- Add a real client GameTest for every selected Fabric/Minecraft/Loader/API tuple.

**Deliverable:** First vertical slice running in-game on a supported Minecraft version.

### Package F — Models, Atlases, & Historical In-Game GUI Reconstruction

**M3 preparation delivered:** `adapter-core` now provides pure-Java model parent/texture dependency resolution, typed standard model geometry resolution, cycle and missing-reference diagnostics, legacy plural texture-directory fallback, structured `.mcmeta` animation metadata parsing, deterministic PNG transformation/subimage discovery, row-based atlas generation, and content-addressed artifact storage. It deliberately does not yet turn these outputs into migration-plan/virtual-pack resources.

- [x] Resolve parent model inheritance, texture variables, standard elements, and item override predicates.
- [x] Generate deterministic basic texture atlases and parse animation metadata.
- [ ] Feed generated atlases and animation outputs into migration-plan execution.
- Extract GUI sprites and model the first `ScreenLayout` (Survival Inventory & Crafting Table).
- Relocate slots, hitboxes, and tooltips without modifying network container slot IDs.
- Add regression fixtures for inventory and crafting table interfaces.

**Deliverable:** Functional historical GUI layout, not merely a static background texture placed behind modern controls.

### Package G — RenderSchema & Dialect Compilers

- Extract model parts, pivot points, and UV mapping contracts for entity subsets.
- Implement surface remapping, texture mirroring, and rotation primitives.
- Compile initial MCPatcher/OptiFine dialects (CIT, CTM, Custom Sky) to canonical IRs.
- Integrate documented manual semantic rules.

**Deliverable:** Precise conversion or diagnostic feedback for non-syntactical rendering breakages.

### Package H — Continuous Maintenance Pipeline

- Automate release ingestion, diffing, report generation, and schema publishing.
- Establish automated version/loader compatibility matrix testing.
- Treat any unclassified vanilla asset change as a blocking CI failure.
- Publish regression test fixtures and visual diff reports.

**Deliverable:** Ingesting a new Minecraft release produces a concise, actionable review report instead of requiring manual mapping work.

## Core API Signatures to Stabilize First

```java
interface VersionSchemaProvider {
    VersionSchema load(VersionId version);
}

interface SourceVersionDetector {
    DetectionResult detect(PackInput pack);
}

interface MigrationPlanner {
    MigrationPlan plan(MigrationRequest request);
}

interface ResourceResolver {
    ResourceResult resolve(ResourceRequest request);
}

interface Transformation {
    TransformationResult apply(TransformationContext context);
}
```

*Note: These signatures are illustrative guidelines to isolate domain boundaries and testing; final method signatures will be refined during serialization and caching spikes.*

## Technical Spike Decisions

- Minimum Java runtime version and bytecode compatibility strategy.
- Gradle convention plugins and module publication workflows.
- JSON codec library and binary schema serialization format.
- Image processing library (performance, memory usage, color space handling).
- Caching layer implementation (local filesystem format, cache eviction).
- Mod loader resource interception mechanisms (Fabric resource pack API, mixins, access wideners).
- Licensing and attribution strategy for derived vanilla asset metadata.

## Non-Goals of the First Slice

- Do NOT build a manual path mapping matrix for every historical file rename.
- Do NOT promise exact rendering conversion for arbitrary custom core GLSL shaders.
- Do NOT alter network container slot indexing to achieve visual historical GUI positioning.
- Do NOT build a full cross-version build matrix prior to stabilizing core contracts.
- Do NOT generate untraced or un-reproducible vanilla data artifacts.
