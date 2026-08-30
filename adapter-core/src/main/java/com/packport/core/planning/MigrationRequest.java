package com.packport.core.planning;

import com.packport.core.model.ResourceCategory;
import com.packport.core.model.VersionId;

import java.nio.file.Path;
import java.util.Set;

public record MigrationRequest(
        Path packPath,
        VersionId targetVersion,
        VersionId sourceOverride,
        Set<ResourceCategory> includedCategories,
        Set<ResourceCategory> excludedCategories
) {
    public MigrationRequest {
        if (packPath == null) {
            throw new IllegalArgumentException("packPath is required");
        }
        if (targetVersion == null) {
            throw new IllegalArgumentException("targetVersion is required");
        }
        includedCategories = includedCategories == null ? Set.of() : Set.copyOf(includedCategories);
        excludedCategories = excludedCategories == null ? Set.of() : Set.copyOf(excludedCategories);
    }

    public static MigrationRequest forTarget(Path packPath, VersionId targetVersion) {
        return new MigrationRequest(packPath, targetVersion, null, Set.of(), Set.of());
    }
}
