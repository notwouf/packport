package com.packport.runtime;

@FunctionalInterface
public interface RuntimeDiagnosticSink {
    void report(RuntimeDiagnostic diagnostic);
}
