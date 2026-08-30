package com.packport.fabric;

import com.packport.runtime.RuntimeDiagnostic;

/** Version-specific boundary for logging or surfacing runtime diagnostics. */
@FunctionalInterface
public interface FabricDiagnosticsBridge {
    void publish(RuntimeDiagnostic diagnostic);
}
