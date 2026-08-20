# Initial Implementation Plan

This document converts the design architecture into an actionable, verifiable vertical slice. The goal is to rapidly achieve a functional offline CLI conversion tool, then integrate mod loader runtimes once core contracts are stabilized.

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

## Work Packages

### Package A — Project Bootstrap & Core Contracts

- Select target Java version and configure multi-project Gradle build.
- Establish module directory structure and unidirectional dependency rules.
- Define error structures, diagnostic logging, version identifiers, and report format.
- Add minimal schema templates and versioned test fixtures.

**Deliverable:** Project compiles, executes core unit tests, and serializes a baseline `MigrationPlan`.

### Package B — Domain Model & Canonical IRs

- Implement `VersionSchema`, `LogicalResource`, `CanonicalModel`, `CanonicalMesh`, and `ScreenLayout`.
- Enforce validation rules and invariant checks.
- Attach provenance metadata to all domain artifacts.
- Write unit tests for syntactically different yet semantically identical JSON models.

**Deliverable:** Canonical domain types can be manipulated without loading Minecraft or mod loader classes.

### Package C — Version Ingestion Pipeline & Diff Engine

- Implement ingestion logic for version manifests, client JARs, and asset indices.
- Extract vanilla assets and generate version schema artifacts with content checksums.
- Build semantic diff engine: additions, deletions, moves, hash equivalence, JSON AST changes.
- Ensure unclassified semantic changes trigger CI build failures.

**Deliverable:** Clear, legible version diff report for any supported pair of Minecraft releases.

### Package D — Migration Engine & Offline CLI

- Build asset dependency graph resolver.
- Implement primitives: `MoveResource`, `RewriteJsonAST`, `GenerateAnimationMetadata`, and core image transformations.
- Integrate version detection, manual override, category filtering, and ZIP export.
- Implement content-addressed cache keyed by schema version, pack hash, user config, and compiler version.

**Deliverable:** Deterministic, inspectable offline CLI converter operating on test fixtures.

### Package E — Mod Loader Runtime & Virtual Resource Pack

- Implement resource reload lifecycle hooks for the first target mod loader (e.g. Fabric).
- Serve direct un-transformed resources lazily from the source pack ZIP.
- Serve transformed/generated assets from the disk cache.
- Surface diagnostics and warnings in logs and configuration UI.
- Verify that source pack ZIPs remain strictly read-only.

**Deliverable:** First vertical slice running in-game on a supported Minecraft version.

### Package F — Models, Atlases, & Historical GUI Reconstruction

- Resolve parent model inheritance, texture variables, and item override predicates.
- Generate required texture atlases and sprite animations.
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
