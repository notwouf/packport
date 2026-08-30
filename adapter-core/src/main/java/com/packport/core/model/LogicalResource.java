package com.packport.core.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.JsonNode;

import java.util.List;
import java.util.Objects;

public record LogicalResource(
        String namespace,
        String semanticId,
        ResourceCategory category,
        String physicalPath,
        ResourceSourceKind sourceKind,
        List<String> dependencies,
        String contentHash,
        String semanticHash,
        String contentType,
        @JsonInclude(JsonInclude.Include.NON_NULL) JsonNode canonicalJson
) {
    public LogicalResource {
        Objects.requireNonNull(namespace, "namespace");
        Objects.requireNonNull(semanticId, "semanticId");
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(physicalPath, "physicalPath");
        Objects.requireNonNull(sourceKind, "sourceKind");
        dependencies = dependencies == null ? List.of() : List.copyOf(dependencies);
        contentHash = contentHash == null ? "" : contentHash;
        semanticHash = semanticHash == null ? contentHash : semanticHash;
        contentType = contentType == null ? "" : contentType;
        canonicalJson = canonicalJson == null ? null : canonicalJson.deepCopy();
    }

    /**
     * Compatibility constructor for schemas produced before canonical JSON was part of the contract.
     */
    public LogicalResource(
            String namespace,
            String semanticId,
            ResourceCategory category,
            String physicalPath,
            ResourceSourceKind sourceKind,
            List<String> dependencies,
            String contentHash,
            String semanticHash,
            String contentType
    ) {
        this(namespace, semanticId, category, physicalPath, sourceKind, dependencies,
                contentHash, semanticHash, contentType, null);
    }

    public boolean hasCanonicalJson() {
        return canonicalJson != null;
    }
}
