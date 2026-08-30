package com.packport.core.model;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public record MigrationSummary(
        int totalOperations,
        Map<MigrationClassification, Integer> byClassification,
        int warningCount,
        int errorCount
) {
    public MigrationSummary {
        byClassification = byClassification == null ? Map.of() : Map.copyOf(byClassification);
    }

    public static MigrationSummary from(
            List<MigrationOperation> operations,
            List<MigrationDiagnostic> diagnostics
    ) {
        EnumMap<MigrationClassification, Integer> counts = new EnumMap<>(MigrationClassification.class);
        for (MigrationOperation operation : operations) {
            counts.merge(operation.classification(), 1, Integer::sum);
        }
        int warnings = (int) diagnostics.stream()
                .filter(diagnostic -> diagnostic.severity() == DiagnosticSeverity.WARNING)
                .count();
        int errors = (int) diagnostics.stream()
                .filter(diagnostic -> diagnostic.severity() == DiagnosticSeverity.ERROR)
                .count();
        return new MigrationSummary(operations.size(), counts, warnings, errors);
    }
}
