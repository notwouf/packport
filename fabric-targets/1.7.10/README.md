# Packport Legacy Fabric target — Minecraft 1.7.10

This directory is an isolated Legacy Fabric target. It is intentionally
independent from the root Gradle build and from the other version targets.

## Resolved tuple

| Component | Pinned value |
| --- | --- |
| Minecraft | `1.7.10` |
| mappings | Legacy Yarn `1.7.10+build.603`, generation 1 |
| Fabric Loader | `0.19.3` |
| Legacy Fabric API | `1.13.5+1.7.10` |
| Loom | `1.16.1` + `legacy-looming` |
| Java bytecode | release 8 |
| Gradle | `9.5.1` wrapper |

The loader/mappings tuple is taken from the [Legacy Fabric metadata endpoint](https://meta.legacyfabric.net/v1/versions/loader/1.7.10);
the API coordinate is the published Legacy Fabric API artifact listed by the
[Legacy Fabric usage page](https://legacyfabric.net/usage.html). The values are
pinned here so a failed upstream resolution is reproducible.

## What is implemented

`PackportTargetMod` is a real Fabric `ModInitializer`. On successful game
initialization it emits the marker
`PACKPORT_1_7_10_INITIALIZED` with the complete tuple. This is enough to
distinguish a successfully loaded mod from a JAR-only compilation result.

Legacy Fabric 1.7.10 does not expose the modern Fabric GameTest framework used
by newer targets. The available smoke path is therefore the ordinary Loom
development launch plus marker inspection in the log.

## Validation commands

Run these commands from this directory:

```sh
./gradlew clean build --no-daemon
./gradlew smokeCheck --no-daemon
./gradlew tasks --all --no-daemon
./gradlew runServer --no-daemon
./gradlew runClient --no-daemon
```

`build` and `smokeCheck` are automated artifact checks: Loom must resolve
Minecraft, mappings, loader, and Legacy Fabric API, and the remapped mod JAR
must contain the real entrypoint and pinned metadata. A launch smoke test is
successful only if the game reaches the title/server-ready state and the log
contains `PACKPORT_1_7_10_INITIALIZED`.

On this workspace (2026-08-24), `clean build` and `smokeCheck` pass. Both Loom
launches load the entrypoint and print the marker. The server then stops because
Loom generated `run/eula.txt` with `eula=false`; this target does not silently
accept the Minecraft EULA. The client remains active after initialization and
was stopped manually, so neither result is claimed as a supported gameplay
launch.

## Environment limitation

Minecraft 1.7.10 is a Java 8-era runtime. The shared development machine has
Java 25 active; it also exposes a Java 8 runtime at
`/Library/Internet Plug-Ins/JavaAppletPlugin.plugin/Contents/Home`, but that
installation has no `javac` and is not a complete JDK. Compilation works
because the target emits Java 8 bytecode, but a real client/server launch must
be repeated with a complete 64-bit JDK 8 and the result must not be called
supported until that launch passes.

This target does not claim that the Packport virtual resource-pack provider or
the native 1.7.10 pack-list hook is implemented. Those APIs are version
specific and remain a separate implementation step after the isolated loader
smoke is green.
