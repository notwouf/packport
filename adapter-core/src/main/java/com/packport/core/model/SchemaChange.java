package com.packport.core.model;

import java.util.List;

public record SchemaChange(
        SchemaChangeType type,
        String sourcePath,
        String targetPath,
        String semanticId,
        MigrationClassification classification,
        double confidence,
        List<String> evidence,
        String message
) {
    public SchemaChange {
        sourcePath = sourcePath == null ? "" : sourcePath;
        targetPath = targetPath == null ? "" : targetPath;
        semanticId = semanticId == null ? "" : semanticId;
        evidence = evidence == null ? List.of() : List.copyOf(evidence);
        message = message == null ? "" : message;
        if (confidence < 0.0 || confidence > 1.0) {
            throw new IllegalArgumentException("Change confidence must be between 0 and 1");
        }
    }

    public boolean classified() {
        return classification != null;
    }
}
