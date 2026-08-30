# ADR-0011: Keep the Runtime Prototype Version-Neutral Until a Fabric Target Tuple Is Selected

## Status

Accepted.

## Context

The project needs a read-only virtual resource pack and a lifecycle boundary for a first mod-loader runtime. Fabric resource-pack hooks, mappings, reload APIs, GameTest source sets, and dependency coordinates vary with the selected Minecraft release. The repository currently targets Java 21 for the pure-Java core but has not selected one Minecraft/Fabric/Loom tuple.

Adding a guessed Minecraft dependency now would make the root build version-specific without providing a reliable runtime integration. It would also make a passing offline test easy to mistake for a passing in-game test.

## Decision

Maintain two version-neutral modules:

- `adapter-runtime-common` exposes immutable `ResourceId`, `VirtualResource`, `VirtualResourcePack`, and structured diagnostics;
- `adapter-fabric` exposes bridge interfaces and lifecycle orchestration with rollback, but no `net.fabricmc.*` or `net.minecraft.*` imports.

Both modules are included in the root Gradle build and covered by offline tests. A target-specific Loom module, `fabric.mod.json`, mixins/provider implementation, and GameTest are deferred until one supported Minecraft/Fabric/Loom tuple is selected and recorded.

**Implementation update (2026-08-24):** the selection step has now produced
isolated `1.21.4` and `26.2` Loom projects with real server/client smoke
GameTests. The decision still applies to the native provider, reload, and
pack-list implementation: those mapping-specific bridges remain outside the
root and outside the common contract.

## Consequences

Positive consequences:

- lifecycle and immutability guarantees are tested without launching Minecraft;
- loader-specific code remains behind explicit ports;
- a future GameTest can validate the bridge against one resolved runtime rather than pretending to cover every release.

Trade-offs:

- the current Fabric module is an orchestration prototype, not a playable mod;
- no real resource-manager hook or GameTest is available yet;
- selecting the first target tuple remains a required M4 implementation decision.

## Rejected Alternatives

- **Pin an arbitrary current Fabric release:** rejected because it would conflate architecture validation with a premature compatibility target.
- **Claim GameTest coverage from pure-Java tests:** rejected because those tests do not launch a Minecraft client or resource manager.
- **Couple `adapter-core` to Fabric APIs:** rejected under ADR-0002.

## Re-examination Criteria

Revisit this decision when the first supported Minecraft version, Yarn mappings, Fabric Loader, Fabric API, and Loom versions are selected and reproducibly available in CI. At that point, add a target-specific module and client GameTest without weakening the version-neutral contracts.
