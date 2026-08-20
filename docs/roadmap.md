# Roadmap

The roadmap is structured by capability delivery and exit criteria rather than fixed calendar dates, as primary technical risks lie in mod loader integration points and Minecraft version differences that must be benchmarked.

## Milestone 0 — Scoping & Architectural Contracts

**Status: Completed in this iteration.**

- Documented project requirements, target architecture, and boundaries.
- Authored initial Architecture Decision Records (ADRs).
- Defined initial vertical slice and testing acceptance criteria.
- Identified open technical questions.

**Exit Criteria:** Design decisions reviewed; Java baseline and target loader versions selected.

## Milestone 1 — Core Compiler & Minimal CLI

**Status: Next Phase.**

- Multi-module Gradle build setup.
- Core IRs and minimal version schema structures.
- Serializable `MigrationPlan` format.
- CLI supporting `detect`, `plan`, and `convert` commands on test fixtures.

**Exit Criteria:** Deterministic offline conversion of a basic test pack.

## Milestone 2 — Ingestion & Semantic Diff Engine

- Ingestion pipeline for at least two distinct Minecraft releases.
- Provenance metadata and content checksum verification.
- Detection of file moves, JSON AST changes, and asset dependency graphs.
- Automated report generation (`AUTO` / `RULE` / `BEST_EFFORT` / `NON_GENERIC`).
- CI build failure gate for unclassified asset changes.

**Exit Criteria:** Ingesting a new version requires zero manual pairwise path mappings for simple changes.

## Milestone 3 — Standard Assets, Models, & Atlases

- Logical resource path resolution.
- Texture files, `.mcmeta` animations, and sprite atlas generation.
- Common block and item model compilation.
- Disk cache and ZIP export functionality.
- Semantic category filtering with automated dependency resolution.

**Exit Criteria:** MVP converting standard 1.8+ packs to a modern target Minecraft version.

## Milestone 4 — First Mod Loader Runtime

- Virtual resource pack implementation.
- Game reload lifecycle integration.
- In-game user configuration interface.
- In-game logging and diagnostic report viewer.
- Loader compatibility matrix testing for initial version target.

**Exit Criteria:** Converted pack loads and renders in game without modifying the source ZIP file.

## Milestone 5 — Historical GUI Reconstruction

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
  → Historical ScreenLayout GUI Reconstruction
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
