# Documentation

This documentation describes the product, architecture, and technical implementation plan for the Universal Minecraft Resource Pack Adapter.

## Recommended Reading Order

1. [Scope and Requirements](requirements.md) — What the project guarantees and what it explicitly cannot promise.
2. [Target Architecture](architecture.md) — Conversion pipeline flow, module boundaries, and runtime responsibilities.
3. [Domain Model & IR](domain-model.md) — Schemas, canonical intermediate representations (IRs), and migration primitives.
4. [Compatibility Policy](compatibility-policy.md) — Distinction between automatic conversion, semantic rules, best-effort fallbacks, and non-generic limitations.
5. [Technical Compatibility Matrix](compatibility-matrix.md) — Framing registry of historical Minecraft breaking technical changes.
6. [Implementation Plan](implementation.md) — Initial vertical slice and technical backlog.
7. [Roadmap](roadmap.md) — Milestones, exit criteria, and risk mitigation strategies.
8. [Testing Strategy](testing.md) — Unit tests, fixtures, visual regression tests, and CI quality gates.
9. [Contributing](../CONTRIBUTING.md) — Guidelines for generated data, manual rules, and test fixtures.

## Architecture Decision Records (ADRs)

Key architectural choices are documented in [`docs/adr/`](adr/README.md). An ADR explains the context, rationale, and consequences of a design decision; it complements technical usage documentation.

## Status

Documents marked as "Accepted" reflect the core design direction derived from the initial project brief. Points explicitly identified as open questions must be resolved prior to stabilizing the build setup, supported version matrix, or implementation dependencies.
