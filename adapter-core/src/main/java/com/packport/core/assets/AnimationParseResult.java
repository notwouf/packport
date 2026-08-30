package com.packport.core.assets;

import com.packport.core.model.DiagnosticSeverity;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

/** Parsed animation metadata and stable diagnostics. */
public record AnimationParseResult(
        Optional<AnimationMetadata> metadata,
        List<AssetDiagnostic> diagnostics
) {
    public AnimationParseResult {
        metadata = metadata == null ? Optional.empty() : metadata;
        Objects.requireNonNull(diagnostics, "diagnostics");
        TreeMap<String, AssetDiagnostic> unique = new TreeMap<>();
        diagnostics.forEach(diagnostic -> unique.putIfAbsent(key(diagnostic), diagnostic));
        List<AssetDiagnostic> sorted = new ArrayList<>(unique.values());
        sorted.sort(AssetDiagnostic.deterministicOrder());
        diagnostics = List.copyOf(sorted);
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
