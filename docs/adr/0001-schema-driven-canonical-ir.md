# ADR-0001 — Drive Migrations via Version Schemas and Canonical IRs

- **Status:** Accepted
- **Date:** 2026-08-20

## Context

As Minecraft evolves across releases, Mojang continuously alters file paths, resource names, JSON structures, texture atlases, models, meshes, and rendering contracts. Maintaining an explicit pairwise mapping table (`legacyVersion → targetVersion`) creates a combinatorial matrix that rapidly becomes unmaintainable.

Furthermore, raw file comparison is insufficient: two syntactically distinct JSON files can yield identical rendered model geometry, while an identical texture file path can change functional roles across releases.

## Decision

Every supported Minecraft version produces a `VersionSchema`, supplemented where necessary by a `RenderSchema` and a `ScreenLayout` schema. Version-specific formats are converted into Canonical Intermediate Representations (IRs) prior to diffing or comparison.

Migrations compose successive version boundaries (`1.8 → 1.9 → 1.10`) or resolve logical asset identities directly when intermediate file transformations do not need to be materialized on disk.

## Consequences

### Positive

- Adding support for a new Minecraft version primarily requires generating version schema data.
- File renames and relocations are automatically detected via logical resource identities and asset dependency graphs.
- Block/item models and entity meshes are compared based on underlying geometry and semantics rather than text syntax.
- Manual rules remain generic, reusable, and isolated to genuine conceptual rendering changes.

### Negative

- Automated extraction tooling must be built and versioned for Minecraft releases.
- Overall migration quality depends directly on the completeness and precision of extracted schemas.
- Inherently ambiguous edge cases still require explicit ambiguity fallback policies.

## Alternatives Rejected

- Maintaining a full pairwise matrix of hardcoded path mappings.
- Comparing assets strictly by raw file paths and content hashes.
- Implementing separate conversion engines per Minecraft version without shared intermediate representations.

## Re-examination Criteria

To be re-evaluated only if a specific migration scenario cannot be modeled using version schemas and IRs without reintroducing pairwise version coupling. In such an event, the limitation must be explicitly documented rather than bypassed silently.
