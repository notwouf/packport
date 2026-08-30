package com.packport.runtime;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

/** Thread-safe sink useful for runtime adapters and offline contract tests. */
public final class CollectingRuntimeDiagnosticSink implements RuntimeDiagnosticSink {
    private final CopyOnWriteArrayList<RuntimeDiagnostic> diagnostics = new CopyOnWriteArrayList<>();

    @Override
    public void report(RuntimeDiagnostic diagnostic) {
        diagnostics.add(Objects.requireNonNull(diagnostic, "diagnostic"));
    }

    public RuntimeDiagnosticReport snapshot() {
        return new RuntimeDiagnosticReport(List.copyOf(diagnostics));
    }

    public void clear() {
        diagnostics.clear();
    }
}
