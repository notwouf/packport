package com.packport.core.model;

import java.util.List;

public record MigrationPlan(
        VersionId sourceVersion,
        VersionId targetVersion,
        DetectionResult detection,
        List<MigrationOperation> operations,
        List<String> generatedResources,
        List<String> runtimeHooks,
        List<MigrationDiagnostic> diagnostics,
        MigrationSummary summary
) {
    public MigrationPlan {
        operations = operations == null ? List.of() : List.copyOf(operations);
        generatedResources = generatedResources == null ? List.of() : List.copyOf(generatedResources);
        runtimeHooks = runtimeHooks == null ? List.of() : List.copyOf(runtimeHooks);
        diagnostics = diagnostics == null ? List.of() : List.copyOf(diagnostics);
        if (summary == null) {
            summary = MigrationSummary.from(operations, diagnostics);
        }
    }

    public boolean hasErrors() {
        return summary.errorCount() > 0;
    }
}
