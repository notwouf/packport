package com.packport.ingest;

import com.fasterxml.jackson.databind.JsonNode;
import com.packport.core.model.LogicalResource;
import com.packport.core.model.ResourceCategory;
import com.packport.core.model.ResourceClassifier;
import com.packport.core.model.ResourceSourceKind;
import com.packport.core.model.SchemaProvenance;
import com.packport.core.model.VersionSchema;
import com.packport.core.pack.PackSnapshot;
import com.packport.core.pack.PackMetadataReader;
import com.packport.core.serialization.JsonCodec;
import com.packport.core.util.Hashing;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

public final class SchemaIngestor {
    public VersionSchema ingest(SchemaIngestRequest request) throws IOException {
        PackSnapshot pack = PackSnapshot.load(request.input());
        Map<ResourceCategory, String> textureDirectories = inferTextureDirectories(pack.entries().keySet());
        List<LogicalResource> resources = new ArrayList<>();

        for (Map.Entry<String, byte[]> entry : new TreeMap<>(pack.entries()).entrySet()) {
            if (entry.getKey().equals("pack.mcmeta") || !entry.getKey().startsWith("assets/")) {
                continue;
            }
            AssetLocation location = AssetLocation.parse(entry.getKey());
            String contentHash = Hashing.sha256(entry.getValue());
            JsonNode canonicalJson = canonicalJson(entry.getKey(), entry.getValue());
            String semanticHash = semanticHash(canonicalJson, contentHash);
            resources.add(new LogicalResource(
                    location.namespace(),
                    ResourceClassifier.semanticId(location.namespace(), location.relativePath()),
                    ResourceClassifier.categoryForPath(location.relativePath()),
                    entry.getKey(),
                    ResourceSourceKind.VANILLA,
                    dependencies(entry.getKey(), entry.getValue()),
                    contentHash,
                    semanticHash,
                    contentType(entry.getKey()),
                    canonicalJson));
        }

        Map<String, String> artifactHashes = new HashMap<>(request.artifactHashes());
        artifactHashes.putIfAbsent("pack", pack.contentHash());
        int packFormat = request.packFormat() > 0
                ? request.packFormat()
                : PackMetadataReader.packFormat(pack).orElse(0);

        return new VersionSchema(
                1,
                request.minecraftVersion(),
                request.kind(),
                packFormat,
                new SchemaProvenance(request.sourceLabel(), artifactHashes),
                textureDirectories,
                resources);
    }

    private static JsonNode canonicalJson(String path, byte[] bytes) {
        if (!path.endsWith(".json") && !path.endsWith(".mcmeta")) {
            return null;
        }
        try {
            return JsonCodec.readTree(bytes);
        } catch (IOException | RuntimeException ignored) {
            return null;
        }
    }

    private static String semanticHash(JsonNode canonicalJson, String contentHash) {
        if (canonicalJson == null) {
            return contentHash;
        }
        try {
            return Hashing.sha256(JsonCodec.writeBytes(canonicalJson));
        } catch (IOException | RuntimeException ignored) {
            return contentHash;
        }
    }

    private static List<String> dependencies(String path, byte[] bytes) {
        if (!path.endsWith(".json") && !path.endsWith(".mcmeta")) {
            return List.of();
        }
        try {
            Set<String> values = new LinkedHashSet<>();
            collectTextValues(JsonCodec.readTree(bytes), values);
            return values.stream().sorted().toList();
        } catch (IOException | RuntimeException ignored) {
            return List.of();
        }
    }

    private static void collectTextValues(JsonNode node, Set<String> values) {
        if (node == null) {
            return;
        }
        if (node.isTextual()) {
            String value = node.textValue();
            if (value.contains("/") && !value.startsWith("http://") && !value.startsWith("https://")) {
                values.add(value);
            }
            return;
        }
        node.forEach(child -> collectTextValues(child, values));
    }

    private static String contentType(String path) {
        if (path.endsWith(".json") || path.endsWith(".mcmeta")) {
            return "application/json";
        }
        if (path.endsWith(".png")) {
            return "image/png";
        }
        if (path.endsWith(".ogg")) {
            return "audio/ogg";
        }
        return "application/octet-stream";
    }

    private static Map<ResourceCategory, String> inferTextureDirectories(Set<String> paths) {
        Map<ResourceCategory, String> result = new HashMap<>();
        if (containsPrefix(paths, "textures/blocks/")) {
            result.put(ResourceCategory.BLOCKS, "blocks");
        } else if (containsPrefix(paths, "textures/block/")) {
            result.put(ResourceCategory.BLOCKS, "block");
        }
        if (containsPrefix(paths, "textures/items/")) {
            result.put(ResourceCategory.ITEMS, "items");
        } else if (containsPrefix(paths, "textures/item/")) {
            result.put(ResourceCategory.ITEMS, "item");
        }
        return result;
    }

    private static boolean containsPrefix(Set<String> paths, String relativePrefix) {
        for (String path : paths) {
            int namespaceEnd = path.startsWith("assets/") ? path.indexOf('/', "assets/".length()) : -1;
            if (namespaceEnd >= 0 && path.substring(namespaceEnd + 1).startsWith(relativePrefix)) {
                return true;
            }
        }
        return false;
    }

    private record AssetLocation(String namespace, String relativePath) {
        private static AssetLocation parse(String path) {
            if (!path.startsWith("assets/")) {
                return new AssetLocation("root", path);
            }
            int namespaceStart = "assets/".length();
            int namespaceEnd = path.indexOf('/', namespaceStart);
            if (namespaceEnd < 0 || namespaceEnd + 1 >= path.length()) {
                return new AssetLocation("root", path);
            }
            return new AssetLocation(
                    path.substring(namespaceStart, namespaceEnd),
                    path.substring(namespaceEnd + 1));
        }
    }
}
