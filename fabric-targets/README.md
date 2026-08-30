# Versioned Fabric target projects

Each directory is an independent Gradle project and produces one mod JAR for
one exact Minecraft/Fabric/Loom tuple. The root Gradle build intentionally does
not try to resolve these Minecraft dependencies.

| Minecraft | Project | Build/test command | Current evidence |
| --- | --- | --- | --- |
| `1.7.10` | `1.7.10/` | `cd 1.7.10 && ./gradlew clean build --no-daemon` | Remapped mod and `smokeCheck` pass; full supported launch needs a complete JDK 8 and explicit EULA acceptance. |
| `1.8.9` | `1.8.9/` | `cd 1.8.9 && ./gradlew clean build --no-daemon` | Remapped mod and real client smoke pass with `-PpackportSmoke=true`. |
| `1.12.2` | `1.12.2/` | `cd 1.12.2 && ./gradlew clean build --no-daemon` | Remapped mod passes and entrypoint is reached; local client smoke is blocked by old JNA/NarratorOSX on macOS ARM/Java 25. |
| `1.14.4` | `1.14.4/` | `cd 1.14.4 && ./gradlew clean build --no-daemon` | Build plus `verifyClientSmoke` and `verifyServerSmoke` pass. |
| `1.21.4` | `1.21.4/` | `cd 1.21.4 && ./gradlew clean build --no-daemon` | Server GameTest and native client GameTest pass, including pack-list metadata, compatibility, reload, and lookup. |
| `26.2` | `26.2/` | `cd 26.2 && ./gradlew clean build --no-daemon` | Server GameTest and native client GameTest pass, including pack-list metadata, compatibility, reload, and lookup. |

The native pack-list/provider bridge is currently implemented only in the
1.21.4 and 26.2 targets. The historical targets intentionally stop at their
documented smoke boundary until their older mapping-specific resource-pack
APIs are implemented and tested. No target introduces a separate Packport
configuration GUI; the native Minecraft pack list is the intended surface.
