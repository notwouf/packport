# ADR-0006 — Represent GUIs via Semantic ScreenLayout

- **Status:** Accepted
- **Date:** 2026-08-20

## Context

Replacing background GUI textures (`inventory.png`) is insufficient when modern screens introduce new slots (e.g. Off-hand slot), buttons (e.g. Recipe Book button), or panels (e.g. Smithing Template slots). Rendered graphics, slot hitboxes, tooltips, highlights, and click interactions must remain perfectly synchronized. Crucially, underlying network container slot indexing must remain modern and untouched.

## Decision

Screen layouts are modeled via a `ScreenLayout` IR mapping elements to logical roles (`PLAYER_CRAFTING_INPUT_0`, `OFF_HAND_SLOT`, `RECIPE_BOOK_BUTTON`, etc.). The layout solver preserves historical slot positioning while placing modern controls into free space. Visual rendering, screen coordinates, hitboxes, tooltips, and click handlers move together as a single unit.

Container slot IDs and server-side network container protocols are NEVER reordered.

## Consequences

- Historical GUI reconstruction becomes a first-class, fully functional compatibility feature.
- Requires extracting `ScreenSchema` data and running in-game visual layout tests.
- Aesthetic edge cases may require manual override configurations.
- Modern controls lacking historical visual equivalents are placed according to solver placement rules.

## Alternatives Rejected

- Replacing background texture graphics alone.
- Writing hardcoded `if (packVersion == 1.8)` conditional logic per container screen.
- Reordering network container slot IDs to match historical visual coordinates.

## Re-examination Criteria

If a target container screen or mod loader fails to provide integration points allowing visual controls and interaction hitboxes to move together, the limitation must be explicitly declared for that specific screen and loader combination.
