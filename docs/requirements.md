# Scope and Requirements

## Product Objective

To enable a player running a modern Minecraft client to load a resource pack created for an older Minecraft version (starting from Minecraft 1.7 forward) and obtain a result as visually close as technically possible to how that pack rendered on its native version.

The primary target direction is **forward compatibility** (legacy pack → modern client). Reverse conversion (modern pack → legacy client) is useful for diagnostics and simple cases, but remains secondary because modern resource packs often contain concepts that older clients cannot express.

## Target Personas & Scenarios

### Player

- Enables a historical resource pack in game without requiring manual ZIP editing.
- Optionally specifies or overrides the automatically detected source Minecraft version.
- Toggles specific resource pack categories on or off via filters.
- Receives a clear, legible report when certain elements rely on best-effort fallbacks or are unsupported.

### Resource Pack Maintainer

- Converts a pack ZIP offline via the CLI to inspect or distribute it.
- Compares the converted pack result against vanilla renderings of known target versions.
- Preserves custom overrides and MCPatcher/OptiFine dialects when their semantics are supported.

### Project Maintainer

- Ingests new Minecraft releases into the database.
- Obtains an automated semantic diff between two version schemas.
- Handles unclassified changes without manually editing thousands of path mappings.
- Writes a generic manual rule whenever a genuine semantic breaking change is introduced by Mojang.

## Functional Requirements

| ID | Requirement | Initial Acceptance Criteria |
| --- | --- | --- |
| FR-01 | Infer likely source version | Output includes candidate version, confidence score, and supporting evidence. |
| FR-02 | Allow version override | An explicitly provided version takes precedence over auto-detection and is logged in the report. |
| FR-03 | Describe versions via schemas | Each ingested Minecraft version produces an immutable schema artifact with provenance and checksums. |
| FR-04 | Resolve resources via logical identities | File renames and moves do not rely on hardcoded pairwise path mappings. |
| FR-05 | Migrate resources and metadata | File paths, JSON structures, animations, atlases, fonts, and textures are planned as composable transformations. |
| FR-06 | Compare models semantically | Parents, variables, elements, rotations, UVs, and display settings are resolved prior to comparison. |
| FR-07 | Migrate meshes and UVs where topology matches | Known topological equivalence generates a deterministic copy/flip/mirror/rotate plan. |
| FR-08 | Reconstruct historical GUIs | Historical screen layouts are restored while retaining modern game controls and functionality. |
| FR-09 | Preserve logical container semantics | Client-side visual slot relocations never alter network slot IDs or container protocol indexing. |
| FR-10 | Filter by semantic categories | Category filters enforce logical dependency resolution to prevent broken or internally inconsistent sub-packs. |
| FR-11 | Expose virtual resource pack | The source ZIP remains untouched; simple resources are served lazily and heavy transformations are cached. |
| FR-12 | Support multiple mod loaders | Core engine is reusable by Fabric, Forge, and NeoForge via thin runtime adapter wrappers. |
| FR-13 | Provide offline CLI tooling | Command-line execution enables conversion, testing, CI validation, diagnostics, and export without launching the game. |
| FR-14 | Automated version maintenance | Ingesting a new Minecraft release yields a report classifying additions, removals, and structural changes. |
| FR-15 | Isolate third-party formats | MCPatcher and OptiFine extensions compile into dedicated canonical intermediate representations (IRs). |

## Non-Functional Requirements

- **Determinism:** Given identical source packs, version inputs, and configuration, generated migration plans and artifacts are 100% reproducible.
- **Traceability:** Every generated resource tracks its origin, applied primitives, and confidence score.
- **Data Integrity:** Source resource packs are treated as strictly read-only; disk writes are restricted to the configured cache or explicit CLI export path.
- **Performance:** Path renames and direct resource lookups incur zero image processing overhead; expensive transformations are cached efficiently.
- **Maintainability:** Adding a new Minecraft update primarily requires generating data artifacts and, at most, an isolated semantic rule for genuine rendering ruptures.
- **Observability:** Incompatibilities and warnings are logged per resource, category, and missing primitive.
- **Compatibility Matrix:** Supported Minecraft releases, mod loader versions, and Java runtimes are explicitly versioned rather than implicitly inferred.

## MVP Definition

The Minimum Viable Product (MVP) is achieved when a standard vanilla/texture pack for Minecraft 1.8.9 can be converted to a target modern Minecraft version via the CLI and at least one mod loader runtime, featuring:

- Automatic version detection and manual override.
- Texture file and path renames/relocations.
- Texture and `.mcmeta` animation metadata handling.
- Common block and item model migrations.
- Deterministic migration report generation.
- Automated test fixtures and minimal visual regression checking.

Historical screen layout solver, entity UV remapping, OptiFine extension dialects, and custom render emulations are post-MVP milestones, though their contracts are defined from the outset.

## Explicit Non-Guarantees

- Exact pixel reconstruction for surfaces introduced in modern models that had zero physical counterpart in the source artwork.
- Universal translation of arbitrary GLSL custom core shaders when the underlying rendering pipeline changes.
- Exact reproduction of bug-dependent or private implementation details of historical renderers.
- Reverse conversion (modern → ancient) for concepts that target legacy clients cannot physically express.

## Open Questions to Resolve Before Build

| Topic | Required Decision | Architectural Impact |
| --- | --- | --- |
| Minimum Java Version | Select Java target alongside loader/version matrix | Usable APIs, bytecode target, and distribution |
| MVP Target Release | Choose representative stable modern Minecraft version | Initial schema size, target specs, and test fixtures |
| Multi-Project Build Setup | Gradle multi-project setup is anticipated; confirm configuration | Module isolation, dependencies, and publishing |
| Generated Schema Format | Evaluate JSON vs CBOR vs custom binary versioned schema | Diffability, file size, parsing speed, and backward compatibility |
| Image & JSON Libraries | Select libraries following CLI spike | Memory footprint, performance, and licensing |
| Mojang Data Redistribution | Validate legal and technical strategy for extracted assets | Local caching vs CI artifacts vs release distributions |
| GUI & Render Injection Points | Prototype per loader and version | Feasibility of historical ScreenLayout and render hooks |
| Snapshot Support Policy | Define policy: experimental, opt-in, or excluded from stable releases | Maintenance overhead and stability guarantees |
