# Fabric runtime — M4 audit

**Status:** loader-neutral contract plus six isolated, version-pinned Fabric target artifacts; native pack-list/provider smoke integration is green for 1.21.4 and 26.2
**Audit date:** 2026-08-24
**Scope:** `adapter-runtime-common/`, `adapter-fabric/`, all six `fabric-targets/*/` projects, and their validation

This document records the loader-neutral runtime slice and the version-pinned
bindings. It follows [ADR-0002](adr/0002-loader-agnostic-core.md)
by keeping loader APIs outside the common contract and [ADR-0003](adr/0003-virtual-resource-pack.md)
by making the virtual pack read-only and deterministic.

## What was added

### `adapter-runtime-common`

The module has no Minecraft, Fabric, Loom, or `adapter-core` dependency.

- `ResourceId` validates a lowercase namespace and a safe resource path.
- `VirtualResource` owns an immutable byte snapshot, exposes a fresh input
  stream for each read, and returns a defensive copy when bytes are requested.
- `VirtualResourcePack` exposes only namespace discovery, `lookup`,
  deterministic `list`, and a read-only marker. There is no write, replace, or
  delete operation.
- `ImmutableVirtualResourcePack` takes a deep snapshot of the supplied map and
  byte arrays.
- `RuntimeDiagnostic`, `RuntimeDiagnosticReport`, and
  `RuntimeDiagnosticSink` provide structured, immutable diagnostics.
- `CollectingRuntimeDiagnosticSink` is a thread-safe test/runtime collector;
  it does not prescribe a logging implementation.

The current implementation is deliberately memory-backed. A later runtime
slice can implement the same interface with lazy reads from a source pack and
the content-addressed cache described by ADR-0003.

### `adapter-fabric`

The adapter is split into three explicit version-sensitive ports:

| Port | Responsibility | Must know about Minecraft/Fabric? |
| --- | --- | --- |
| `FabricResourcePackBridge` | Add/remove the virtual pack from the client's resource-pack provider chain | Yes, in the target-specific implementation |
| `FabricReloadBridge` | Connect resource reload start/completion to Packport | Yes, in the target-specific implementation |
| `FabricDiagnosticsBridge` | Forward structured diagnostics to Fabric logging/UI/telemetry | Yes, in the target-specific implementation |

`FabricRuntimeAdapter` owns lifecycle ordering and failure handling:

1. install the virtual resource pack;
2. register the reload observer;
3. roll back the first step if the second step fails;
4. remove the reload observer before removing the resource pack;
5. report invalid resource identifiers and bridge failures structurally.

There are intentionally no `net.fabricmc.*` or `net.minecraft.*` imports in
the common modules. This keeps the contract and lifecycle orchestration
testable with only the JDK while the mapping-specific target code remains
isolated and auditable.

### Version-pinned Fabric targets

Six real Loom-backed projects now produce versioned mod artifacts. The two
modern projects exercise the shared contract inside Minecraft:

- `fabric-targets/1.21.4/` uses the remapping Loom plugin, Java 21, and a
  `1.21.4` server/client GameTest pair.
- `fabric-targets/26.2/` uses the non-remapping Loom plugin, Java 25, and a
  `26.2` server/client GameTest pair.

Both modern targets instantiate the shared immutable runtime pack, inject it into
Minecraft's native client pack repository, carry adapted-pack metadata with
source version `1.8.9`, select it, reload resources, and read the virtual
resource through the native `ResourceManager`. Their client tests also verify
the native `COMPATIBLE` state and produce a screenshot. These are genuine
Minecraft runtime smoke tests for the native pack-list/provider boundary.

The historical projects are deliberately isolated because their mappings,
Java level, Fabric API line, and test APIs differ:

- `fabric-targets/1.14.4/` resolves the official historical tuple and passes
  real client/server launch smokes with a target-local Java-8-compatible pack
  contract.
- `fabric-targets/1.8.9/` builds and passes a real client launch smoke with a
  target-local immutable-pack contract.
- `fabric-targets/1.7.10/` builds, passes remapped-artefact smoke checks, and
  reaches the real server entrypoint; a complete JDK 8 is still required for a
  supported full launch.
- `fabric-targets/1.12.2/` builds and reaches the real client entrypoint, but
  the local client run is blocked afterwards by the old JNA/NarratorOSX binary
  on macOS ARM with Java 25. The target README records the EULA/JDK/runtime
  conditions for revalidation.

These historical smokes validate target loading and the immutable contract;
they do not claim native pack-list/provider integration.

The fixture is intentionally one in-memory resource. The production
composition that reads a user's converted ZIP, builds a virtual pack from a
`MigrationPlan`, and proves source-archive hash preservation is still a later
runtime slice.

The exact target commands and pinned tuples are recorded in
[`docs/fabric-version-matrix.md`](fabric-version-matrix.md) and in each target
README.

## Why the target provider/list hook remains isolated

The official Fabric documentation currently describes the GameTest setup for
Minecraft 26.2 using a Loom/Fabric API configuration, separate GameTest source
sets, and `fabric-gametest`/`fabric-client-gametest` entrypoints. It also states
that server GameTests run with `build` and client GameTests with
`runClientGameTest`:

- [Fabric automated testing](https://docs.fabricmc.net/develop/automatic-testing)
- [Fabric porting guidance](https://docs.fabricmc.net/develop/porting/)
- [Fabric example mod](https://github.com/FabricMC/fabric-example-mod)

Those instructions are versioned guidance, not a stable dependency matrix for
Packport. The current repository root targets Java 21 and does not select a
Minecraft release, Yarn mappings, Fabric Loader, Fabric API, or Loom version.
The Fabric documentation explicitly recommends obtaining the matching versions
from the Fabric Develop site when a target release is chosen:

- [Fabric Develop](https://fabricmc.net/develop/)

The official Fabric API tracker still lists a general virtual-resource-pack API
as future Resource Loader work. The current targets consequently implement
their provider boundary directly against the resolved Minecraft classes rather
than assuming a version-neutral Fabric API:

- [Fabric API Resource Loader v1 tracking issue](https://github.com/FabricMC/fabric-api/issues/4574)
- [Fabric API repository](https://github.com/FabricMC/fabric-api)

The repository adds the Loom projects, mixins, virtual `PackResources`, and
GameTests only inside the version-pinned target directories that support them.
The root remains a plain-Java build and does not imply that it covers Minecraft
runtime behavior. Every future target must repeat this mapping-specific
integration and test gate independently.

## Dependency contract

| Layer | Required now | Version policy |
| --- | --- | --- |
| Offline common contract and orchestration tests | JDK 21 only | No external dependency |
| Minecraft/Fabric bridge | Minecraft client, matching Yarn mappings, Fabric Loader, Fabric API, Fabric Loom | Select as one verified target tuple from Fabric Develop; do not copy a version from this prototype |
| Server GameTest | Same tuple plus Fabric GameTest API and a test source set | Enable only in the versioned Loom project |
| Client GameTest | Same tuple plus client GameTest support and a graphical/headless display | Enable only in CI/runtime environments that provide the required display setup |

Fabric API is modular and its official repository documents both the aggregate
dependency and individual modules. The exact module coordinates and versions
must remain properties of the selected Loom project, not of this loader-neutral
prototype.

## Offline validation

The two self-tests are framework-free Java tests and are wrapped in the root
Gradle build as JUnit tests. They cover the behavior that
must not require Minecraft:

- deep immutability of resource bytes and diagnostic metadata;
- deterministic lookup and namespace/prefix listing;
- rejection of traversal and ambiguous resource identifiers;
- Fabric adapter lifecycle idempotence and rollback;
- forwarding of reload diagnostics and invalid lookup diagnostics.

Run the direct contract checks without touching the root build:

```sh
set -eu

work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT

mkdir -p "$work/common-main" "$work/common-test" "$work/fabric-main" "$work/fabric-test"

javac --release 21 \
  -d "$work/common-main" \
  $(find adapter-runtime-common/src/main/java -name '*.java' -print)

javac --release 21 \
  -cp "$work/common-main" \
  -d "$work/common-test" \
  $(find adapter-runtime-common/src/test/java -name '*.java' -print)

java -cp "$work/common-main:$work/common-test" \
  com.packport.runtime.RuntimeContractTest

javac --release 21 \
  -cp "$work/common-main" \
  -d "$work/fabric-main" \
  $(find adapter-fabric/src/main/java -name '*.java' -print)

javac --release 21 \
  -cp "$work/common-main:$work/fabric-main" \
  -d "$work/fabric-test" \
  $(find adapter-fabric/src/test/java -name '*.java' -print)

java -cp "$work/common-main:$work/fabric-main:$work/fabric-test" \
  com.packport.fabric.FabricRuntimeAdapterTest
```

The root `./gradlew test` and these direct commands validate only the
loader-neutral contract. They do not launch Minecraft and do not verify a real
Fabric resource-pack hook.

## Remaining Fabric binding sequence

The target tuples are selected and the target artifacts are buildable. The
modern native smoke hooks are green; historical targets still need their
mapping-specific native pack-list work. The remaining production work should
proceed behind the existing ports in this order:

1. Compose a virtual pack from `MigrationPlan` and the converted/source pack
   for each target. The bridge must preserve provider ordering, delegate
   missing resources to the normal pack chain, and never write to the source
   pack.
2. Compare a runtime lookup against the CLI-exported pack for the same fixture,
   and assert that the original source archive's bytes and hash are unchanged.
3. Implement `FabricDiagnosticsBridge` using each target release's logger and,
   later, an optional in-game diagnostics surface.
4. Repeat the native provider/list/reload bridge and GameTest gate for each
   historical/future supported matrix entry, starting with 1.14.4.

## GameTest coverage and remaining assertions

The first target-level GameTest slice is implemented and remains a small
contract test rather than a large visual suite:

1. instantiate a one-resource `ImmutableVirtualResourcePack` fixture through
   the target entrypoint;
2. assert the adapted metadata exposes source version `1.8.9` and the overlay
   suppression policy;
3. assert the resource bytes/listing and read-only contract;
4. assert the pack is present in the native list with `COMPATIBLE` state and
   the source version in its description;
5. select it, reload, read the resource through `ResourceManager`, and capture
   a client screenshot;
6. execute the server GameTest through `build`.

The next target-level assertions must add the production composition path,
fallback fixture, and source archive byte/digest comparison before and after
the run.

## Known limitations and explicit non-claims

- The root `settings.gradle.kts` and `build.gradle.kts` include the plain Java
  modules, but no Minecraft/Fabric dependency is declared there; the real
  dependencies live in the isolated target projects.
- The 1.21.4 and 26.2 targets contain `fabric.mod.json`, target-specific native
  `PackResources` providers, client-pack-list mixins, and server/client
  GameTests. The historical targets contain real versioned mod entrypoints and
  target-local smoke contracts, but no native pack-list/provider hook yet. The
  common `adapter-fabric` ports remain the loader-neutral lifecycle boundary;
  they are not a replacement for each target's mapping code.
- The 1.21.4 and 26.2 Minecraft runtimes have been launched by their target
  GameTests, including native pack-list compatibility, reload, and lookup
  assertions.
- The pack implementation is an immutable in-memory snapshot, not yet a lazy
  source-pack/cache adapter.
- The adapter does not yet construct a virtual pack from `MigrationPlan`; that
  composition belongs to the next runtime slice once the core/runtime data
  boundary is finalized.
