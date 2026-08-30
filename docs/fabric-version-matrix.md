# Fabric target version matrix

**Status:** active implementation contract; six isolated target artifacts are present, with native pack-list integration verified on 1.21.4 and 26.2

**Audit date:** 2026-08-24

**Scope:** Minecraft/Fabric targets for the Packport runtime artifacts

## Executive decision

Packport must not publish one universal Fabric JAR for every Minecraft
version. The compiler and runtime contracts remain loader-neutral, but the
in-game bridge is compiled and tested against one exact target tuple:

```text
Minecraft version + mappings + loader + API + Loom + Java + test runner
```

The deliverable called “one mod per version” therefore means one versioned
mod artifact per supported target tuple. The artifacts may share the
loader-neutral modules and generated fixtures, but they are separate Gradle
targets and are allowed to contain different mappings-specific hooks.

This distinction is required even when a loader version happens to be
compatible with several Minecraft versions. Resource-pack providers, reload
hooks, screen/list classes, mixin targets, and test APIs are still
version-sensitive.

## Toolchain facts that constrain the matrix

- Fabric Loom is version-independent and can prepare Minecraft versions that
  are not covered by Fabric API. This is a toolchain capability, not a
  promise that the Fabric API or Packport runtime is supported for every
  version.
- Current Loom documentation uses `net.fabricmc.fabric-loom-remap` for
  obfuscated Minecraft versions through 1.21.11 and `net.fabricmc.fabric-loom`
  for non-obfuscated versions beginning with 26.1.
- Fabric's official metadata service is the source of truth for a concrete
  Minecraft/loader/intermediary tuple. A target build must resolve and record
  its exact values instead of copying a loader or API version from another
  target.
- The current official Fabric example branch is `26.2`. At the time of this
  audit its checked-in properties contain `minecraft_version=26.2`,
  `loader_version=0.19.3`, `loom_version=1.17-SNAPSHOT`, and
  `fabric_api_version=0.158.0+26.2`. These values are an auditable example,
  not a cross-version default for Packport.
- Fabric's current automated-testing guide documents server and client
  GameTests for the 26.2 toolchain. The guide says server GameTests run as
  part of `build`, while client GameTests use `runClientGameTest`.

Primary references:

- [Fabric Develop](https://fabricmc.net/develop/)
- [Fabric Loom documentation](https://docs.fabricmc.net/develop/loom/)
- [Fabric automated testing](https://docs.fabricmc.net/develop/automatic-testing)
- [Fabric example mod, 26.2 build](https://github.com/FabricMC/fabric-example-mod/tree/26.2)
- [Fabric example mod, 26.2 properties](https://github.com/FabricMC/fabric-example-mod/blob/26.2/gradle.properties)
- [Fabric version metadata API](https://meta.fabricmc.net/)
- [Fabric loader metadata for 1.14.4](https://meta.fabricmc.net/v2/versions/loader/1.14.4)
- [Fabric loader metadata for 1.21.4](https://meta.fabricmc.net/v2/versions/loader/1.21.4)
- [Fabric API Maven metadata](https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/maven-metadata.xml)
- [Fabric Loom source repository](https://github.com/FabricMC/fabric-loom)

## Target classification

The labels below describe the runtime/toolchain confidence, not whether
Packport's asset compiler can parse a schema. The compiler can ingest all
schema versions listed in the project independently of whether a matching
Fabric runtime artifact exists.

| Minecraft target | Runtime classification | Packport target policy | Current evidence and limits |
| --- | --- | --- | --- |
| `1.7.10` | Legacy Fabric / community | Optional legacy artifact; never label it “official Fabric” | Isolated target builds and validates the remapped mod metadata/entrypoint. A full supported launch still requires a complete 64-bit JDK 8 and an explicit EULA-accepted runtime. Native pack-list/provider integration is not yet implemented. |
| `1.8.9` | Legacy Fabric / community | Optional legacy artifact | Isolated target builds and its client smoke reaches the real mod entrypoint and passes the Java-8-compatible immutable-pack contract. Native pack-list/provider integration is not yet implemented. |
| `1.12.2` | Legacy Fabric / community | Optional legacy artifact | Isolated target builds and reaches the real entrypoint. The client smoke is blocked after initialization by the old JNA/NarratorOSX binary on this macOS ARM/Java 25 environment; native pack-list/provider integration is not yet implemented. |
| `1.14.4` | Official Fabric historical line | Experimental historical artifact | Isolated target resolves the exact official tuple and passes real client/server launch smokes. The target-local pack contract is verified, but the native pack-list/provider hook is not yet implemented. |
| `1.21.4` | Official Fabric obfuscated line | Experimental target; native smoke integration verified | `fabric-targets/1.21.4/` resolves the remapping Loom tuple, injects a virtual pack into the native client list, verifies `COMPATIBLE`/source-version metadata, reloads it, and passes server/client GameTests. Production ZIP/MigrationPlan composition remains. |
| `26.2` | Official Fabric modern, non-obfuscated line | Experimental target; native smoke integration verified | `fabric-targets/26.2/` resolves the non-remapping Loom tuple, injects a virtual pack into the native client list, verifies `COMPATIBLE`/source-version metadata, reloads it, and passes server/client GameTests. Production ZIP/MigrationPlan composition remains. |

### Interpretation of the legacy rows

“Legacy Fabric / community” is a positive classification for an isolated
artifact, but it is not equivalent to official Fabric support. Legacy Fabric
describes itself as a project based on Fabric whose purpose is to bring
Fabric-style tooling to older versions. Its published range is 1.3 through
1.14 snapshots, and its repositories contain version-specific API and
mapping material for the 1.7.10, 1.8.9, and 1.12.2 rows. The artifacts now
exist, but their support claims remain bounded by the launch evidence recorded
above.

The legacy targets must consequently be isolated from the official target
projects. They may require a different Java level, older Loom behavior,
different entrypoint names, and a smoke-test strategy instead of the current
Fabric GameTest DSL. A successful compile is not enough to call a legacy
target supported: Packport must launch the client and prove that a virtual
resource is visible after a reload.

Primary Legacy Fabric references:

- [Legacy Fabric home and supported range](https://legacyfabric.net/)
- [Legacy Fabric usage example](https://legacyfabric.net/usage.html)
- [Legacy Fabric API repository and tested-version table](https://github.com/Legacy-Fabric/fabric)
- [Legacy Fabric Maven repository](https://repo.legacyfabric.net/)
- [Legacy Fabric metadata API](https://github.com/Legacy-Fabric/legacy-meta)

## Concrete build and test matrix

The following is the acceptance matrix for target modules. All six target
projects now exist as isolated Gradle builds. Only the two modern projects have
the native provider/list/reload GameTest gate; historical targets use the
strongest smoke strategy their APIs and runtime environment support.

| CI job / target | Required build | Required runtime test | Required status |
| --- | --- | --- | --- |
| `core-jvm` | `./gradlew test` and `./gradlew build` from the root | JSON/schema, dependency, model/raster, cache, and runtime-contract tests with no Minecraft process | Must pass for every change |
| `fabric-legacy-1.7.10` | `cd fabric-targets/1.7.10 && ./gradlew clean build --no-daemon` | `smokeCheck` verifies the remapped JAR contains the real mod and pinned metadata; server entrypoint was observed; full client/server support awaits a complete JDK 8 and EULA-accepted run | Artifact verified; runtime support pending JDK 8 environment and native provider hook |
| `fabric-legacy-1.8.9` | `cd fabric-targets/1.8.9 && ./gradlew clean build --no-daemon` | `runClient -PpackportSmoke=true` reaches the real entrypoint and prints `PACKPORT_LEGACY_SMOKE_PASS`; local immutable-pack smoke passes | Experimental artifact; native provider/list/reload hook remains |
| `fabric-legacy-1.12.2` | `cd fabric-targets/1.12.2 && ./gradlew clean build --no-daemon` | Entrypoint is reached; client smoke is blocked by JNA/NarratorOSX on macOS ARM/Java 25 and the server requires explicit EULA acceptance | Experimental artifact; runtime revalidation and native provider hook remain |
| `fabric-1.14.4` | `cd fabric-targets/1.14.4 && ./gradlew clean build --no-daemon` | `verifyClientSmoke` and `verifyServerSmoke` pass with machine-checkable markers; target-local pack contract is checked | Experimental artifact; native provider/list/reload hook remains |
| `fabric-1.21.4` | `./fabric-targets/1.21.4/gradlew -p fabric-targets/1.21.4 clean build --no-daemon` with the remapping Loom plugin | Server GameTest through `build`; client GameTest through `runClientGameTest`; native pack-list/provider, reload, source-version, compatibility, and lookup assertions are green; source archive hash remains | Experimental target; production composition pending |
| `fabric-26.2` | `./fabric-targets/26.2/gradlew -p fabric-targets/26.2 clean build --no-daemon` with the non-remapping Loom plugin | Server GameTest through `build`; client GameTest through `runClientGameTest`; native pack-list/provider, reload, source-version, compatibility, and lookup assertions are green; source archive hash remains | Experimental target; production composition pending |

Every completed runtime job must eventually run the same fixture pack and
assert the same outcomes:

1. the pack remains selectable in the normal client pack list;
2. the displayed metadata includes the original source Minecraft version;
3. a Packport-adapted pack does not receive the vanilla incompatible-pack red
   overlay merely because its source `pack_format` predates the client;
4. the adapted virtual resources are available after reload;
5. the original archive's bytes and digest are unchanged.

The two current targets prove items 1–4 for a synthetic immutable fixture in
real server/client GameTests. The remaining item is the source archive
immutability/hash check on a full converted pack, alongside the
MigrationPlan-to-runtime composition path.

The target-specific assertions may use different hooks and mappings, but
their fixture IDs and expected outcomes must remain shared. This keeps a
regression in one version visible without forcing the common core to depend
on Minecraft classes.

## Version-resolution rules for implementation

Before adding a target module, record a target manifest containing at least:

```text
minecraft_version
loader_version
mappings_version
fabric_api_version (or Legacy Fabric API version)
loom_version
gradle_version
java_runtime
game-test capability and invocation
```

The manifest must include the source URL and the date it was resolved. CI
should fail when a target has a missing or placeholder value. A target may be
marked `experimental` while its tuple is being validated, but it must not be
published as supported based on a compile-only result.

Use the official Fabric metadata endpoint for modern/official targets:

```text
https://meta.fabricmc.net/v2/versions/game
https://meta.fabricmc.net/v2/versions/loader/<minecraft-version>
```

Use Legacy Fabric metadata and Maven repositories for the legacy targets. Do
not silently substitute modern Fabric API coordinates for Legacy Fabric API
coordinates. Do not assume that a current loader version, Loom snapshot, or
Fabric API version is valid for all rows simply because the loader metadata
lists a game version.

## What is explicitly not promised

- A single JAR that works on `1.7.10`, `1.8.9`, `1.12.2`, `1.14.4`, `1.21.4`,
  and `26.2`.
- Official Fabric support for the three Legacy Fabric rows.
- GameTest availability or identical GameTest task names on Legacy Fabric or
  the historical 1.14.4 line.
- A green runtime target based only on root JVM tests.
- A pack-list or overlay implementation that is portable without a target
  mapping-specific bridge.

This boundary lets Packport ship honest versioned artifacts while keeping the
asset compiler reusable and testable offline.
