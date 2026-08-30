# `adapter-fabric`

This directory is an isolated Fabric integration prototype. It contains the
runtime orchestration and the explicit boundaries that a versioned Fabric
implementation must provide:

- `FabricResourcePackBridge`: installs and removes the virtual pack from the
  target client's resource-pack provider chain.
- `FabricReloadBridge`: connects the target client's resource reload lifecycle
  to Packport.
- `FabricDiagnosticsBridge`: publishes structured Packport diagnostics through
  the loader's logging/reporting facilities.
- `FabricRuntimeAdapter`: coordinates those boundaries and exposes safe lookup
  helpers to the loader glue.

`FabricResourcePackBridge.install` receives an immutable
`VirtualResourcePackMetadata` snapshot alongside the pack. A version-specific
binding must use that metadata in the native resource-pack integration: show
the optional original/source Minecraft version in the existing pack list and
request suppression of the vanilla incompatible-pack overlay only for
`PACKPORT_ADAPTED` packs. Ordinary packs keep the client's normal
compatibility behavior. This does not introduce a separate Packport GUI or a
content-filter API.

The runtime contract is in-process, while the core exporter provides a small
wire shape for target bridges to consume. An adapted `pack.mcmeta` may contain:

```json
{"packport":{"adapted":true,"source_minecraft_version":"1.8.9","target_minecraft_version":"1.21.4"}}
```

The version-specific bridge translates that provenance into
`VirtualResourcePackMetadata` before calling `install`. For an ordinary pack,
the absence of this metadata must map to
`VirtualResourcePackMetadata.ordinary()`, which leaves the native client's
compatibility evaluation and red marker unchanged.

There are intentionally no `net.fabricmc.*` or `net.minecraft.*` imports here.
Fabric mappings and resource-pack internals vary with the selected Minecraft
release, and the root build is not allowed to select a release as part of this
prototype. The version-specific implementation belongs behind these interfaces
in a future Loom-backed source set or module.

`src/test` contains a framework-free offline test for the orchestration. It is
not a Fabric GameTest and does not launch Minecraft.
