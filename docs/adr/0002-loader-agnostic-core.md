# ADR-0002 — Keep Core Compiler Engine Independent of Mod Loaders

- **Status:** Accepted
- **Date:** 2026-08-20

## Context

Fabric, Forge, and NeoForge expose different modding APIs, event systems, and resource loading hooks. Legacy Minecraft releases also differ drastically in Java target runtime versions, mapping standards, and resource reload lifecycles.

The core conversion engine—schemas, intermediate representations (IRs), diff engine, and asset transformations—does not require knowledge of any mod loader in order to be tested offline or executed via command-line interface (CLI).

## Decision

The project architecture separates concerns into a pure Java `adapter-core` module, ingestion/CLI tooling, a common runtime layer, and thin integration modules (`adapter-fabric`, `adapter-forge`, `adapter-neoforge`).

The project does not attempt to ship one monolithic "universal JAR" for every Minecraft release and mod loader combination. Shared compatibility databases and core contracts are reused, while runtime integrations are packaged specifically per supported version matrix.

## Consequences

- The vast majority of unit, contract, and fixture tests run offline without launching Minecraft.
- Loader-specific API calls are strictly encapsulated within thin adapter modules.
- Multiple distribution artifacts are published for supported mod loaders.
- Individual loader adapters can target different Java bytecode targets and source sets as required.

## Alternatives Rejected

- A monolithic mod compiled against a single mod loader API.
- Maintaining separate core codebase branches per mod loader.
- Directly coupling core compiler logic to obfuscated Minecraft runtime classes.

## Re-examination Criteria

If a desired feature cannot be expressed through the common runtime contract, it must first be isolated as a loader-specific extension wrapper before considering any modification to `adapter-core`.
