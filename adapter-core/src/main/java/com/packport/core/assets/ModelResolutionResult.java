package com.packport.core.assets;

import com.packport.core.model.DiagnosticSeverity;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

/** Result of model dependency resolution, including recoverable diagnostics. */
public record ModelResolutionResult(
        Optional<ResolvedModel> model,
        List<AssetDiagnostic> diagnostics
) {
    public ModelResolutionResult {
        model = model == null ? Optional.empty() : model;
        Objects.requireNonNull(diagnostics, "diagnostics");
        TreeMap<String, AssetDiagnostic> unique = new TreeMap<>();
        diagnostics.forEach(diagnostic -> unique.putIfAbsent(key(diagnostic), diagnostic));
        diagnostics = List.copyOf(new ArrayList<>(unique.values()));
    }

    public static ModelResolutionResult empty(List<AssetDiagnostic> diagnostics) {
        return new ModelResolutionResult(Optional.empty(), diagnostics);
    }

    public boolean hasErrors() {
        return diagnostics.stream().anyMatch(diagnostic -> diagnostic.severity() == DiagnosticSeverity.ERROR);
    }

    private static String key(AssetDiagnostic diagnostic) {
        return diagnostic.path() + "\u0000"
                + diagnostic.code() + "\u0000"
                + diagnostic.severity().name() + "\u0000"
                + diagnostic.message();
    }
}
