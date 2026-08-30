# ADR-0014: Use the native pack list for adapted-pack presentation

## Status

Accepted for the runtime MVP.

## Context

The mod does not need a separate Packport configuration screen. Players already
select resource packs through Minecraft’s native pack list. A Packport-adapted
pack must therefore carry enough immutable metadata for the target binding to
do two things in that existing surface:

1. show the original/source Minecraft version;
2. avoid showing the vanilla red incompatible-pack marker when the pack is
   compatible because Packport adapts it for the running target.

An ordinary pack must retain the client’s normal compatibility evaluation. A
missing or malformed Packport marker must never grant compatibility silently.

## Decision

The loader-neutral runtime exposes `VirtualResourcePackMetadata` with an
explicit `ResourcePackOrigin`, an optional validated source version, and a
derived `suppressVanillaIncompatibilityOverlay()` policy. The target-specific
Fabric binding owns the mappings-specific integration with the native pack
list/profile classes; the common module does not model screens or widgets.

CLI-exported adapted packs carry an optional top-level `packport` object in
`pack.mcmeta`:

```json
{
  "packport": {
    "adapted": true,
    "source_minecraft_version": "1.8.9",
    "target_minecraft_version": "1.21.4"
  }
}
```

The source version is optional because detection can be inconclusive. The
native list must display an explicit unknown state in that case. The target
binding converts valid serialized metadata to the runtime contract and maps
all absent/invalid metadata to ordinary-pack behavior.

Content-category filters are not part of this contract and remain deferred.

## Consequences

- The existing Minecraft pack list remains the only required user-facing
  configuration surface.
- The red overlay policy is explicit and testable for adapted and ordinary
  packs independently.
- The source version travels with an exported pack without modifying the
  original source archive.
- Each Minecraft target still needs a separate provider/list integration;
  this metadata contract does not make Minecraft internals version-neutral.

**Implementation update (2026-08-24):** the 1.21.4 and 26.2 targets now
implement that provider/list boundary for an immutable one-resource fixture.
Their client GameTests verify native availability, `COMPATIBLE` state, source
version description, selection, reload, and `ResourceManager` lookup. The
historical targets now have real versioned mod artifacts and target-local
launch/artefact smokes, but their mapping-specific native pack-list/provider
hooks and full converted-pack composition are still outside this verified
slice.

## Rejected alternatives

- **A standalone Packport GUI:** adds a second configuration surface for
  information the native pack list already presents.
- **Treat every pack as compatible:** would hide real incompatibilities and
  break the client’s safety signal for ordinary packs.
- **Overwrite only the human description:** loses machine-readable provenance
  and makes target bindings depend on localization/formatting text.

## Re-examination criteria

Revisit this decision if Minecraft or Fabric supplies a stable public resource
pack presentation/provider API that can consume the same metadata directly, or
if the supported runtime needs user controls that cannot be represented by the
native pack list.
