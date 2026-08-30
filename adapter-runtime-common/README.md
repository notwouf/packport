# `adapter-runtime-common`

This module contains the loader-neutral runtime contract for Packport's M4
prototype. It deliberately has no Minecraft, Fabric, Loom, or `adapter-core`
dependency.

The contract is intentionally small:

- `ResourceId` validates a namespace/path pair before it reaches a loader API.
- `VirtualResource` exposes immutable bytes through fresh read streams and
  defensive copies.
- `VirtualResourcePack` is a read-only namespace/lookup/listing surface with
  immutable `VirtualResourcePackMetadata`.
- `MinecraftVersion` validates source-version labels, while
  `ResourcePackOrigin` makes the compatibility policy explicit: ordinary
  packs retain vanilla behavior and Packport-adapted packs may suppress the
  vanilla incompatible-pack overlay. A source version is optional when it is
  unknown.
- `RuntimeDiagnostic`, `RuntimeDiagnosticReport`, and diagnostic sinks make
  runtime failures observable without coupling the common layer to a logger.

The metadata is consumed by the native loader's existing pack-list and
resource-pack integration. It is not a Packport GUI API, and content filters
are intentionally outside this contract.

## Serialization boundary

`adapter-runtime-common` intentionally does not parse `pack.mcmeta`. The core
converter writes an optional top-level `packport` object when it exports an
adapted pack:

```json
{
  "packport": {
    "adapted": true,
    "source_minecraft_version": "1.8.9",
    "target_minecraft_version": "1.21.4"
  }
}
```

The version-specific bridge reads that small wire contract and constructs
`VirtualResourcePackMetadata` before calling the Java boundary. Missing
`packport`, `adapted: false`, or malformed metadata must map to
`VirtualResourcePackMetadata.ordinary()`; they must never suppress the native
compatibility marker. A missing source version is valid for an adapted pack,
but the pack list then has to show an explicit “source version unknown” state
rather than inventing one.

For exported ZIPs, the core also appends a localized-neutral `Packport source:
<version>` text component to `pack.description`. This makes the source version
visible in vanilla’s existing pack list even before a target-specific binding
adds richer presentation metadata; the structured `packport` object remains
the authoritative machine-readable value.

The binding boundary is stable at the Java level:

```text
FabricResourcePackBridge.install(virtualPack, virtualPackMetadata)
```

The default behavior is also stable and explicit. If a pack supplies no
Packport metadata, `VirtualResourcePack.metadata()` returns
`VirtualResourcePackMetadata.ordinary()`: its origin is `ORDINARY`, its source
Minecraft version is absent, and `suppressVanillaIncompatibilityOverlay()` is
false. The native client therefore keeps its normal compatibility evaluation
and red incompatible-pack marker. Only metadata explicitly created as
`PACKPORT_ADAPTED` requests suppression; its source version remains optional
until the future core bridge can provide a validated `MinecraftVersion`.

The sources and offline self-tests are included in the root Gradle build as
plain Java/JUnit contract tests. This is deliberate: the root build must not
acquire a loader or Minecraft version before the supported runtime matrix is
selected. See
[`docs/fabric-runtime.md`](../docs/fabric-runtime.md) for the isolated compile
commands and the future Fabric wiring sequence.
