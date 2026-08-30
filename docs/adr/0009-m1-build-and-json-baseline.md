# ADR-0009 — M1 build and JSON baseline

- **Status:** Accepted for M1
- **Date:** 2026-08-20

## Context

The repository had documentation but no executable build. M1 requires a reproducible multi-module build, serializable migration plans, and a small offline fixture before the ingestion and runtime decisions are complete.

The environment used for the bootstrap provides JDK 25. The core must still remain usable by the Java/loader matrix selected later, so the implementation should target Java 21 bytecode rather than expose Java 25 APIs.

## Decision

For the M1 bootstrap:

- use a multi-project Gradle build with a checked-in Gradle 9.1.0 wrapper;
- compile production and test code with `--release 21`, allowing a newer local JDK to run the build;
- use Jackson 2.18.3 for JSON parsing and deterministic serialization;
- keep the CLI argument parser dependency-free;
- use Minecraft 1.8.9 as the source fixture and Minecraft 1.21.4 as the temporary target schema;
- keep only `adapter-core` and `adapter-cli` in the first build, deferring ingestion and loader modules until their contracts are exercised.

The target version and dependency versions are bootstrap choices, not a promise that the final support matrix will be limited to them.

## Consequences

- the project can be built and tested offline after Gradle dependencies are cached;
- migration plans and reports have a stable JSON representation;
- no Minecraft or loader class is needed to test the first conversion flow;
- the M1 schema data is intentionally small and must be replaced/extended by generated ingestion artifacts in M2;
- changing the JSON codec later is possible behind `JsonCodec` and the serialized plan contract.

## Alternatives considered

- hand-written JSON parsing and serialization, rejected for the first slice because malformed/nested resource JSON would make the bootstrap less trustworthy;
- Java 25 bytecode, rejected because it would narrow the future loader/runtime matrix unnecessarily;
- committing to a full loader matrix before validating the core contracts, deferred to M4.

## Revisit triggers

Revisit this ADR before M2 if the selected Minecraft/loader matrix requires a Java baseline below 21, if schema artifacts need a binary format, or if the final licensing/provenance strategy disallows the chosen dependency/data packaging approach.
