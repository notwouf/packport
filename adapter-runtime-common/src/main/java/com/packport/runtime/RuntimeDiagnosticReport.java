package com.packport.runtime;

import java.util.List;
import java.util.Objects;

/** Immutable snapshot of diagnostics emitted during one runtime operation. */
public final class RuntimeDiagnosticReport {
    private final List<RuntimeDiagnostic> diagnostics;

    public RuntimeDiagnosticReport(List<RuntimeDiagnostic> diagnostics) {
        Objects.requireNonNull(diagnostics, "diagnostics");
        this.diagnostics = List.copyOf(diagnostics);
    }

    public static RuntimeDiagnosticReport empty() {
        return new RuntimeDiagnosticReport(List.of());
    }

    public static RuntimeDiagnosticReport of(RuntimeDiagnostic diagnostic) {
        return new RuntimeDiagnosticReport(List.of(diagnostic));
    }

    public List<RuntimeDiagnostic> diagnostics() {
        return diagnostics;
    }

    public boolean hasErrors() {
        return diagnostics.stream().anyMatch(RuntimeDiagnostic::isError);
    }

    public boolean hasWarnings() {
        return diagnostics.stream().anyMatch(diagnostic -> diagnostic.severity() == RuntimeDiagnosticSeverity.WARNING);
    }

    public RuntimeDiagnosticReport merge(RuntimeDiagnosticReport other) {
        Objects.requireNonNull(other, "other");
        return new RuntimeDiagnosticReport(
                java.util.stream.Stream.concat(diagnostics.stream(), other.diagnostics.stream()).toList()
        );
    }
}
