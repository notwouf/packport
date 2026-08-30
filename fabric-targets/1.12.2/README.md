# Packport Legacy Fabric target — Minecraft 1.12.2

This is an isolated Gradle project for the exact Legacy Fabric 1.12.2 tuple.
It is intentionally independent from the root build and from the modern
targets.

## Resolved tuple

| Component | Value | Resolution source |
| --- | --- | --- |
| Minecraft | `1.12.2` | Legacy Meta game/loader metadata |
| Loader | `net.fabricmc:fabric-loader:0.19.3` | Legacy Meta `/v1/versions/loader/1.12.2` |
| Intermediary | `net.legacyfabric:intermediary:1.12.2` | Legacy Meta loader metadata |
| Yarn | `net.legacyfabric:yarn:1.12.2+build.604` | Legacy Meta `/v1/versions/loader/1.12.2` |
| Legacy Fabric API | `1.13.5+1.12.2` | Legacy Fabric Maven metadata and Modrinth version metadata |
| Loom | `1.16-SNAPSHOT` | Legacy Fabric example target and Fabric Maven metadata |
| Java bytecode | 8 | Legacy Fabric example build convention |

The build uses `legacy.yarn(minecraft_version, yarn_build)` so Loom selects
the Legacy Fabric intermediary variant rather than silently substituting
modern Fabric mappings. Legacy Meta currently marks Yarn build 604 as
non-stable for 1.12.2; it is nevertheless the newest exact mapping returned
by the metadata endpoint and resolves from the Legacy Fabric Maven repository.

## Commands

```sh
./gradlew clean build --no-daemon
./gradlew runClient -PpackportSmoke=true --no-daemon
```

`build` compiles and remaps a real Fabric mod. The second command launches
Minecraft 1.12.2 through Loom and reaches the Packport entrypoint, but on the
validated macOS arm64/Java 25 host Minecraft then crashes while initializing
the old `NarratorOSX` JNA library. It therefore must not be reported as a
passing client smoke until it is repeated with a compatible Java/native
runtime. The server launch reaches the entrypoint as well, but requires an
explicit EULA acceptance. Legacy Fabric 1.12.2 does not expose the modern
Fabric GameTest API.

The target-local smoke contract checks that the adapted pack is read-only,
retains source version `1.12.2`, exposes a deterministic resource, and
requests suppression of the vanilla incompatibility marker. A native
Minecraft pack repository/provider mixin is not claimed by this target yet;
the launch attempt therefore proves entrypoint reachability, not native
pack-list rendering.

The recorded client trace is under `run/crash-reports/` after the attempted
smoke. The mod and remapped JAR are still valid artifacts; the runtime
limitation is environment/toolchain-specific rather than a hidden build
failure.
