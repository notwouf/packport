# Contributing

The project is in active core implementation. Before contributing code, please read the [requirements](docs/requirements.md), [architecture](docs/architecture.md), and [ADRs](docs/adr/README.md), then check the roadmap status for the boundary you are changing.

## General Rules

- Keep `adapter-core` strictly independent of Fabric, Forge, NeoForge, and Minecraft classes.
- Prefer a generic primitive or schema data over hardcoded single-path mappings.
- Ensure every transformation is deterministic and fully explainable.
- Never modify the source resource pack during conversion.
- Add a test fixture prior to or alongside any fix.
- Document any potential information loss in both the conversion report and the compatibility policy.

## Generated vs Manual Data

```text
compat-db/generated/   DO NOT edit manually
compat-db/manual/      Reviewed and documented semantic rules
```

When ingesting a new Minecraft release:

1. Run the ingestion pipeline with expected version artifacts and fingerprints.
2. Inspect the generated version diff.
3. Classify all automatic changes.
4. Open an ADR or write a manual rule ONLY when a genuine semantic breaking change occurs.
5. Add a test fixture and visual regression test.
6. Preserve the provenance report.

The reusable publication gate is `bash scripts/verify-schema-publication.sh <source-schema.json> <target-schema.json>`. It fails when `adapter-cli diff` reports an unclassified change.

## Adding a Manual Rule

A manual semantic rule must specify:

- The Minecraft version boundary.
- The underlying Minecraft rendering or resource concept that changed.
- Why generic inference is insufficient.
- Preconditions and affected resource categories.
- Expected output and any potential information loss.
- Classification (`RULE`) and reversibility.
- Nominal and ambiguous test fixtures.

A manual rule must never become a dump of hardcoded individual path mappings without structural justification.

## Code Review Criteria

A contribution is ready for review when:

- Related documentation has been updated.
- Core unit tests and fixtures pass.
- Affected loader adapters are tested independently.
- The migration report is clear and legible.
- Any unclassified or newly discovered edge cases are explicitly reported.
