# Architecture Decision Records (ADRs)

Architecture Decision Records capture structural choices that significantly impact codebase organization, generated data formats, and compatibility guarantees over time.

| ADR | Decision | Status |
| --- | --- | --- |
| [0001](0001-schema-driven-canonical-ir.md) | Drive migrations via version schemas and canonical IRs rather than a giant pairwise matrix | Accepted |
| [0002](0002-loader-agnostic-core.md) | Keep core compiler independent of mod loaders; use thin runtime adapters | Accepted |
| [0003](0003-virtual-resource-pack.md) | Expose virtual resource pack, keep source pack immutable, resolve lazily, cache transformations | Accepted |
| [0004](0004-generated-and-manual-compatibility-data.md) | Strictly separate generated version data from manual semantic rules | Accepted |
| [0005](0005-forward-first-scope.md) | Prioritize legacy pack → modern client compatibility (forward compatibility); treat reverse as best-effort | Accepted |
| [0006](0006-semantic-screen-layout.md) | Represent GUIs via semantic `ScreenLayout` without altering container slot IDs | Accepted |
| [0007](0007-shader-compatibility-policy.md) | Explicitly limit compatibility promises for arbitrary GLSL custom core shaders | Accepted |
| [0008](0008-source-version-detection.md) | Probabilistic source version detection using multi-signal evidence with manual user override | Accepted |

## ADR Format

Each ADR documents the context, decision, consequences, rejected alternatives, and re-examination criteria. An ADR may be superseded by a new ADR over time, but historical records are preserved rather than edited to overwrite past context.
