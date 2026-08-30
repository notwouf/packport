package com.packport.core.pack;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.packport.core.serialization.JsonCodec;
import com.packport.core.model.VersionId;

import java.io.IOException;
import java.util.OptionalInt;

public final class PackMetadataReader {
    private PackMetadataReader() {
    }

    public static JsonNode read(PackSnapshot pack) throws IOException {
        if (!pack.contains("pack.mcmeta")) {
            return JsonCodec.mapper().createObjectNode();
        }
        return JsonCodec.readTree(pack.read("pack.mcmeta"));
    }

    public static OptionalInt packFormat(PackSnapshot pack) throws IOException {
        JsonNode root = read(pack);
        JsonNode value = root.path("pack").path("pack_format");
        return value.isInt() ? OptionalInt.of(value.intValue()) : OptionalInt.empty();
    }

    public static byte[] withPackFormat(PackSnapshot pack, int packFormat) throws IOException {
        return withPackFormatAndProvenance(pack, packFormat, null, null);
    }

    /**
     * Rewrites the target pack format and records the provenance needed by a
     * Packport runtime bridge. The extra top-level object is ignored by
     * vanilla clients but gives a version-specific mod enough information to
     * present the source version in the native pack list and suppress the
     * false incompatibility marker for an adapted pack.
     */
    public static byte[] withPackFormatAndProvenance(
            PackSnapshot pack,
            int packFormat,
            VersionId sourceVersion,
            VersionId targetVersion
    ) throws IOException {
        JsonNode root = read(pack);
        ObjectNode object = root != null && root.isObject()
                ? (ObjectNode) root.deepCopy()
                : JsonCodec.mapper().createObjectNode();
        ObjectNode packObject = objectField(object, "pack");
        packObject.put("pack_format", packFormat);

        ObjectNode packport = objectField(object, "packport");
        packport.put("adapted", true);
        if (sourceVersion == null) {
            packport.remove("source_minecraft_version");
        } else {
            packport.put("source_minecraft_version", sourceVersion.value());
        }
        if (targetVersion == null) {
            packport.remove("target_minecraft_version");
        } else {
            packport.put("target_minecraft_version", targetVersion.value());
        }
        annotateDescription(packObject, sourceVersion);
        return JsonCodec.writeBytes(object);
    }

    private static void annotateDescription(ObjectNode packObject, VersionId sourceVersion) {
        String marker = "Packport source: " + (sourceVersion == null ? "unknown" : sourceVersion.value());
        JsonNode existing = packObject.get("description");
        if (existing != null && existing.toString().contains("Packport source:")) {
            return;
        }

        ArrayNode description = JsonCodec.mapper().createArrayNode();
        if (existing != null && !existing.isNull()) {
            description.add(existing);
        }
        description.add(JsonCodec.mapper().createObjectNode().put("text", "\n" + marker));
        packObject.set("description", description);
    }

    private static ObjectNode objectField(ObjectNode parent, String fieldName) {
        JsonNode existing = parent.get(fieldName);
        if (existing instanceof ObjectNode object) {
            return object;
        }
        ObjectNode replacement = JsonCodec.mapper().createObjectNode();
        parent.set(fieldName, replacement);
        return replacement;
    }
}
