# Packport Fabric target: Minecraft 1.21.4

This directory is an intentionally isolated, version-pinned Fabric target. It
does not change the root plain-Java build. It is a real Minecraft target for
the shared Packport runtime contract, including the native client
resource-pack provider/list and reload path for the smoke fixture.

The target contains:

- a real Fabric `ModInitializer` entrypoint;
- a separate Fabric API GameTest source set;
- a server GameTest that checks the main entrypoint and the shared Packport
  virtual-resource-pack contract inside Minecraft;
- a client GameTest that checks the adapted-pack metadata policy and captures a
  runtime screenshot;
- explicit Minecraft, Loader, Fabric API, Loom, and Java versions in
  `gradle.properties`.

The target reuses the source files from `adapter-runtime-common` directly so
the target exercises the current contract without requiring publication of an
intermediate Maven artifact. This is a build-isolation choice, not the
long-term distribution mechanism. The target-specific `PackResources` and
client pack-source mixin make the smoke pack visible in Minecraft's normal
pack list, mark it compatible, and expose the source version in the pack
description. The remaining production work is composing this provider from a
converted user pack rather than the in-memory fixture.

## Commands

From the repository root:

```sh
./fabric-targets/1.21.4/gradlew -p fabric-targets/1.21.4 clean build --no-daemon
```

The `build` task compiles the target and runs the server GameTest configured by
Fabric API. To inspect the generated run tasks:

```sh
./fabric-targets/1.21.4/gradlew -p fabric-targets/1.21.4 tasks --all --no-daemon
```

To execute the client GameTest and create the screenshot fixture:

```sh
./fabric-targets/1.21.4/gradlew -p fabric-targets/1.21.4 runClientGameTest --no-daemon
```

The verified screenshot is written below
`build/run/clientGameTest/screenshots/`. Server GameTests run as part of
`build`; the client task requires a graphical Minecraft runtime. The client
test also selects the smoke pack, reloads it, and reads its resource through
Minecraft's `ResourceManager`.

The target requires a JDK capable of compiling Java 21 and network access to
the Fabric and Mojang artifact repositories. A dependency-resolution failure
must be treated as an environment or upstream metadata blocker; it must not be
reported as a passing GameTest.
