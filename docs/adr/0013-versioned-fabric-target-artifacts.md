# ADR-0013: Build one Fabric artifact per verified target tuple

## Status

Accepted for the Fabric runtime implementation.

## Context

Packport's input schemas cover Minecraft `1.7.10`, `1.8.9`, `1.12.2`,
`1.14.4`, and `1.21.4`. Fabric tooling does not make those versions one
binary compatibility target:

- the first three rows belong to the Legacy Fabric community line rather
  than the modern official Fabric API line;
- `1.14.4` and `1.21.4` are obfuscated official Fabric targets with
  mappings-specific hooks;
- the modern `26.1+` line is non-obfuscated and uses a different Loom plugin
  family;
- resource-pack provider chains, reload APIs, client pack-list classes, and
  test DSLs are version-sensitive.

The project therefore needs a release structure that can test the user's
requirement of a mod for each supported version without weakening the
loader-neutral core boundary.

## Decision

1. Keep `adapter-core`, `adapter-ingest`, `adapter-runtime-common`, and the
   orchestration contracts loader-neutral.
2. Add one isolated Fabric target project per verified target tuple. The
   target project owns its `fabric.mod.json`, Loom plugin, mappings, loader/API
   coordinates, mixins, resource-pack bridge, and Minecraft/GameTest sources.
3. Share fixtures, expected outcomes, and target-independent test helpers
   across target projects, but do not share mapping-specific mixin classes
   between incompatible Minecraft lines.
4. Treat Legacy Fabric targets as explicitly community-supported profiles with
   their own manifests and smoke-test gates. They must never be described as
   official Fabric targets.
5. Require a target to pass a real client/runtime test before it is marked
   supported. A compile-only artifact is `experimental`.
6. Use the normal client resource-pack list as the product surface. Packport
   does not require a separate GUI: target bridges expose source-version
   metadata and suppress the false incompatible-pack overlay as part of the
   normal pack-list behavior.

The implementation now contains isolated targets for official Fabric `1.21.4`
and `26.2`, official historical Fabric `1.14.4`, and Legacy Fabric `1.7.10`,
`1.8.9`, and `1.12.2`. The two modern targets compile and launch real
Minecraft server/client GameTests against the shared runtime contract. The
historical targets compile real versioned mods and use the strongest available
launch/artefact smoke for their older toolchains; their native resource-pack
provider/list bridges remain separate follow-up work. The exact evidence and
environment limitations are maintained in the [target matrix](../fabric-version-matrix.md).

The exact target matrix and the acceptance checks are maintained in
[the Fabric target version matrix](../fabric-version-matrix.md).

## Consequences

Positive:

- each published JAR has a precise compatibility claim;
- a mapping or loader change is isolated to the target it affects;
- modern official Fabric GameTests can gate the modern target without making
  the core build depend on Minecraft;
- older community targets can use smoke tests when the modern GameTest DSL is
  unavailable;
- users see the original pack version in the normal pack list instead of
  opening a second Packport screen.

Costs:

- Gradle configuration and CI jobs are repeated per target;
- dependency resolution and runtime caches are larger;
- legacy targets need separate maintenance and may remain experimental;
- the same fixture must be run against several target-specific hooks.

## Rejected alternatives

### One universal Fabric JAR

Rejected because a single remapped artifact cannot safely encode the
mapping-specific provider, reload, pack-list, and mixin contracts across
obfuscated, non-obfuscated, official, and Legacy Fabric lines.

### Compile the oldest target and rely on loader compatibility

Rejected because loader compatibility does not guarantee compatible Minecraft
classes, resource-pack APIs, or client screens. It would also make the modern
GameTest gate meaningless.

### A separate Packport GUI

Rejected for this scope. The required user-facing behavior belongs in the
normal resource-pack list: source-version metadata is displayed there and the
false incompatible-pack overlay is removed there.

## Re-examination criteria

Revisit this decision if Fabric publishes a stable, version-neutral resource
pack provider and reload contract that can be consumed without mappings
specific hooks, or if the supported target set changes enough that a
different artifact strategy is demonstrably cheaper without weakening the
runtime tests.
