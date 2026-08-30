package com.packport.core.planning;

import com.packport.core.model.ResourceCategory;
import com.packport.core.model.VersionSchema;

import java.util.Map;

public final class AssetPathMapper {
    private final VersionSchema source;
    private final VersionSchema target;

    public AssetPathMapper(VersionSchema source, VersionSchema target) {
        this.source = source;
        this.target = target;
    }

    public PathMapping mapPath(String path) {
        String marker = "assets/";
        if (!path.startsWith(marker)) {
            return new PathMapping(path, path, null, false);
        }

        int namespaceEnd = path.indexOf('/', marker.length());
        if (namespaceEnd < 0 || namespaceEnd + 1 >= path.length()) {
            return new PathMapping(path, path, null, false);
        }

        String relative = path.substring(namespaceEnd + 1);
        for (ResourceCategory category : ResourceCategory.values()) {
            String sourceDirectory = source.textureDirectories().get(category);
            String targetDirectory = target.textureDirectories().get(category);
            if (sourceDirectory == null || targetDirectory == null) {
                continue;
            }
            String sourcePrefix = "textures/" + sourceDirectory + "/";
            if (relative.startsWith(sourcePrefix)) {
                String targetRelative = "textures/" + targetDirectory + "/"
                        + relative.substring(sourcePrefix.length());
                String targetPath = path.substring(0, namespaceEnd + 1) + targetRelative;
                return new PathMapping(path, targetPath, category, !path.equals(targetPath));
            }
        }
        return new PathMapping(path, path, inferCategory(relative), false);
    }

    public String mapResourceReference(String raw) {
        if (raw == null || raw.isBlank()) {
            return raw;
        }
        String namespace = "";
        String relative = raw;
        int separator = raw.indexOf(':');
        if (separator > 0) {
            namespace = raw.substring(0, separator) + ":";
            relative = raw.substring(separator + 1);
        }

        String mapped = mapTextureReference(relative);
        return namespace + mapped;
    }

    private String mapTextureReference(String relative) {
        String value = relative;
        if (value.startsWith("textures/")) {
            value = value.substring("textures/".length());
            for (Map.Entry<ResourceCategory, String> entry : source.textureDirectories().entrySet()) {
                String sourcePrefix = entry.getValue() + "/";
                String targetDirectory = target.textureDirectories().get(entry.getKey());
                if (targetDirectory != null && value.startsWith(sourcePrefix)) {
                    return "textures/" + targetDirectory + "/" + value.substring(sourcePrefix.length());
                }
            }
            return relative;
        }

        for (Map.Entry<ResourceCategory, String> entry : source.textureDirectories().entrySet()) {
            String sourcePrefix = entry.getValue() + "/";
            String targetDirectory = target.textureDirectories().get(entry.getKey());
            if (targetDirectory != null && value.startsWith(sourcePrefix)) {
                return targetDirectory + "/" + value.substring(sourcePrefix.length());
            }
        }
        return relative;
    }

    private static ResourceCategory inferCategory(String relative) {
        if (relative.startsWith("models/item/")) {
            return ResourceCategory.ITEMS;
        }
        if (relative.startsWith("models/block/") || relative.startsWith("blockstates/")) {
            return ResourceCategory.BLOCKS;
        }
        if (relative.startsWith("models/")) {
            return ResourceCategory.MODELS;
        }
        if (relative.startsWith("gui/")) {
            return ResourceCategory.GUI;
        }
        if (relative.startsWith("font/")) {
            return ResourceCategory.FONTS;
        }
        if (relative.startsWith("sounds/")) {
            return ResourceCategory.SOUNDS;
        }
        return ResourceCategory.CUSTOM;
    }
}
