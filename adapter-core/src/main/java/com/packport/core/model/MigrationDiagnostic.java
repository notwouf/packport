package com.packport.core.model;

import java.util.Objects;

public record MigrationDiagnostic(
        DiagnosticSeverity severity,
        String code,
        String path,
        String message
) {
    public MigrationDiagnostic {
        Objects.requireNonNull(severity, "severity");
        Objects.requireNonNull(code, "code");
        path = path == null ? "" : path;
        Objects.requireNonNull(message, "message");
    }

    public static MigrationDiagnostic info(String code, String path, String message) {
        return new MigrationDiagnostic(DiagnosticSeverity.INFO, code, path, message);
    }

    public static MigrationDiagnostic warning(String code, String path, String message) {
        return new MigrationDiagnostic(DiagnosticSeverity.WARNING, code, path, message);
    }

    public static MigrationDiagnostic error(String code, String path, String message) {
        return new MigrationDiagnostic(DiagnosticSeverity.ERROR, code, path, message);
    }
}
