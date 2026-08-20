# Domain Model and Intermediate Representations (IR)

## Purpose

Versioned schemas describe what Minecraft can load and render for a given release. Intermediate Representations (IRs) model those elements without depending on raw JSON file syntax or obfuscated Java class names.

## `VersionSchema`

A `VersionSchema` is an immutable, versioned data artifact produced by the ingestion pipeline.

```yaml
schemaVersion: 1
minecraftVersion: 1.8.9
kind: release
packFormat: 1
provenance:
  manifest: <source and hash>
  clientJar: <hash>
  assetIndex: <hash>
resources: ...
registries: ...
models: ...
atlases: ...
fonts: ...
screens: ...
renderContracts: ...
```

The underlying serialization format (JSON/CBOR) is configurable. The strict requirement is including schema version, Minecraft release ID, provenance metadata, and checksums for exact reproducibility.

## `LogicalResource`

```text
LogicalResource {
    namespace
    semanticId
    category
    physicalPath
    sourceKind
    dependencies[]
    contentHash
}
```

Example showing the same logical asset across two eras:

```text
type: ITEM_TEXTURE
id: minecraft:golden_apple

Minecraft 1.8:
  textures/items/apple_golden.png

Modern Minecraft:
  textures/item/golden_apple.png
```

`category` is semantic (`ITEMS`, `GUI`, `ENTITIES`, etc.), never just a mirror of the top-level directory. Category filtering resolves all required dependencies for a chosen logical asset.

## `CanonicalModel`

Model processing resolves inheritance in the following sequence:

```text
JSON Input
  → Parent Resolution
  → Texture Variable Resolution
  → Element Extraction
  → Rotation Application
  → UV Mapping
  → CanonicalModel
```

A canonical model includes:

- Logical identity and render context (`BLOCK`, `ITEM`, equipment, etc.).
- Fully resolved faces and assigned texture variables.
- Display transformation matrices.
- Shading, ambient occlusion, and culling properties.
- Item override predicates and selector conditions with preserved semantics.
- Diagnostics for unsupported model features.

Model comparisons take place on this fully resolved structure rather than raw JSON key order.

## `CanonicalMesh`

```text
CanonicalMesh {
    textureWidth
    textureHeight
    parts[] {
        structuralIdentity
        parent
        transform
        cubes[] {
            dimensions
            position
            pivot
            faces[] {
                surfaceIdentity
                vertices
                uv
                rotation
                mirror
            }
        }
    }
}
```

`structuralIdentity` combines part name, hierarchy, relative position, dimensions, pivot, and orientation. Part matching relies on structural equivalence rather than strict string names (e.g. matching `leg1` with `right_hind_leg`).

Supported input sources include vanilla block models, Java entity model code, OptiFine CEM, and GeckoLib `.geo.json` when supported.

## `ScreenLayout`

```text
ScreenLayout {
    screenType
    width
    height
    backgrounds[]
    slots[]
    widgets[]
    labels[]
    sprites[]
    dynamicRegions[]
}
```

Container slots and UI widgets carry persistent logical roles:

```text
Slot {
    role: PLAYER_CRAFTING_INPUT_0
    x, y, width, height
    containerSlotId
}

Widget {
    role: RECIPE_BOOK_BUTTON
    x, y, width, height
    hitbox
}
```

The `containerSlotId` is a network protocol index and MUST NEVER be recalculated or reordered to match visual screen coordinates. The layout solver relocates visual coordinates, hitboxes, tooltips, and highlights together.

## Resource Graph

The primary dependency graphs are:

```text
BLOCK
  → BLOCKSTATE
  → MODEL
  → TEXTURE / ATLAS

ITEM
  → ITEM_DEFINITION
  → MODEL
  → TEXTURE / ATLAS

SCREEN
  → BACKGROUND / SPRITES / SLOT_ROLES / WIDGET_ROLES
```

The diff engine evaluates exact content hashes, graph positions, resolved IRs, image dimensions, and transform signatures. Consequently, a missing or added file is not automatically flagged as an irreconcilable breaking change.

## Migration Primitives

Primitives are version-agnostic operations carrying evidence metadata:

```yaml
operation: SplitSpriteSheet
source: textures/gui/map_icons.png
targets:
  - textures/map/map_player.png
confidence: 1.0
classification: AUTO
evidence:
  - sourceRegionHash
  - targetRegionHash
reversible: true
```

Planned primitive categories:

- **Path & Resource:** `RenameResource`, `MoveResource`.
- **Image:** Crop, split/merge sprite sheet, rotate region, mirror region, scale region, layer composition, channel extraction.
- **Model:** JSON compilation, AST rewrite, UV remapping, mesh remapping.
- **Atlas & Font:** Atlas generation, animation `.mcmeta` creation, font provider rewrites.
- **GUI:** Sprite extraction, background composition, slot/widget relocation.
- **Dialects:** CIT compilation, CTM compilation, Custom Sky, Random Entity, CEM compilation.
- **Runtime:** Invoking known renderer emulations.

Every primitive must be:

1. Fully deterministic.
2. Legible in the migration report.
3. Testable offline without launching Minecraft whenever possible.
4. Explicit about potential information loss and reversibility.

## Migration Plan

```text
MigrationPlan {
    sourceVersion
    targetVersion
    detectorResult
    operations[]
    generatedResources[]
    runtimeHooks[]
    diagnostics[]
    summary
}
```

A migration plan does not alter the source ZIP. It describes the planned resolutions, generated assets, and runtime hooks; the runtime engine or CLI exporter then serves these assets via a virtual resource pack or directory export.

## Source Version Detection

Detection produces:

```text
DetectionResult {
    candidateVersion
    confidence
    evidence[]
    alternatives[]
    overridden
}
```

Evidence signals are weighted and inspectable. High confidence does not prevent manual user overrides, as `pack_format` can remain identical across releases despite underlying rendering changes.

## Ambiguity Policies

When a target surface lacks a clear one-to-one source mapping, the migration planner applies an explicit ambiguity policy:

```text
VANILLA_FALLBACK
TRANSPARENT
COPY_NEAREST
MIRROR_NEAREST
GENERATED_APPROXIMATION
FAIL
```

Default ambiguity policies are configurable per category and logged in both the migration report and asset cache metadata. Generated approximations are never mischaracterized as exact conversions.
