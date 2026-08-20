# Compatibility Database

The compatibility database is strictly partitioned into generated version data and manual project rules:

```text
compat-db/generated/
  versions/
  diffs/
  meshes/
  screens/
  mappings/

compat-db/manual/
  semantic-migrations/
  renderer-emulations/
  ambiguity-policies/
```

Generated artifacts are automatically produced by the Minecraft version ingestion pipeline and include complete provenance metadata. They must never be edited manually. Manual semantic rules must adhere to [ADR-0004](../docs/adr/0004-generated-and-manual-compatibility-data.md) and be accompanied by automated tests.
