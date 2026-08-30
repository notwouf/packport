package com.packport.runtime;

import java.util.Map;
import java.util.Objects;

/** Immutable, loader-neutral runtime diagnostic. */
public record RuntimeDiagnostic(
        RuntimeDiagnosticSeverity severity,
        String code,
        String message,
        String resourcePath,
        Map<String, String> context
) {
    public RuntimeDiagnostic {
        severity = Objects.requireNonNull(severity, "severity");
        code = requireNonBlank(code, "code");
        message = Objects.requireNonNull(message, "message");
        resourcePath = resourcePath == null ? "" : resourcePath;
        context = context == null ? Map.of() : Map.copyOf(context);
    }

    public static RuntimeDiagnostic info(String code, String message) {
        return new RuntimeDiagnostic(RuntimeDiagnosticSeverity.INFO, code, message, "", Map.of());
    }

    public static RuntimeDiagnostic warning(String code, String message, String resourcePath) {
        return new RuntimeDiagnostic(RuntimeDiagnosticSeverity.WARNING, code, message, resourcePath, Map.of());
    }

    public static RuntimeDiagnostic error(String code, String message, String resourcePath, Map<String, String> context) {
        return new RuntimeDiagnostic(RuntimeDiagnosticSeverity.ERROR, code, message, resourcePath, context);
    }

    public boolean isError() {
        return severity == RuntimeDiagnosticSeverity.ERROR;
    }

    private static String requireNonBlank(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
