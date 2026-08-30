package com.packport.core.planning;

import com.packport.core.model.ResourceCategory;

public record PathMapping(
        String sourcePath,
        String targetPath,
        ResourceCategory category,
        boolean changed
) {
}
