# ADR-0008 — Infer Source Pack Version via Multi-Signal Evidence and Allow Manual Override

- **Status:** Accepted
- **Date:** 2026-08-20

## Context

`pack_format` alone is insufficient to accurately identify a source resource pack's native Minecraft version: multiple releases often share the same `pack_format` integer while introducing major changes to block models, entity textures, or screen layouts (e.g. Minecraft 1.12 changed bed rendering while `pack_format` remained 3). Conversely, packs may contain partial files or third-party extensions.

## Decision

Source version detection combines multiple weighted evidence signals:

- `pack_format` integer metadata.
- File paths and known file names.
- JSON structure schemas.
- Resource presence/absence patterns.
- Image dimensions and visual signatures.
- Vanilla resource fingerprinting.
- MCPatcher / OptiFine extension syntax.

The detector outputs a candidate version, confidence score, evidence log, and alternative candidates. An explicit manual user version override always takes precedence over auto-detection and is recorded in the migration report.

## Consequences

- Version detection results are fully transparent, inspectable, and overrideable.
- Both CLI tools and runtime interfaces must expose manual version selection options.
- Fingerprint databases must be versioned and maintained alongside ingestion data.
- Detection algorithms must never hide underlying version ambiguity.

## Alternatives Rejected

- Relying exclusively on `pack_format`.
- Silently selecting the closest version without surfacing evidence.
- Rejecting any resource pack that lacks explicit version metadata.

## Re-examination Criteria

If a standardized, unambiguous version metadata format is widely adopted by the Minecraft resource pack community in the future, it can serve as a primary signal without removing multi-signal evidence verification or manual user override capabilities.
