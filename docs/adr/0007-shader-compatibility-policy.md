# ADR-0007 — Explicitly Limit Compatibility Promises for Custom Core Shaders

- **Status:** Accepted
- **Date:** 2026-08-20

## Context

A GLSL custom shader is an executable graphics program whose compatibility depends on uniforms, uniform blocks, framebuffers, render passes, vertex attributes, and transparency blending algorithms. When Minecraft reorganizes its internal rendering pipeline, no universal automated translator can guarantee preserving the artistic intent of arbitrary custom GLSL code.

Promising universal shader conversion would be misleading and risks breaking overall game rendering.

## Decision

The project explicitly restricts shader support to:

- Shaders derived from vanilla Minecraft GLSL where a conversion rule is known.
- Documented shader patterns and community dialects.
- Runtime emulation when historical rendering behavior can be reproduced outside the GLSL file.

Arbitrary custom core shaders are categorized as `NON_GENERIC`. They are flagged in migration reports, isolated, and optionally disabled or passed through based on user configuration policies.

## Consequences

- Shader compatibility is treated as a gradual capability rather than an absolute guarantee.
- Conversion diagnostic reports provide honest feedback to users.
- Specific Minecraft releases introducing shader pipeline overhauls will require authored manual rules for vanilla-equivalent shaders.
- The compiler core will NOT attempt to include a general-purpose GLSL decompiler/rewriter claimed to be universal.

## Alternatives Rejected

- Promising universal translation of all arbitrary GLSL custom shaders.
- Stripping or deleting all custom shaders automatically without diagnostic feedback.
- Relying on pure syntax parsing to translate complex GLSL programs.

## Re-examination Criteria

When a specific subset or dialect of custom shaders establishes a stable community contract and sufficient test suite, it can receive an authored `RULE` without altering the general non-generic policy.
