package com.packport.core.model;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public record SchemaDiffReport(
        VersionId sourceVersion,
        VersionId targetVersion,
        List<SchemaChange> changes,
        Map<SchemaChangeType, Integer> counts,
        boolean hasUnclassifiedChanges
) {
    public SchemaDiffReport {
        changes = changes == null ? List.of() : List.copyOf(changes);
        counts = counts == null ? Map.of() : Map.copyOf(counts);
    }

    public static SchemaDiffReport of(VersionId sourceVersion, VersionId targetVersion, List<SchemaChange> changes) {
        EnumMap<SchemaChangeType, Integer> counts = new EnumMap<>(SchemaChangeType.class);
        for (SchemaChange change : changes) {
            counts.merge(change.type(), 1, Integer::sum);
        }
        boolean unclassified = changes.stream().anyMatch(change -> !change.classified());
        return new SchemaDiffReport(sourceVersion, targetVersion, changes, counts, unclassified);
    }
}
