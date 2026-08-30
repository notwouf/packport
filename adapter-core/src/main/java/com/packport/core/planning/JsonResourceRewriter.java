package com.packport.core.planning;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.packport.core.serialization.JsonCodec;

import java.io.IOException;
import java.util.Iterator;
import java.util.Map;

public final class JsonResourceRewriter {
    private JsonResourceRewriter() {
    }

    public static RewriteResult rewrite(byte[] input, AssetPathMapper mapper) throws IOException {
        JsonNode root = JsonCodec.readTree(input);
        boolean changed = rewriteNode(root, mapper);
        return new RewriteResult(changed, changed ? JsonCodec.writeBytes(root) : input);
    }

    private static boolean rewriteNode(JsonNode node, AssetPathMapper mapper) {
        if (node == null) {
            return false;
        }
        if (node.isTextual()) {
            return false;
        }
        if (node.isArray()) {
            boolean changed = false;
            ArrayNode array = (ArrayNode) node;
            for (int index = 0; index < array.size(); index++) {
                JsonNode child = array.get(index);
                if (child.isTextual()) {
                    String mapped = mapper.mapResourceReference(child.textValue());
                    if (!mapped.equals(child.textValue())) {
                        array.set(index, array.textNode(mapped));
                        changed = true;
                    }
                } else {
                    changed |= rewriteNode(child, mapper);
                }
            }
            return changed;
        }
        if (node.isObject()) {
            boolean changed = false;
            ObjectNode object = (ObjectNode) node;
            Iterator<Map.Entry<String, JsonNode>> fields = object.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> field = fields.next();
                JsonNode child = field.getValue();
                if (child.isTextual()) {
                    String mapped = mapper.mapResourceReference(child.textValue());
                    if (!mapped.equals(child.textValue())) {
                        object.put(field.getKey(), mapped);
                        changed = true;
                    }
                } else {
                    changed |= rewriteNode(child, mapper);
                }
            }
            return changed;
        }
        return false;
    }

    public record RewriteResult(boolean changed, byte[] bytes) {
    }
}
