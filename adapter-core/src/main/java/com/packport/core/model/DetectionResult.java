package com.packport.core.model;

import java.util.List;

public record DetectionResult(
        VersionId candidateVersion,
        double confidence,
        List<DetectionEvidence> evidence,
        List<VersionId> alternatives,
        boolean overridden
) {
    public DetectionResult {
        if (confidence < 0.0 || confidence > 1.0) {
            throw new IllegalArgumentException("Detection confidence must be between 0 and 1");
        }
        evidence = evidence == null ? List.of() : List.copyOf(evidence);
        alternatives = alternatives == null ? List.of() : List.copyOf(alternatives);
    }

    public static DetectionResult unknown(List<DetectionEvidence> evidence) {
        return new DetectionResult(null, 0.0, evidence, List.of(), false);
    }

    public DetectionResult withOverride(VersionId version) {
        return new DetectionResult(
                version,
                1.0,
                java.util.stream.Stream.concat(
                                java.util.stream.Stream.of(new DetectionEvidence("manual-override", version.value(), 1.0)),
                                evidence.stream())
                        .toList(),
                alternatives,
                true);
    }
}
