package com.packport.core.assets;

import com.packport.core.model.DiagnosticSeverity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Typed model geometry plus deterministic dependency and geometry diagnostics. */
public record ModelGeometryResolutionResult(
        Optional<CanonicalModel> model,
        List<AssetDiagnostic> diagnostics
) {
    public ModelGeometryResolutionResult {
        model = model == null ? Optional.empty() : model;
        Objects.requireNonNull(diagnostics, "diagnostics");
        diagnostics = diagnostics.stream()
                .distinct()
                .sorted(AssetDiagnostic.deterministicOrder())
                .toList();
    }

    public boolean hasErrors() {
        return diagnostics.stream().anyMatch(diagnostic -> diagnostic.severity() == DiagnosticSeverity.ERROR);
    }
}
