# Packport Legacy Fabric target — Minecraft 1.8.9

This is an isolated Gradle project for the exact Legacy Fabric 1.8.9 tuple.
It is intentionally independent from the root build and from the modern
targets.

## Resolved tuple

| Component | Value | Resolution source |
| --- | --- | --- |
| Minecraft | `1.8.9` | Legacy Meta game/loader metadata |
| Loader | `net.fabricmc:fabric-loader:0.19.3` | Legacy Meta `/v1/versions/loader/1.8.9` |
| Intermediary | `net.legacyfabric:intermediary:1.8.9` | Legacy Meta loader metadata |
| Yarn | `net.legacyfabric:yarn:1.8.9+build.604` | Legacy Meta `/v1/versions/loader/1.8.9` |
| Legacy Fabric API | `1.13.5+1.8.9` | Legacy Fabric Maven metadata and Modrinth version metadata |
| Loom | `1.16-SNAPSHOT` | Legacy Fabric example target and Fabric Maven metadata |
| Java bytecode | 8 | Legacy Fabric example build convention |

The build uses `legacy.yarn(minecraft_version, yarn_build)` so Loom selects
the Legacy Fabric intermediary variant rather than silently substituting
modern Fabric mappings.

## Commands

```sh
./gradlew clean build --no-daemon
./gradlew runClient -PpackportSmoke=true --no-daemon
```

`build` compiles and remaps a real Fabric mod. The second command launches
Minecraft 1.8.9 through Loom, loads the Packport entrypoint, validates the
immutable runtime smoke contract, prints `PACKPORT_LEGACY_SMOKE_PASS`, and
exits with status 0. It needs a graphical session because Legacy Fabric 1.8.9
does not expose the modern Fabric GameTest API.

The target-local smoke contract checks that the adapted pack is read-only,
retains source version `1.8.9`, exposes a deterministic resource, and requests
suppression of the vanilla incompatibility marker. A native Minecraft pack
repository/provider mixin is not claimed by this target yet; the launch smoke
therefore proves the real mod/loader/runtime boundary, not native pack-list
rendering.
