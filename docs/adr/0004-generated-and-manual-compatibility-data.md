# ADR-0004 — Strictly Separate Generated Version Data from Manual Project Rules

- **Status:** Accepted
- **Date:** 2026-08-20

## Context

Version schemas, canonical meshes, screen layouts, registries, and automated diffs must be derived reproducibly from raw Minecraft version releases. Conversely, genuine conceptual rendering ruptures require reviewed, handwritten semantic rules maintained by the project team.

Mixing generated data with manual rules would prevent auditability and risk automated regeneration overwriting intentional project fixes.

## Decision

The compatibility repository strictly partitions database files:

```text
compat-db/generated/   Immutable artifacts from the ingestion pipeline
compat-db/manual/      Reviewed manual rules, render emulations, and policies
```

Generated files contain complete provenance metadata and are NEVER edited manually. Manual rules specify version boundaries, semantic descriptions, and accompanying test fixtures. Continuous Integration (CI) build gates reject any unclassified asset changes.

## Consequences

- Automated data ingestion and human code review are cleanly separated.
- Manual semantic rules remain concise, auditable, and easily testable.
- Requires maintaining a deterministic, reproducible ingestion pipeline.
- Data artifacts derived from Minecraft assets must follow explicit legal and licensing distribution guidelines.

## Alternatives Rejected

- Directly editing generated version schema files.
- Hardcoding all migration edge cases into version-specific Java code.
- Silently ignoring unclassified differences between version releases.

## Re-examination Criteria

Re-evaluate only if release packaging requires merging generated data and manual rules into a single binary distribution file; even then, logical separation and provenance tracking must be preserved during build generation.
