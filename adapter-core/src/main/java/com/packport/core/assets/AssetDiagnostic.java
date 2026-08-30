package com.packport.core.assets;

import com.packport.core.model.DiagnosticSeverity;

import java.util.Comparator;
import java.util.Objects;

/**
 * A deterministic diagnostic emitted while preparing standard assets.
 *
 * <p>The path is a logical pack path (for example
 * {@code assets/minecraft/models/item/apple.json}) or an equally stable
 * sub-path such as {@code ...#layer0}. It is deliberately independent of a
 * Minecraft or mod-loader API.</p>
 */
public record AssetDiagnostic(
        DiagnosticSeverity severity,
        String code,
        String path,
        String message
) {
    public AssetDiagnostic {
        Objects.requireNonNull(severity, "severity");
        Objects.requireNonNull(code, "code");
        path = path == null ? "" : path;
        Objects.requireNonNull(message, "message");
    }

    public static AssetDiagnostic info(String code, String path, String message) {
        return new AssetDiagnostic(DiagnosticSeverity.INFO, code, path, message);
    }

    public static AssetDiagnostic warning(String code, String path, String message) {
        return new AssetDiagnostic(DiagnosticSeverity.WARNING, code, path, message);
    }

    public static AssetDiagnostic error(String code, String path, String message) {
        return new AssetDiagnostic(DiagnosticSeverity.ERROR, code, path, message);
    }

    /**
     * Orders diagnostics without relying on repository iteration order.
     */
    public static Comparator<AssetDiagnostic> deterministicOrder() {
        return Comparator.comparing((AssetDiagnostic diagnostic) -> diagnostic.path())
                .thenComparing(AssetDiagnostic::code)
                .thenComparing(diagnostic -> diagnostic.severity().name())
                .thenComparing(AssetDiagnostic::message);
    }
}
