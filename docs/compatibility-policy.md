# Compatibility Policy

## Rupture Classifications

Every detected asset change, and every primitive applied during pack conversion, receives a strict classification status.

### `AUTO`

The transformation is generically derivable from version schemas, canonical IRs, and resource pack content without per-pack human intervention.

Examples:

- Path renames and semantic directory relocations.
- Sprite sheet splitting and merging.
- Texture atlas generation.
- UV remapping when topological surfaces correspond.
- GUI sprite extraction using known vanilla slice patterns.

### `RULE`

The breaking change is automatically detected, but a manual semantic rule must be written once for that Minecraft release boundary to describe the new rendering concept. Once authored, all compatible resource packs convert automatically.

Examples:

- Legacy special renderer migrated to a data-driven representation.
- Structural glint rendering changes.
- Equipment layer and armor model system reorganizations.
- Shader interface adaptations for known vanilla-derived GLSL programs.

### `BEST_EFFORT`

A reasonable automated conversion is performed, but original information is missing or multiple interpretations are plausible. The migration report explicitly logs the applied fallback policy.

Example: The modern target model introduces a visual surface that had zero pixel counterpart in the legacy source artwork.

### `NON_GENERIC`

No universal exact automated converter can theoretically exist. The engine logs diagnostics and applies a user-configurable fallback, but does not claim exact equivalence.

Primary Example: Arbitrary custom GLSL core shaders whose uniform inputs, render passes, framebuffers, and output semantics change alongside internal pipeline rewrites.

## Migration Report Contract

Every conversion generates a comprehensive report:

```text
CompatibilityReport {
    sourceDetection
    targetVersion
    countsByClassification
    resources[] {
        logicalId
        sourcePath
        targetPath
        status
        operations[]
        evidence[]
        warnings[]
    }
    runtimeHooks[]
    unresolved[]
}
```

Recommended user-facing status indicators:

- **Automatically Converted** (`AUTO`).
- **Converted via Rule** (`RULE`).
- **Converted with Approximation** (`BEST_EFFORT`).
- **Unsupported / Non-Generic** (`NON_GENERIC`).
- **Blocking Failure** when no safe policy can be applied.

## Conversion Direction

The compatibility policy distinguishes conversion directions:

```text
Legacy → Modern   Primary Target (Forward Compatibility)
Modern → Legacy   Best-Effort / Diagnostics Only
```

The engine must never assume an operation is reversible simply because its syntax can be inverted. Potential loss of model predicates, render layers, or feature capabilities must be tracked per primitive.

## Quality Rules

1. Every transformation must supply evidence metadata or justify its inclusion as a manual rule.
2. Target assets must never be manufactured silently from non-corresponding source images.
3. Information loss must be explicitly surfaced in the migration report and covered by test fixtures.
4. An unclassified semantic change in vanilla data triggers a blocking build failure in CI.
5. Unsupported extensions (unrecognized dialects, custom GLSL shaders, complex model syntax) must be isolated so they do not break other pack categories.

## Semantic Resource Categories

The following semantic categories are supported for pack filtering:

```text
BLOCKS
ITEMS
GUI
HUD
FONTS
ENTITIES
ARMOR_AND_EQUIPMENT
PARTICLES
PAINTINGS
ENVIRONMENT
SUN_AND_MOON
COLORMAPS
SOUNDS
MODELS
SHADERS
OPTIFINE_CIT
OPTIFINE_CTM
OPTIFINE_SKY
CUSTOM
```

The intended policy is to operate on logical dependency graphs, not raw file
globs. The current bootstrap planner already keeps basic item/block models and
their mapped resources together; complete transitive closure across definitions,
`.mcmeta` files, and atlas entries remains an explicit M3 integration task.
