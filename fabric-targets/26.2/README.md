# Packport Fabric target: Minecraft 26.2

This is the second isolated, version-pinned Fabric target. It follows the
official Fabric 26.2 example configuration and uses the non-remapping Loom
plugin (`net.fabricmc.fabric-loom`) with Java 25.

The target contains:

- a real Fabric `ModInitializer` entrypoint;
- the shared loader-neutral immutable runtime contract;
- a server GameTest configured by Fabric API;
- a client GameTest configured by Fabric API;
- its own Gradle wrapper, settings, properties, and build file.

The target is intentionally disjoint from `fabric-targets/1.21.4` as a Gradle
project, but compiles the same `adapter-runtime-common` sources directly. This
proves that the version-pinned mod can load the real immutable runtime
contract, including source-version metadata and the adapted-pack overlay
policy, in both test environments. The target-specific `PackResources` and
client pack-source mixin make the smoke pack visible in Minecraft's normal
pack list, mark it compatible, expose the source version, and serve it through
the native reload/resource-manager path. Production composition from a
converted user pack remains separate from this in-memory fixture.

## Exact pinned tuple

| Component | Version |
| --- | --- |
| Minecraft | `26.2` |
| Fabric Loader | `0.19.3` |
| Fabric Loom | `1.17-SNAPSHOT` |
| Fabric API | `0.158.0+26.2` |
| Java release | `25` |
| Gradle distribution | `9.5.1` |

These values intentionally match the official `FabricMC/fabric-example-mod`
`26.2` branch at the time this target was created.

## Commands

From the repository root:

```sh
./fabric-targets/26.2/gradlew -p fabric-targets/26.2 clean build --no-daemon
```

The `build` task runs the server GameTest. To verify that the client task is
available:

```sh
./fabric-targets/26.2/gradlew -p fabric-targets/26.2 tasks --all --no-daemon
```

To execute the client GameTest locally:

```sh
./fabric-targets/26.2/gradlew -p fabric-targets/26.2 runClientGameTest --no-daemon
```

The verified client screenshot is written below
`build/run/clientGameTest/screenshots/`. The client test also selects the smoke
pack, reloads it, and reads its resource through Minecraft's `ResourceManager`.

The client test requires a graphical Minecraft runtime. On headless CI, use
the documented production client GameTest/XVFB setup. A dependency, Java, or
display failure must be reported as a failed validation or environment
blocker; it must not be reported as a passing GameTest.
