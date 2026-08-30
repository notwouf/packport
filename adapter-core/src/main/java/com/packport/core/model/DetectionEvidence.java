package com.packport.core.model;

import java.util.Objects;

public record DetectionEvidence(
        String signal,
        String detail,
        double score
) {
    public DetectionEvidence {
        Objects.requireNonNull(signal, "signal");
        Objects.requireNonNull(detail, "detail");
        if (score < 0.0 || score > 1.0) {
            throw new IllegalArgumentException("Evidence score must be between 0 and 1");
        }
    }
}
