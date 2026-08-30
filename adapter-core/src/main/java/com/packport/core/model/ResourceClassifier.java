package com.packport.core.model;

import java.util.Locale;

public final class ResourceClassifier {
    private ResourceClassifier() {
    }

    public static ResourceCategory categoryForPath(String relativePath) {
        if (relativePath.startsWith("textures/blocks/") || relativePath.startsWith("textures/block/")) {
            return ResourceCategory.BLOCKS;
        }
        if (relativePath.startsWith("textures/items/") || relativePath.startsWith("textures/item/")) {
            return ResourceCategory.ITEMS;
        }
        if (relativePath.startsWith("models/item/")) {
            return ResourceCategory.ITEMS;
        }
        if (relativePath.startsWith("models/block/") || relativePath.startsWith("blockstates/")) {
            return ResourceCategory.BLOCKS;
        }
        if (relativePath.startsWith("textures/gui/") || relativePath.startsWith("gui/")) {
            return ResourceCategory.GUI;
        }
        if (relativePath.startsWith("font/") || relativePath.startsWith("textures/font/")) {
            return ResourceCategory.FONTS;
        }
        if (relativePath.startsWith("textures/entity/") || relativePath.startsWith("models/entity/")) {
            return ResourceCategory.ENTITIES;
        }
        if (relativePath.startsWith("textures/particle/") || relativePath.startsWith("particles/")) {
            return ResourceCategory.PARTICLES;
        }
        if (relativePath.startsWith("textures/painting/") || relativePath.startsWith("paintings/")) {
            return ResourceCategory.PAINTINGS;
        }
        if (relativePath.startsWith("textures/environment/") || relativePath.startsWith("environment/")) {
            return ResourceCategory.ENVIRONMENT;
        }
        if (relativePath.startsWith("textures/colormap/") || relativePath.startsWith("colormap/")) {
            return ResourceCategory.COLORMAPS;
        }
        if (relativePath.startsWith("sounds/")) {
            return ResourceCategory.SOUNDS;
        }
        if (relativePath.startsWith("shaders/")) {
            return ResourceCategory.SHADERS;
        }
        if (relativePath.startsWith("models/")) {
            return ResourceCategory.MODELS;
        }
        return ResourceCategory.CUSTOM;
    }

    public static String semanticId(String namespace, String relativePath) {
        String normalized = relativePath.replace('\\', '/');
        ResourceCategory category = categoryForPath(normalized);
        String withoutExtension = removeExtension(normalized);
        String canonical = switch (category) {
            case BLOCKS -> suffixAfterTextureDirectory(withoutExtension, "blocks", "block");
            case ITEMS -> suffixAfterTextureDirectory(withoutExtension, "items", "item");
            default -> withoutExtension;
        };
        return namespace + ":" + category.name().toLowerCase(Locale.ROOT) + "/" + canonical;
    }

    private static String suffixAfterTextureDirectory(String path, String plural, String singular) {
        String pluralPrefix = "textures/" + plural + "/";
        String singularPrefix = "textures/" + singular + "/";
        if (path.startsWith(pluralPrefix)) {
            return path.substring(pluralPrefix.length());
        }
        if (path.startsWith(singularPrefix)) {
            return path.substring(singularPrefix.length());
        }
        return path;
    }

    private static String removeExtension(String path) {
        int dot = path.lastIndexOf('.');
        return dot > 0 ? path.substring(0, dot) : path;
    }
}
