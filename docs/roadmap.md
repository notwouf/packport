# Roadmap

The roadmap is structured by capability delivery and exit criteria rather than fixed calendar dates, as primary technical risks lie in mod loader integration points and Minecraft version differences that must be benchmarked.

## Current Product Scope

The runtime MVP deliberately does not introduce a Packport configuration
screen. The client’s native resource-pack list remains the user-facing
surface: an adapted pack must expose its original/source Minecraft version
there, while the adapter marks that pack as compatible with the running target
so the vanilla red incompatible-pack overlay is not shown. Ordinary,
non-adapted packs keep the client’s normal compatibility behavior.

Content-category filters (items, blocks, entities, and similar subsets) are
backlog work. Existing dependency-closure code may continue to support future
experiments, but filters are not part of the current runtime acceptance gate.

## Milestone 0 — Scoping & Architectural Contracts

**Status: Completed in this iteration.**

- Documented project requirements, target architecture, and boundaries.
- Authored initial Architecture Decision Records (ADRs).
- Defined initial vertical slice and testing acceptance criteria.
- Identified open technical questions.

**Exit Criteria:** Design decisions reviewed; Java baseline and target loader versions selected.

## Milestone 1 — Core Compiler & Minimal CLI

**Status: Completed in this iteration (bootstrap scope).**

- Multi-module Gradle build setup with a checked-in Gradle 9.1.0 wrapper.
- Core IR/domain contracts and minimal built-in version schema structures.
- Deterministic, serializable `MigrationPlan` JSON format.
- CLI supporting `detect`, `plan`, and `convert` commands on a 1.8.9 fixture.
- Schema-driven texture directory moves, JSON texture-reference rewrites, metadata migration, and deterministic ZIP export.

**Exit Criteria:** Deterministic offline conversion of a basic test pack.

The bootstrap target is deliberately narrow: it validates the core contracts and resource flow, not the complete Minecraft asset corpus. Version ingestion, semantic diffs, atlases, and model compilation remain Milestone 2/3 work.

## Milestone 2 — Ingestion & Semantic Diff Engine

**Status: In progress — local and official ingestion plus semantic diff slices delivered.**

- [x] Ingestion pipeline for local pack/directory inputs representing distinct Minecraft releases.
- [x] Provenance metadata and content checksum verification.
- [x] Detection of file moves, logical identity changes, and semantic hash changes.
- [x] Automated JSON report generation with classified and unclassified changes.
- [x] CLI exit code for unclassified schema changes (direct distribution: `3`).
- [x] Official manifest/client JAR/asset-index ingestion with verified local caching.
- [x] Full JSON AST and dependency graph diff classification for schema resources with canonical JSON.
- [x] CI wiring that blocks generated schema publication on unclassified changes.

**Exit Criteria:** Ingesting a new version requires zero manual pairwise path mappings for simple changes.

The current M2 slices satisfy the simple move case, explain JSON/dependency changes conservatively, and materialize official release assets without hard-coded version mappings. Remaining work in this area is publication/maintenance automation rather than the core diff contract.

## Milestone 3 — Standard Assets, Models, & Atlases

**Status: In progress — typed model geometry, animation metadata, deterministic raster primitives, atlas packing, and content-addressed storage delivered; compiler integration remains.**

- [x] Logical model/texture identifiers, parent inheritance, texture variables, and dependency diagnostics.
- [x] `.mcmeta` animation metadata parsing with deterministic preservation of unknown fields.
- [x] Typed common block/item model geometry resolution (elements, UVs, rotations, display transforms, overrides).
- [x] Deterministic PNG crop/flip/rotation/nearest-scale primitives and exact subimage discovery.
- [x] Deterministic row-based sprite atlas generation with edge padding/extrusion.
- [x] Content-addressed storage for generated asset bytes.
- [ ] Integrate raster/model outputs into migration-plan execution and virtual-resource resolution.
- [x] Basic ZIP export and model/texture dependency closure primitives.
- [ ] Expose semantic category filtering (items, blocks, entities) as a product feature — deferred by product decision.
- [ ] Extend dependency closure to atlas, font, GUI, and third-party dialect resources.

**Exit Criteria:** MVP converting standard 1.8+ packs to a modern target Minecraft version.

## Milestone 4 — First Mod Loader Runtime

**Status: In progress — loader-neutral contracts, six versioned Fabric target artifacts, and two modern native smoke integrations are delivered; production composition and historical native hooks remain.**

- [x] Read-only virtual-resource-pack and diagnostic contracts.
- [x] Offline Fabric lifecycle orchestration prototype with rollback behavior.
- [x] Pack presentation metadata contract: original/source version and adapted-only suppression policy, with serialized `pack.mcmeta` provenance.
- [x] Version-pinned Fabric smoke targets for 1.21.4 and 26.2, each with server and client GameTests against the shared runtime contract.
- [x] Version-specific Fabric resource-pack provider integration for the 1.21.4 and 26.2 smoke packs.
- [x] Client resource reload and native pack-list metadata/overlay integration for the current targets, without a separate Packport GUI.
- [ ] Compose the runtime pack from `MigrationPlan`/converted ZIP and verify source archive byte/digest preservation.
- [x] Reproducible, version-pinned Fabric mod targets for 1.7.10, 1.8.9, 1.12.2, and 1.14.4, with target-specific smoke evidence and explicit environment limitations.
- [x] Server/client GameTest smoke gate for each currently selected modern target tuple.
- [x] Native provider/list/reload GameTest gate for the current selected target tuples.
- [ ] Native provider/list/reload GameTest gate for each future selected target tuple (historical targets currently have target-local launch smokes only).

**Exit Criteria:** Converted pack loads and renders in game without modifying the source ZIP file.

## Milestone 5 — Historical In-Game GUI Reconstruction

This milestone concerns resource-pack content and in-game screen behavior, not
a standalone Packport configuration GUI. The native Minecraft pack list is the
only required user-facing configuration surface for the MVP.

- `ScreenLayout` solver for Survival Inventory and Crafting Table interfaces.
- GUI sprite extraction and slicing.
- Layout solver positioning modern controls into unused historical regions.
- Coordinated relocation of rendering, hitboxes, tooltips, and slot highlights.
- Automated slot positioning tests and screenshot regression fixtures.

**Exit Criteria:** Historical interface retains visual appearance while remaining fully functional on modern clients.

## Milestone 6 — RenderSchema & Equipment System

- Mesh extraction for entity subsets.
- Structural part matching and topology analysis.
- Surface remapping, texture mirroring, and rotation primitives.
- Equipment layers, armor textures, and entity rendering rules.
- Explicit ambiguity policies for missing surfaces.

**Exit Criteria:** Measurable reduction in entity texture regressions for historical resource packs.

## Milestone 7 — Third-Party Dialects & Semantic Rules

- Step-by-step MCPatcher/OptiFine dialect compilers (CIT, CTM, Custom Sky).
- Custom Entity Models (CEM) and Random Entities support when canonical IR permits.
- Documented manual rules for complex rendering changes.
- Conversion reports cleanly separating vanilla, extension, and unsupported features.

**Exit Criteria:** Supported OptiFine extensions function without introducing version-specific code paths into the core compiler engine.

## Milestone 8 — Multi-Version Continuous Maintenance

- Automated Minecraft release ingestion workflow.
- Schema and diff publishing with complete provenance.
- Continuous classification checks in CI.
- Isolated experimental snapshot support.
- Loader/Java matrix testing and comprehensive visual regression suite.

**Exit Criteria:** Future Minecraft updates generate a short, actionable report requiring minimal review.

## Feature Delivery Priority

```text
1.8+ → Modern Client (Standard Assets)
  → Block/Item Models / Texture Atlases / Animations
  → First Mod Loader Runtime Integration
  → Historical in-game ScreenLayout adaptation (resource-pack content)
  → Meshes / UV Remapping / Armor & Equipment
  → MCPatcher / OptiFine Dialect Support
  → Documented Render Emulations
  → Non-Arbitrary Custom Shaders (Case-by-case basis)
```

*Note: Modern → Ancient conversion remains outside the critical path.*

## Risk Matrix & Mitigation Strategies

| Risk Factor | Mitigation Strategy |
| --- | --- |
| Changing Mod Loader APIs | Isolate adapters per loader/version; keep core engine 100% pure Java. |
| Historical Edge Case Explosion | Rely on schemas, IRs, and generic primitives; write manual rules only for genuine semantic ruptures. |
| Non-Redistributable Asset Data | Separate local ingestion pipelines from published schemas; enforce clear licensing and provenance tracking. |
| Detection False Positives | Expose evidence scores, alternative candidates, and manual user version override. |
| Silent Conversion Approximations | Mandate status logs and warnings; add regression fixtures targeting information loss. |
| Image Processing Bottlenecks | Implement lazy resolution, content-addressed disk caching, and image dimension limits. |
| Intractable GLSL Custom Shaders | Enforce `NON_GENERIC` classification; support custom shaders via known patterns/rules only. |

## Milestone Transition Criteria

A milestone is considered complete ONLY when:

- Architectural contracts are fully documented.
- Test fixtures cover at least one nominal case and one ambiguous edge case.
- Diagnostic reports provide clear, actionable feedback.
- Output generation is 100% deterministic.
- Remaining unresolved items are recorded in the backlog or captured in an ADR.
