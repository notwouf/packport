package com.packport.core.model;

import java.util.List;
import java.util.Map;
import java.util.Objects;

public record MigrationOperation(
        String type,
        String sourcePath,
        String targetPath,
        MigrationClassification classification,
        double confidence,
        List<String> evidence,
        Map<String, String> parameters,
        boolean reversible
) {
    public MigrationOperation {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(sourcePath, "sourcePath");
        Objects.requireNonNull(targetPath, "targetPath");
        Objects.requireNonNull(classification, "classification");
        if (confidence < 0.0 || confidence > 1.0) {
            throw new IllegalArgumentException("Operation confidence must be between 0 and 1");
        }
        evidence = evidence == null ? List.of() : List.copyOf(evidence);
        parameters = parameters == null ? Map.of() : Map.copyOf(parameters);
    }
}
