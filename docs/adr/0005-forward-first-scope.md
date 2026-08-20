# ADR-0005 — Prioritize Legacy Pack → Modern Client Compatibility (Forward Compatibility)

- **Status:** Accepted
- **Date:** 2026-08-20

## Context

Older resource packs target a subset of rendering capabilities that modern Minecraft clients can still represent. In contrast, modern resource packs frequently depend on new model features, item definitions, post-processing shaders, and rendering layers that legacy clients cannot physically render.

Promoting bi-directional conversion parity as an initial goal would dilute MVP development and obscure fundamental limitations of legacy clients.

## Decision

The core compiler engine and priority test fixtures focus on **forward compatibility** (`1.8+ → modern client`). Reverse conversion (`modern pack → legacy client`) remains available for safe operations, but is classified as best-effort and does not carry an equivalence guarantee.

## Consequences

- The MVP achieves practical utility quickly with a focused historical pack test corpus.
- Compiler primitives explicitly declare their reversibility status.
- Canonical IR design remains bi-directional wherever doing so does not add disproportionate complexity.
- Feature and capability limits are cleanly logged in conversion reports.

## Alternatives Rejected

- Demanding equal feature parity for both conversion directions in Milestone 1.
- Restricting scope to a single fixed pair of Minecraft releases.
- Rejecting reverse conversion entirely, even for safe deterministic transformations.

## Re-examination Criteria

Re-evaluate after stabilizing the forward conversion pipeline and measuring actual community demand for playing modern packs on legacy Minecraft clients.
