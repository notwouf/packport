# Packport Fabric target: Minecraft 1.14.4

This directory is an isolated Fabric project for Minecraft 1.14.4. Its write
set is deliberately local to this directory: it does not participate in the
root Gradle build and does not modify another target or a shared module.

## Resolved tuple

The coordinates are pinned to the official Fabric 1.14.4 example branch and
checked against Fabric metadata:

| Component | Value |
| --- | --- |
| Minecraft | `1.14.4` |
| Fabric Loader | `0.19.3` |
| Fabric Loom | `1.17-SNAPSHOT` (resolved locally as `1.17.19`) |
| Fabric API | `0.28.5+1.14` |
| Java bytecode target | `8` |
| Gradle distribution | `9.5.1` |

The current host used for validation is macOS arm64 with JDK `25.0.4`. The
mod is compiled with `--release 8`, as required by the historical target
tuple. Fabric metadata reports Java 8 as the minimum for the 1.14.4 loader
entry.

## What this target contains

- a real Fabric `ModInitializer` entrypoint;
- a client entrypoint;
- a Java-8-compatible target-local virtual-pack smoke fixture with:
  - immutable/read-only resource access;
  - source Minecraft version `1.8.9`;
  - adapted-pack overlay suppression policy;
  - a deterministic `packport:runtime/smoke.txt` resource;
- self-verifying client and dedicated-server launch smokes.

The modern Fabric GameTest source set is not used here. Minecraft 1.14.4 and
Fabric API `0.28.5+1.14` predate the modern Fabric GameTest integration, so a
client/server launch smoke is the reliable test available for this target.
Each smoke writes a marker only after the runtime fixture assertions pass.

The target-local fixture is intentional: the current
`adapter-runtime-common` module uses Java 17 APIs and cannot be compiled into
the official Java-8 1.14.4 tuple without changing that tuple or the shared
module. The current shared implementation remains covered by its own root
tests and by the newer isolated targets.

## Commands

Run from this directory, or invoke the wrapper with `-p` from the repository
root:

```sh
./gradlew clean build --no-daemon
./gradlew verifyClientSmoke --no-daemon
./gradlew verifyServerSmoke --no-daemon
```

The convenience task `smoke` depends on both launch smokes, but running the
two verification tasks separately is recommended when debugging because the
client and server launchers should not share a run directory concurrently.

The markers are written to:

```text
build/smoke/client.ok
build/smoke/server.ok
```

Both must contain `status=PASS`. The server smoke prepares `run/eula.txt`
with `eula=true` as part of this local test harness. A normal mod launch never
sets `packport.smoke.autostop` and therefore never terminates the game.

## Validation record

Validated on 2026-08-24:

```text
./gradlew clean build --no-daemon       PASS
  BUILD SUCCESSFUL in 3s
  8 actionable tasks: 8 executed

./gradlew verifyClientSmoke --no-daemon PASS
  Minecraft 1.14.4 loaded with Fabric Loader 0.19.3
  PACKPORT_CLIENT_SMOKE_OK
  build/smoke/client.ok: status=PASS
  BUILD SUCCESSFUL in 7s

./gradlew verifyServerSmoke --no-daemon PASS
  Minecraft 1.14.4 loaded with Fabric Loader 0.19.3
  PACKPORT_SERVER_SMOKE_OK
  build/smoke/server.ok: status=PASS
  BUILD SUCCESSFUL in 7s
```

The resulting remapped artifact is:

```text
build/libs/packport-fabric-1.14.4-0.1.0.jar
```

The client log contains non-fatal host/toolchain warnings from the old game
running on the current arm64/JDK 25 environment (LWJGL JNI and the bundled
x86_64 JNA narrator library). They do not affect the PASS marker or the exit
status of the verified smoke.

### Shutdown issue found and resolved

An earlier server-smoke attempt reached `PACKPORT_SERVER_SMOKE_OK` and wrote a
PASS marker, but Minecraft 1.14.4 left chunk-worker tasks alive after
`MinecraftServer.close()`. Replacing that close with `System.exit(0)` still
left the launcher process delayed. The final target uses
`Runtime.getRuntime().halt(0)` only when `packport.smoke.autostop=true`, after
the marker has been closed. The final `verifyServerSmoke` returned normally,
and a process check showed no remaining `fabric-targets/1.14.4` launcher.

This hard stop is test-harness behavior only; it is not active in a normal
Fabric installation.

